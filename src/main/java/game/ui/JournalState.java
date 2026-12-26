package game.ui;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.input.InputManager;
import com.jme3.input.KeyInput;
import com.jme3.input.MouseInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.input.controls.MouseAxisTrigger;
import com.jme3.input.controls.MouseButtonTrigger;
import com.jme3.input.controls.AnalogListener;
import com.jme3.math.FastMath;
import com.jme3.math.Vector2f;
import com.jme3.renderer.Camera;
import com.jme3.scene.Node;
import game.GameSession;
import game.ModeState;
import game.artefact.ArtefactDefinition;
import game.artefact.AssetRegistry;
import game.artefact.Era;
import game.artefact.Feature;
import game.artefact.FindLog;
import game.artefact.MaterialClass;
import game.artefact.Rarity;
import game.artefact.Vessel;
import game.audio.AudioState;
import game.land.Part;
import game.mystery.Answer;
import game.mystery.Casebook;
import game.notebook.Notebook;
import game.people.Keepsake;
import game.trench.Layer;
import game.trench.Trench;
import game.trench.Trenches;
import game.world.Anomaly;
import game.world.Tint;
import game.world.TrenchSite;
import game.world.TrenchSites;
import game.world.TrenchWorks;
import game.world.Valley;
import game.world.WorldState;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** The field journal: every find on the left page, the story of the chosen one on the right. */
public final class JournalState extends BaseAppState implements ActionListener, AnalogListener {
    private static final int W = 1240;
    private static final int H = 800;
    private static final int ROW = 46;
    private static final int LIST_TOP = 168;
    private static final int VISIBLE = 10;
    private static final int LIST_X = 48;
    private static final int LIST_W = 530;
    private static final int RIGHT_X = 672;
    private static final int RIGHT_W = 510;
    /** Seen this nearly whole, something needs no trench drawn round it. */
    private static final float WHOLE = 0.97f;
    private static final Rectangle SCRAP_BUTTON = new Rectangle(LIST_X + LIST_W - 270, 640, 270, 46);
    private static final Rectangle SELL_BUTTON = new Rectangle(RIGHT_X + RIGHT_W - 200, 716, 200, 46);
    /** Away from the first button, so a double click never parts with a treasure. */
    private static final Rectangle CONFIRM_BUTTON = new Rectangle(RIGHT_X, 716, 230, 46);

    /** Asked before it goes back in the ground, whatever it is worth. */
    private static final Rectangle LAY_BUTTON = new Rectangle(SELL_BUTTON.x - 152, 716, 140, 46);
    private static final Rectangle LAY_CONFIRM = new Rectangle(RIGHT_X, 716, 140, 46);
    private static final int LEAF_X = RIGHT_X + (RIGHT_W - NotebookPage.W) / 2;
    private static final int LEAF_Y = 100;
    /** Always at the top of the list, and nothing to do with any find. */
    private static final Page NOTEBOOK = new Page(null, null, null, null, null);

    private enum Question {
        NONE, SELL, LAY_BACK
    }

    /** One line on the left and the story that goes with it. Exactly one of the five is there, or none for the notebook. */
    private record Page(FindLog.Entry find, Trenches.Pot pot, FindLog.Discovery discovery, SeasonPage closing, Casebook.Case mystery) {
        long season() {
            return find != null ? find.season() : pot != null ? SeasonPage.season(pot) : discovery != null ? discovery.season() : closing.season();
        }
    }

    private final Node node = new Node("Journal");
    private List<Page> pages = List.of();
    private PaintedPanel book;
    private ItemPreview portrait;
    private ModeState mode;
    private FindLog finds;
    private boolean open;
    private int selected;
    private int scroll;
    private int seen;
    /** Asked to part with something, and waiting to hear if that was meant. */
    private Question question = Question.NONE;
    /** Where the old notebook is open, or -1 before it has been looked at. */
    private int leaf = -1;
    /** The sheets of the mystery that is open, or null, and which of them. */
    private MysteryPage sheets;
    private int sheet;
    /** Whether the answers are laid out again, though somebody has already chosen. */
    private boolean wondering;
    /** How many notes have been looked at on the page for each place. Those from earlier visits have. */
    private final Map<Casebook.Case, Integer> looked = new HashMap<>();
    /** A place somebody has only just begun to wonder about, until there is a moment to say so. */
    private Casebook.Case puzzling;
    private boolean begun;
    private int width;
    private int height;
    private float scale;

    @Override
    protected void initialize(Application app) {
        mode = getState(ModeState.class);
        finds = getState(GameSession.class).finds();
        book = new PaintedPanel("Journal", app.getAssetManager());
        portrait = new ItemPreview("Journal portrait", app, getState(WorldState.class).skyProbe());
        node.attachChild(book);
        node.attachChild(portrait.picture());

        InputManager in = app.getInputManager();
        in.addMapping("journal.up", new KeyTrigger(KeyInput.KEY_UP), new KeyTrigger(KeyInput.KEY_W));
        in.addMapping("journal.down", new KeyTrigger(KeyInput.KEY_DOWN), new KeyTrigger(KeyInput.KEY_S));
        in.addMapping("journal.back", new KeyTrigger(KeyInput.KEY_LEFT), new KeyTrigger(KeyInput.KEY_A));
        in.addMapping("journal.on", new KeyTrigger(KeyInput.KEY_RIGHT), new KeyTrigger(KeyInput.KEY_D));
        in.addMapping("journal.click", new MouseButtonTrigger(MouseInput.BUTTON_LEFT));
        in.addMapping("journal.wheelup", new MouseAxisTrigger(MouseInput.AXIS_WHEEL, false));
        in.addMapping("journal.wheeldown", new MouseAxisTrigger(MouseInput.AXIS_WHEEL, true));
        getState(GameSession.class).casebook().onWritten(c -> {
            if (looked.putIfAbsent(c, 0) == null) {
                puzzling = c;
            }
        });
        in.addListener(this, "journal.up", "journal.down", "journal.back", "journal.on", "journal.click", "journal.wheelup", "journal.wheeldown");
    }

    @Override
    public void onAction(String name, boolean pressed, float tpf) {
        if (!pressed || !open) {
            return;
        }
        switch (name) {
            case "journal.up" -> select(selected - 1);
            case "journal.down" -> select(selected + 1);
            case "journal.back" -> turn(-1);
            case "journal.on" -> turn(1);
            case "journal.click" -> click(getApplication().getInputManager().getCursorPosition());
            default -> {
            }
        }
    }

    @Override
    public void onAnalog(String name, float value, float tpf) {
        if (!open) {
            return;
        }
        if (name.equals("journal.wheelup")) {
            scrollTo(scroll - 1);
        } else if (name.equals("journal.wheeldown")) {
            scrollTo(scroll + 1);
        }
    }

    private void click(Vector2f cursor) {
        float x = (cursor.x - book.getLocalTranslation().x) / scale;
        float y = H - (cursor.y - book.getLocalTranslation().y) / scale;
        FindLog.Entry entry = pages.isEmpty() ? null : pages.get(selected).find;
        if (question != Question.NONE) {
            if (question == Question.SELL && CONFIRM_BUTTON.contains(x, y)) {
                sell(List.of(entry));
            } else if (question == Question.LAY_BACK && LAY_CONFIRM.contains(x, y)) {
                question = Question.NONE;
                finds.layBack(entry);
                getState(AudioState.class).pat(0);
                paint();
            } else {
                question = Question.NONE;
                paint();
            }
            return;
        }
        if (pages.get(selected) == NOTEBOOK && x > LEAF_X && x < LEAF_X + NotebookPage.W && y > LEAF_Y && y < LEAF_Y + NotebookPage.H) {
            turn(x < LEAF_X + NotebookPage.W / 2f ? -1 : 1);
            return;
        }
        if (sheets != null) {
            Answer answer = sheets.choiceAt(sheet, x, y);
            if (answer != null) {
                wondering = false;
                getState(GameSession.class).casebook().choose(pages.get(selected).mystery, answer);
                getState(AudioState.class).page();
                lay();
                sheet = sheets.sheetOfAnswer();
                paint();
                return;
            }
            if (sheets.isAgainAt(sheet, x, y)) {
                wondering = true;
                lay();
                sheet = sheets.last();
                paint();
                return;
            }
            if (x > RIGHT_X - 20 && y > 90 && y < 710) {
                turn(x < RIGHT_X + RIGHT_W / 2f ? -1 : 1);
                return;
            }
        }
        if (entry != null && entry.isInHand() && LAY_BUTTON.contains(x, y)) {
            question = Question.LAY_BACK;
            paint();
            return;
        }
        if (SCRAP_BUTTON.contains(x, y) && !finds.scrap().isEmpty()) {
            sell(finds.scrap());
            return;
        }
        if (entry != null && entry.isForSale() && SELL_BUTTON.contains(x, y)) {
            if (entry.definition().rarity() == Rarity.TREASURE) {
                question = Question.SELL;
                paint();
            } else {
                sell(List.of(entry));
            }
            return;
        }
        int row = (int) Math.floor((y - LIST_TOP) / ROW);
        if (x > LIST_X && x < LIST_X + LIST_W && row >= 0 && row < VISIBLE) {
            select(scroll + row);
        }
    }

    /** Over to the next sheet about a place, or the next leaf of the old notebook, if it will come away from the one behind. */
    private void turn(int by) {
        Notebook notebook = notebook();
        if (sheets != null && sheet + by >= 0 && sheet + by <= sheets.last()) {
            sheet += by;
            getState(AudioState.class).page();
            paint();
        }
        if (pages.get(selected) == NOTEBOOK && leaf + by >= 0 && leaf + by <= notebook.last()) {
            leaf += by;
            notebook.read(leaf);
            getState(AudioState.class).page();
            paint();
        }
    }

    /** Sets out the page about a place afresh. */
    private void lay() {
        sheets = new MysteryPage(pages.get(selected).mystery, getState(GameSession.class).people().all(), wondering, RIGHT_X, RIGHT_W);
        sheet = Math.min(sheet, sheets.last());
    }

    /** Whether this is about a place nobody had wondered about before. */
    private boolean isUnopened(Page page) {
        return page.mystery != null && looked.getOrDefault(page.mystery, 0) == 0;
    }

    private boolean hasNews(Casebook.Case page) {
        return page.notes().size() > looked.getOrDefault(page, 0);
    }

    private Notebook notebook() {
        return getState(GameSession.class).notebook();
    }

    private void sell(List<FindLog.Entry> lot) {
        question = Question.NONE;
        finds.sell(lot);
        getState(AudioState.class).coins();
        paint();
    }

    private void select(int index) {
        if (index < 0 || index >= pages.size() || index == selected) {
            return;
        }
        selected = index;
        question = Question.NONE;
        scroll = Math.max(selected - VISIBLE + 1, Math.min(scroll, selected));
        getState(AudioState.class).page();
        refresh();
    }

    private void scrollTo(int row) {
        int clamped = Math.max(0, Math.min(row, pages.size() - VISIBLE));
        if (clamped != scroll) {
            scroll = clamped;
            paint();
        }
    }

    @Override
    public void update(float tpf) {
        if (!begun) { // whatever was in the save has been looked at before
            begun = true;
            getState(GameSession.class).casebook().cases().forEach(c -> looked.putIfAbsent(c, c.notes().size()));
        }
        boolean wanted = mode.mode() == ModeState.Mode.JOURNAL;
        if (wanted != open) {
            open = wanted;
            question = Question.NONE;
            getState(AudioState.class).page();
            if (open) {
                show();
            } else {
                node.removeFromParent();
                portrait.setVisible(false);
            }
        }
        if (open) {
            Camera cam = getApplication().getCamera();
            if (cam.getWidth() != width || cam.getHeight() != height) {
                refresh();
            }
            portrait.update(tpf);
        } else if (puzzling != null && mode.acceptsActions() && getState(HudState.class).isQuiet()) {
            getState(HudState.class).hint(puzzling.riddle().bother() + " There's a page for it in the journal.", 7);
            puzzling = null;
        }
    }

    private void show() {
        ((SimpleApplication) getApplication()).getGuiNode().attachChild(node);
        List<Page> before = pages;
        Page open = pages.isEmpty() ? NOTEBOOK : pages.get(selected);
        pages = write();
        if (open.mystery != null) {
            selected = pages.indexOf(open);
        }
        int count = pages.size();
        if (notebook().unread() > 0) {
            selected = 0;
            scroll = 0;
        } else if (pages.stream().anyMatch(this::isUnopened)) {
            seen = count;
            selected = pages.indexOf(pages.stream().filter(this::isUnopened).findFirst().orElseThrow());
            scroll = 0;
        } else if (count != seen) { // open at whatever is new, which for a mended pot need not be the end
            seen = count;
            selected = count - 1;
            if (!before.isEmpty()) {
                for (int i = count - 1; i >= 0; i--) {
                    Page page = pages.get(i);
                    if (page.pot != null && before.stream().noneMatch(b -> b.pot != null && b.pot.sherds().equals(page.pot.sherds()))) {
                        selected = i;
                    }
                }
            }
            scroll = Math.max(0, Math.min(selected, count - VISIBLE));
        }
        selected = Math.min(selected, count - 1);
        refresh();
    }

    /**
     * The old notebook, a page for each place somebody wonders about, then finds in the order they were made, discoveries where they fell among them, each pot after its last
     * piece, and a look back at the end of every season that brought something.
     */
    private List<Page> write() {
        GameSession session = getState(GameSession.class);
        List<Page> all = gather();
        List<Page> bound = new ArrayList<>();
        bound.add(NOTEBOOK);
        session.casebook().cases().forEach(c -> bound.add(new Page(null, null, null, null, c)));
        for (int i = 0; i < all.size(); i++) {
            bound.add(all.get(i));
            long season = all.get(i).season();
            if (season < (i + 1 < all.size() ? all.get(i + 1).season() : session.season())) {
                bound.add(new Page(null, null, null, SeasonPage.of(session, getState(WorldState.class).valley().zones(), season), null));
            }
        }
        return bound;
    }

    private List<Page> gather() {
        List<Page> all = new ArrayList<>();
        List<Trenches.Pot> pots = getState(GameSession.class).trenches().pots();
        List<FindLog.Entry> entries = finds.entries();
        for (int i = 0; i <= entries.size(); i++) {
            for (FindLog.Discovery d : finds.discoveries()) {
                if (Math.min(d.after(), entries.size()) == i) {
                    all.add(new Page(null, null, d, null, null));
                }
            }
            if (i < entries.size()) {
                FindLog.Entry entry = entries.get(i);
                all.add(new Page(entry, null, null, null, null));
                pots.stream().filter(p -> p.sherds().get(p.sherds().size() - 1) == entry).forEach(p -> all.add(new Page(null, p, null, null, null)));
            }
        }
        return all;
    }

    private void refresh() {
        Page page = pages.get(selected);
        if (page == NOTEBOOK) {
            int unread = notebook().unread();
            leaf = unread > 0 ? unread : leaf < 0 ? notebook().pagesRead() : leaf;
            notebook().read(leaf);
        }
        sheets = null;
        if (page.mystery != null) {
            wondering = false;
            sheet = 0;
            lay();
            if (hasNews(page.mystery)) {
                sheet = sheets.sheetOf(looked.getOrDefault(page.mystery, 0));
                looked.put(page.mystery, page.mystery.notes().size());
            }
        }
        paint();
        AssetRegistry registry = getState(GameSession.class).registry();
        if (page == NOTEBOOK || page.mystery != null || page.discovery != null || page.closing != null && page.closing.best() == null) { // drawn, not carried home
            portrait.setVisible(false);
        } else if (page.pot != null) {
            portrait.show(registry.reassembled(page.pot.vessel(), page.pot.specimens()));
        } else {
            FindLog.Entry entry = page.closing != null ? page.closing.best() : page.find;
            portrait.show(entry.isCleaned() ? registry.model(entry.specimen(), 1) : registry.encrusted(entry.specimen(), 1));
        }
    }

    private void paint() {
        Camera cam = getApplication().getCamera();
        width = cam.getWidth();
        height = cam.getHeight();
        scale = Math.min(Style.scale(cam), Math.min(width / (W + 40f), height / (H + 40f)));
        book.paint(W, H, scale, this::paintBook);
        float x = (width - book.pixelWidth()) / 2f;
        float y = (height - book.pixelHeight()) / 2f;
        book.at(x, y, 10);
        boolean keepsake = isKeepsakePage(pages.get(selected)); // there is more to read on those
        float size = keepsake ? 200 : 300;
        portrait.place(x + (RIGHT_X + (RIGHT_W - size) / 2) * scale, y + (H - (keepsake ? 286 : 392)) * scale, 11, size * scale);
    }

    private static boolean isKeepsakePage(Page page) {
        return page.find != null && page.find.isKeepsake() && page.find.isCleaned();
    }

    private void paintBook(Graphics2D g) {
        Style.card(g, W, H, 1);
        // Gutter shadow between the two pages
        int mid = W / 2 + 5;
        g.setPaint(new GradientPaint(mid - 44, 0, new Color(90, 58, 26, 0), mid, 0, new Color(90, 58, 26, 70)));
        g.fillRect(mid - 44, 14, 44, H - 31);
        g.setPaint(new GradientPaint(mid, 0, new Color(90, 58, 26, 58), mid + 44, 0, new Color(90, 58, 26, 0)));
        g.fillRect(mid, 14, 44, H - 31);

        Style.text(g, "Field Journal", LIST_X + 6, 82, Style.font(Font.PLAIN, 46), Style.INK);
        Style.text(g, "River meadow, season " + getState(GameSession.class).season(), LIST_X + 8, 112, Style.font(Font.ITALIC, 20), Style.FADED);
        int kinds = finds.kinds();
        if (kinds > 0) {
            Style.right(g, kinds + (kinds == 1 ? " kind" : " kinds"), LIST_X + LIST_W, 82, Style.font(Font.BOLD, 30), Style.INK);
        }
        String learned = kinds == 0 ? "nothing recognised yet"
                : "recognised, from " + finds.eras() + (finds.eras() == 1 ? " era" : " eras");
        Style.right(g, learned, LIST_X + LIST_W, 112, Style.font(Font.ITALIC, 20), Style.FADED);
        Style.rule(g, LIST_X, LIST_X + LIST_W, 134);

        paintList(g);
        Page page = pages.get(selected);
        if (pages.size() == 1) {
            float y = Style.paragraph(g, "Nothing yet. The meadow is quiet, the light is good, and somewhere under the turf "
                    + "there are things waiting to be noticed.", LIST_X + 8, 270, LIST_W - 30, 32, Style.font(Font.PLAIN, 22), Style.INK);
            Style.paragraph(g, "Try the earthwork at the end of the path first. Soldiers were always dropping things.",
                    LIST_X + 8, y + 20, LIST_W - 30, 32, Style.font(Font.ITALIC, 22), Style.FADED);
        }
        if (page == NOTEBOOK) {
            paintNotebook(g);
        } else if (page.mystery != null) {
            paintWondering(g, page.mystery);
        } else {
            if (page.closing == null) {
                Style.right(g, "Season " + page.season(), RIGHT_X + RIGHT_W, 66, Style.font(Font.ITALIC, 20), Style.FADED);
            }
            if (page.closing != null) {
                page.closing.paint(g, RIGHT_X, RIGHT_W);
            } else if (page.discovery != null) {
                paintDiscovery(g, page.discovery);
            } else if (page.pot != null) {
                paintPot(g, page.pot);
            } else if (isKeepsakePage(page)) {
                paintKeepsake(g, page.find);
            } else if (page.find.isCleaned()) {
                paintStory(g, page.find);
            } else {
                paintMystery(g, page.find);
            }
        }

        Style.rule(g, LIST_X, LIST_X + LIST_W, 706);
        Font label = Style.font(Font.ITALIC, 20);
        Font money = Style.font(Font.BOLD, 26);
        Style.text(g, "Purse", LIST_X + 8, 742, label, Style.FADED);
        Style.text(g, Style.pounds(finds.purse()), LIST_X + 70, 743, money, Style.INK);
        String unsold = Style.pounds(finds.unsoldValue());
        Style.right(g, unsold, LIST_X + LIST_W, 743, money, Style.INK);
        Style.right(g, "Cleaned finds, still unsold", LIST_X + LIST_W - Style.width(g, unsold, money) - 14, 742, label, Style.FADED);
        List<FindLog.Entry> scrap = finds.scrap();
        if (!scrap.isEmpty()) {
            button(g, SCRAP_BUTTON, "Sell all scrap for " + Style.pounds(FindLog.worth(scrap)), false);
        }
        if (question == Question.NONE) {
            boolean crowded = page.find != null && page.find.isCleaned() && !page.find.isSold(); // the buttons need the room
            Style.text(g, (crowded ? "" : "Arrow keys to browse   \u00b7   ") + "Tab to close", RIGHT_X, 745, Style.font(Font.ITALIC, 18), Style.FADED);
        }
    }

    private void paintNotebook(Graphics2D g) {
        Style.text(g, "The pages have been wet. They come apart when they're ready.", RIGHT_X, 66, Style.font(Font.ITALIC, 19), Style.FADED);
        NotebookPage.paint(g, notebook(), getState(GameSession.class).people().all(), leaf, LEAF_X, LEAF_Y);
        Font arrow = Style.font(Font.PLAIN, 40);
        if (leaf > 0) {
            Style.text(g, "\u2039", RIGHT_X - 4, LEAF_Y + NotebookPage.H / 2f, arrow, Style.FADED);
        }
        if (leaf < notebook().last()) {
            Style.right(g, "\u203a", RIGHT_X + RIGHT_W + 4, LEAF_Y + NotebookPage.H / 2f, arrow, Style.FADED);
        }
    }

    private void paintWondering(Graphics2D g, Casebook.Case page) {
        sheets.paint(g, sheet, paper -> paintPlace(paper, page));
        Font arrow = Style.font(Font.PLAIN, 34);
        if (sheet > 0) {
            Style.text(g, "\u2039", RIGHT_X + RIGHT_W - 44, 750, arrow, Style.FADED);
        }
        if (sheet < sheets.last()) {
            Style.right(g, "\u203a", RIGHT_X + RIGHT_W, 750, arrow, Style.FADED);
        }
    }

    /** The lie of the place, north of the fort at the top or square to whatever was built there. */
    private void paintPlace(Graphics2D g, Casebook.Case page) {
        GameSession session = getState(GameSession.class);
        Valley valley = getState(WorldState.class).valley();
        Vector2f here = valley.fromFort(0, 0);
        Vector2f east = valley.fromFort(1, 0);
        float yaw = valley.zones().hidden().stream().filter(h -> TrenchSites.key(valley.zones(), h).equals(page.place())).map(Anomaly.Hidden::yaw)
                .findFirst().orElse(FastMath.atan2(here.y - east.y, east.x - here.x));
        List<Vector2f> spots = session.casebook().spots(page);
        List<FeatureSketch.Shown> shown = finds.discoveries().stream().filter(d -> d.part().startsWith(page.place() + "/") && session.plan().part(d.part()) != null)
                .map(d -> new FeatureSketch.Shown(session.plan().part(d.part()), session.trenches().sites(d.trenches())))
                .sorted(Comparator.comparingInt((FeatureSketch.Shown s) -> s.part().depthCm()).reversed()).toList(); // the lowest first
        List<TrenchSite> trenches = Stream.concat(shown.stream().flatMap(s -> s.trenches().stream()),
                session.trenches().all().stream().filter(t -> t.layers() > 0).map(Trench::site).filter(t -> spots.stream().anyMatch(p -> t.distance(p.x, p.y) <= 0))).distinct().toList();
        FeatureSketch.place(g, shown, trenches, spots, new TrenchSite("", here.x, here.y, yaw), RIGHT_X + RIGHT_W / 2f, 314, RIGHT_W - 40, 240);
    }

    private static void button(Graphics2D g, Rectangle at, String text, boolean primary) {
        Style.button(g, at.x, at.y, at.width, at.height, text, primary, false);
    }

    private void paintList(Graphics2D g) {
        Font name = Style.font(Font.PLAIN, 21);
        Font meta = Style.font(Font.ITALIC, 17);
        for (int row = 0; row < VISIBLE && scroll + row < pages.size(); row++) {
            int index = scroll + row;
            Page page = pages.get(index);
            float y = LIST_TOP + row * ROW;
            if (index == selected) {
                g.setColor(new Color(185, 138, 60, 62));
                g.fill(new RoundRectangle2D.Float(LIST_X, y - 2, LIST_W, ROW - 4, 14, 14));
            }
            if (page == NOTEBOOK) {
                g.setColor(new Color(0x5A6B62)); // a small cloth-bound book, with something new in it or not
                g.fill(new RoundRectangle2D.Float(LIST_X + 15, y + 9, 15, 20, 3, 3));
                g.setColor(Style.CREAM);
                g.fill(new Rectangle2D.Float(LIST_X + 19, y + 13, 8, 4));
                Style.text(g, "The old notebook", LIST_X + 44, y + 27, Style.font(Font.ITALIC, 21), Style.INK);
                if (notebook().unread() > 0) {
                    g.setColor(Style.RUST);
                    g.fill(new Ellipse2D.Float(LIST_X + LIST_W - 26, y + 15, 10, 10));
                }
                continue;
            }
            if (page.mystery != null) {
                g.setStroke(new BasicStroke(1.4f)); // a loose sheet, with nothing much written on it yet
                g.setColor(Style.CREAM);
                g.fill(new Rectangle2D.Float(LIST_X + 15, y + 9, 15, 20));
                g.setColor(Style.FADED);
                g.draw(new Rectangle2D.Float(LIST_X + 15, y + 9, 15, 20));
                for (int i = 0; i < 3; i++) {
                    g.draw(new Line2D.Float(LIST_X + 18, y + 14 + i * 4, LIST_X + (i == 2 ? 23 : 27), y + 14 + i * 4));
                }
                Style.text(g, page.mystery.riddle().title(), LIST_X + 44, y + 27, Style.font(Font.ITALIC, 21), Style.INK);
                Style.right(g, page.mystery.answer() == null ? "still wondering" : "settled, for now", LIST_X + LIST_W - (hasNews(page.mystery) ? 34 : 14), y + 26,
                        meta, Style.FADED);
                if (hasNews(page.mystery)) {
                    g.setColor(Style.RUST);
                    g.fill(new Ellipse2D.Float(LIST_X + LIST_W - 26, y + 15, 10, 10));
                }
                continue;
            }
            if (page.closing != null) {
                g.setColor(Style.BRASS);
                g.fill(new Ellipse2D.Float(LIST_X + 14, y + 11, 16, 16));
                g.setColor(Style.CREAM);
                g.fill(new Ellipse2D.Float(LIST_X + 19, y + 9, 14, 14)); // a waning moon
                Style.text(g, "Season " + page.closing.season(), LIST_X + 44, y + 27, Style.font(Font.ITALIC, 21), Style.INK);
                Style.right(g, "looking back", LIST_X + LIST_W - 14, y + 26, meta, Style.FADED);
                continue;
            }
            if (page.find == null) {
                boolean pot = page.pot != null;
                g.setStroke(new BasicStroke(2.4f));
                g.setColor(pot ? new Color(MaterialClass.POTTERY.accent) : Style.INK);
                g.draw(pot ? new Ellipse2D.Float(LIST_X + 15, y + 12, 14, 14) : new Rectangle(LIST_X + 16, Math.round(y) + 13, 12, 12));
                String title = pot ? page.pot.vessel().name() : page.discovery.feature().label;
                Style.text(g, Style.fit(g, title, name, 292), LIST_X + 44, y + 27, name, Style.INK);
                Style.text(g, (pot ? page.pot.vessel().era() : Era.ROMAN).label, LIST_X + 348, y + 26, meta, Style.FADED);
                Style.right(g, pot ? "mended" : "left in place", LIST_X + LIST_W - 14, y + 26, meta, Style.FADED);
                continue;
            }
            FindLog.Entry entry = page.find;
            ArtefactDefinition d = entry.definition();
            g.setColor(new Color(d.material().accent));
            g.fill(new Ellipse2D.Float(LIST_X + 14, y + 11, 16, 16));
            g.setStroke(new BasicStroke(1.2f));
            g.setColor(new Color(60, 40, 20, 110));
            g.draw(new Ellipse2D.Float(LIST_X + 14, y + 11, 16, 16));
            Style.text(g, Style.fit(g, entry.title(), name, 292), LIST_X + 44, y + 27, name,
                    entry.isInHand() ? Style.INK : Style.FADED);
            if (entry.isCleaned()) {
                Style.text(g, d.era().label, LIST_X + 348, y + 26, meta, Style.FADED);
                if (entry.isSold() || entry.isReturned() || entry.isLeft()) {
                    Style.right(g, entry.isSold() ? "sold" : entry.isLeft() ? "left behind" : "returned", LIST_X + LIST_W - 14, y + 26, meta, Style.FADED);
                } else if (!entry.isKeepsake()) {
                    Style.stars(g, d.rarity(), LIST_X + 452, y + 20, 13);
                }
            } else {
                Style.right(g, "needs cleaning", LIST_X + LIST_W - 14, y + 26, meta, Style.RUST);
            }
        }
        if (pages.size() > VISIBLE) {
            float track = VISIBLE * ROW - 8;
            float thumb = track * VISIBLE / pages.size();
            float at = (track - thumb) * scroll / (pages.size() - VISIBLE);
            g.setColor(new Color(120, 90, 50, 40));
            g.fill(new RoundRectangle2D.Float(LIST_X + LIST_W + 8, LIST_TOP, 6, track, 6, 6));
            g.setColor(new Color(120, 90, 50, 150));
            g.fill(new RoundRectangle2D.Float(LIST_X + LIST_W + 8, LIST_TOP + at, 6, thumb, 6, 6));
        }
    }

    /** Before cleaning: only what eyes, hands and the detector could tell in the field. */
    private void paintMystery(Graphics2D g, FindLog.Entry entry) {
        ArtefactDefinition d = entry.definition();
        float cx = RIGHT_X + RIGHT_W / 2f;
        g.setColor(new Color(110, 78, 40, 30));
        g.fill(new Ellipse2D.Float(cx - 142, 98, 284, 284));
        Style.text(g, "First impressions", RIGHT_X, 66, Style.font(Font.ITALIC, 20), Style.FADED);
        Font title = Style.font(Font.BOLD, 30);
        Style.centred(g, Style.fit(g, entry.title(), title, RIGHT_W), cx, 436, title, Style.INK);
        Style.centred(g, entry.firstImpression(), cx, 466, Style.font(Font.ITALIC, 20), Style.FADED);
        Style.rule(g, RIGHT_X + 90, RIGHT_X + RIGHT_W - 90, 484);
        Style.paragraph(g, "Needs cleaning at the bench. Until the soil is off there is no telling its name, its age or what it is worth.",
                RIGHT_X + 4, 518, RIGHT_W - 8, 29, Style.font(Font.PLAIN, 21), Style.INK);
        facts(g, new String[] {"Material", "Reading", "Depth", "Weight"},
                new String[] {"Maybe " + d.material().guess, reading(d), entry.depthCm() + " cm", entry.roughWeight()});
        foundLine(g, entry);
    }

    private static String reading(ArtefactDefinition d) {
        return d.material().voice == null ? "Silent" : "VDI " + d.vdi();
    }

    /**
     * A slice through the ground down the margin.
     *
     * @param depthCm where a find lay, or -1 for none
     * @param part    what else the slice goes through, or null
     * @param dug     whether somebody dug a small hole to put it there
     */
    private static void section(Graphics2D g, Layer here, int depthCm, Part part, boolean dug) {
        float x = RIGHT_X + RIGHT_W - 74;
        float top = 116;
        float w = 58;
        float cm = dug ? 1.5f : 2.45f; // a keepsake's words start higher up the page
        for (int i = 0; i <= TrenchWorks.LAYERS; i++) {
            Tint t = TrenchWorks.soil(i);
            boolean mine = here == null || i == here.ordinal();
            g.setColor(new Color(t.r(), t.g(), t.b(), mine ? 1 : 0.62f));
            float from = i == 0 ? 0 : TrenchWorks.bottom(i - 1) * cm;
            g.fill(new Rectangle2D.Float(x, top + from, w, (i < TrenchWorks.LAYERS ? TrenchWorks.bottom(i) * cm : TrenchWorks.CLAY * cm + 24) - from));
        }
        Shape clip = g.getClip();
        g.clip(new Rectangle2D.Float(x, top, w, TrenchWorks.CLAY * cm + 24));
        if (part != null) { // beside the find, or across the whole slice if this is its own page
            float from = depthCm < 0 ? 0 : 0.46f * w;
            FeatureSketch.cut(g, part, x + from, top, w - from, cm);
        }
        float at = x + w * (part == null ? 0.5f : 0.24f);
        if (dug) {
            Path2D hole = new Path2D.Float();
            hole.moveTo(at - 17, top);
            hole.curveTo(at - 13, top + depthCm * cm + 12, at + 13, top + depthCm * cm + 12, at + 17, top);
            hole.closePath();
            g.setColor(new Color(0x6E573A));
            g.fill(hole);
            g.setStroke(new BasicStroke(1.3f));
            g.setColor(Style.alpha(Style.INK, 0.75f));
            g.draw(hole);
        }
        g.setClip(clip);
        g.setStroke(new BasicStroke(1.3f));
        g.setColor(Style.alpha(Style.INK, 0.7f));
        g.draw(new Rectangle2D.Float(x, top, w, TrenchWorks.CLAY * cm + 24));
        if (here != null) {
            float from = here.ordinal() == 0 ? 0 : TrenchWorks.bottom(here.ordinal() - 1) * cm;
            g.draw(new Rectangle2D.Float(x, top + from, w, TrenchWorks.bottom(here.ordinal()) * cm - from));
            Style.centred(g, here.label, x + w / 2, top + TrenchWorks.CLAY * cm + 44, Style.font(Font.ITALIC, 15), Style.FADED);
        }
        g.setColor(new Color(0x6F8A3C));
        for (int i = 0; i < 13; i++) {
            float bx = x + 2 + i * 4.5f;
            g.draw(new Line2D.Float(bx, top, bx + (i % 3 - 1) * 2, top - 7 - i % 2 * 3));
        }
        if (depthCm >= 0) {
            float y = top + Math.min(depthCm, TrenchWorks.CLAY) * cm;
            g.setColor(Style.CREAM);
            g.fill(new Ellipse2D.Float(at - 7, y - 7, 14, 14));
            g.setColor(Style.RUST);
            g.fill(new Ellipse2D.Float(at - 5, y - 5, 10, 10));
        }
    }

    /** Something this find lay right beside, or in, or on, if a trench has shown it, or null. */
    private Part beside(FindLog.Entry entry) {
        GameSession session = getState(GameSession.class);
        return session.finds().discoveries().stream().map(d -> session.plan().part(d.part())).filter(p -> p != null
                        && p.distance(entry.x(), entry.z()) < 0.8f
                        && session.trenches().sites(shownIn(p)).stream().anyMatch(t -> t.distance(entry.x(), entry.z()) < 0.6f))
                .min(Comparator.comparingDouble(p -> p.distance(entry.x(), entry.z()))).orElse(null);
    }

    private List<String> shownIn(Part part) {
        return getState(GameSession.class).finds().discoveries().stream().filter(d -> d.part().equals(part.id())).findFirst().orElseThrow().trenches();
    }

    private void paintPot(Graphics2D g, Trenches.Pot pot) {
        Vessel v = pot.vessel();
        float cx = RIGHT_X + RIGHT_W / 2f;
        g.setColor(new Color(110, 78, 40, 30));
        g.fill(new Ellipse2D.Float(cx - 142, 98, 284, 284));
        Style.text(g, "The broken edges fit", RIGHT_X, 66, Style.font(Font.ITALIC, 20), Style.FADED);
        heading(g, v.name(), "Mended from " + pot.sherds().size() + " sherds  \u00b7  " + v.era().label + ", " + v.era().span, v.note());
        int depth = (int) Math.round(pot.sherds().stream().mapToInt(FindLog.Entry::depthCm).average().orElse(0));
        section(g, pot.layer(), depth, null, false);
        facts(g, new String[] {"Material", "Reading", "Depth", "Height"},
                new String[] {MaterialClass.POTTERY.label, "Silent", depth + " cm", v.height() + " cm"});
        Style.text(g, "Pale plaster fills the gaps. The sherds came from " + pot.layer().phrase + ".", RIGHT_X, 703, Style.font(Font.ITALIC, 17), Style.FADED);
    }

    private void paintDiscovery(Graphics2D g, FindLog.Discovery d) {
        Feature f = d.feature();
        Style.text(g, "Uncovered, and left where it lies", RIGHT_X, 66, Style.font(Font.ITALIC, 20), Style.FADED);
        GameSession session = getState(GameSession.class);
        Part part = session.plan().part(d.part());
        List<TrenchSite> all = session.trenches().sites(d.trenches());
        List<TrenchSite> trenches = together(part, all);
        TrenchSite axes = axes(d, part, trenches);
        boolean whole = d.seen() >= WHOLE;
        if (whole && f.halfX > Feature.FLOOR.halfX && Math.abs(part.length() - 2 * f.halfX) < 0.01f) {
            FeatureSketch.plan(g, f, RIGHT_X + (RIGHT_W - 84) / 2f, 228, RIGHT_W - 110);
        } else {
            FeatureSketch.part(g, part, trenches, axes, RIGHT_X + (RIGHT_W - 84) / 2f, 228, RIGHT_W - 110);
        }
        Vector2f size = part.extent(trenches, axes);
        heading(g, f.label, Era.ROMAN.label + ", " + Era.ROMAN.span, f.note);
        section(g, null, -1, part, false);
        String from = Layer.at(part.depthCm()).label.replace(" layer", "");
        facts(g, new String[] {"Drawn", "Starts in", "Depth", whole ? "Size" : "In view"}, new String[] {"From above", from,
                part.baseCm() - part.depthCm() < 20 ? part.depthCm() + " cm" : part.depthCm() + "\u2013" + part.baseCm() + " cm",
                String.format("%.1f \u00d7 %.1f m", size.x, size.y)});
        Style.text(g, trenches.size() < all.size() ? "The most you have seen of it. Another trench met it further along."
                        : (trenches.size() > 1 ? "In your trenches " : "In a trench ") + d.spot().label + "."
                        + (whole ? "" : " It runs on under the turf."), RIGHT_X, 703, Style.font(Font.ITALIC, 17), Style.FADED);
    }

    /** Of several trenches that met the same thing, the neighbours that show most of it together. */
    private static List<TrenchSite> together(Part part, List<TrenchSite> all) {
        return TrenchSites.sideBySide(all).stream()
                .max(Comparator.comparingDouble(g -> part.share(g))).orElse(List.of());
    }

    /** Which way to hold the paper for these trenches: along whatever they show. */
    private static TrenchSite axes(FindLog.Discovery d, Part part, List<TrenchSite> trenches) {
        if (trenches.stream().anyMatch(t -> t.distance(d.x(), d.z()) <= 0)) {
            return new TrenchSite("", d.x(), d.z(), d.yaw());
        }
        TrenchSite first = trenches.get(0);
        return new TrenchSite("", first.x(), first.z(), part.heading(first.x(), first.z()));
    }

    private static void heading(Graphics2D g, String title, String below, String note) {
        float cx = RIGHT_X + RIGHT_W / 2f;
        Font bold = Style.font(Font.BOLD, 30);
        Style.centred(g, Style.fit(g, title, bold, RIGHT_W), cx, 436, bold, Style.INK);
        Style.centred(g, below, cx, 466, Style.font(Font.ITALIC, 20), Style.FADED);
        Style.rule(g, RIGHT_X + 90, RIGHT_X + RIGHT_W - 90, 484);
        Style.note(g, note, RIGHT_X + 4, 518, RIGHT_W - 8);
    }

    private static void facts(Graphics2D g, String[] labels, String[] values) {
        float[] col = {RIGHT_X, RIGHT_X + 140, RIGHT_X + 262, RIGHT_X + 384};
        for (int i = 0; i < 4; i++) {
            Style.text(g, labels[i], col[i], 652, Style.font(Font.ITALIC, 17), Style.FADED);
            Style.text(g, values[i], col[i], 677, Style.font(Font.PLAIN, 20), Style.INK);
        }
    }

    private void foundLine(Graphics2D g, FindLog.Entry entry) {
        String where = entry.layer().isEmpty() ? "Found " + entry.spot().label + (entry.tidy() ? ". A neat recovery." : ".")
                : "Found in " + Layer.valueOf(entry.layer()).phrase + " of a trench " + entry.spot().label + ".";
        Font f = Style.snug(g, where, Style.font(Font.ITALIC, 17), RIGHT_W);
        Style.text(g, where, RIGHT_X, 703, f, Style.FADED);
        if (!entry.layer().isEmpty() || entry.isKeepsake()) {
            section(g, entry.layer().isEmpty() ? Layer.TOPSOIL : Layer.valueOf(entry.layer()), entry.depthCm(), beside(entry), entry.isKeepsake());
        }
    }

    private void paintStory(Graphics2D g, FindLog.Entry entry) {
        ArtefactDefinition d = entry.definition();
        float cx = RIGHT_X + RIGHT_W / 2f;
        g.setColor(new Color(110, 78, 40, 30));
        g.fill(new Ellipse2D.Float(cx - 142, 98, 284, 284));
        Style.text(g, "Looked like: \u201c" + d.provisionalName() + "\u201d", RIGHT_X, 66, Style.font(Font.ITALIC, 20), Style.FADED);

        Font title = Style.font(Font.BOLD, 30);
        Style.centred(g, Style.fit(g, d.name(), title, RIGHT_W), cx, 436, title, Style.INK);
        Style.centred(g, entry.specimen().condition().label + "  \u00b7  " + d.era().label + ", " + d.era().span, cx, 466,
                Style.font(Font.ITALIC, 20), Style.FADED);
        Style.rule(g, RIGHT_X + 90, RIGHT_X + RIGHT_W - 90, 484);
        Style.note(g, d.note(), RIGHT_X + 4, 518, RIGHT_W - 8);

        if (question == Question.LAY_BACK) {
            askToLayBack(g);
            return;
        }
        String price = Style.pounds(entry.isSold() ? entry.soldFor() : entry.specimen().value());
        facts(g, new String[] {"Material", "Reading", "Depth", entry.isSold() ? "Sold for" : "Value"},
                new String[] {d.material().label, reading(d), entry.depthCm() + " cm", entry.isReturned() ? "Returned"
                        : entry.isLeft() ? "Left behind" : price});
        if (question == Question.SELL) {
            Style.text(g, "Part with a treasure for good? You keep its story, not the thing itself.", RIGHT_X, 703,
                    Style.font(Font.ITALIC, 17), Style.RUST);
            button(g, CONFIRM_BUTTON, "Yes, for " + price, false);
            button(g, SELL_BUTTON, "Keep it", true);
            return;
        }
        foundLine(g, entry);
        if (entry.isForSale()) {
            button(g, LAY_BUTTON, "Lay it back", false);
            button(g, SELL_BUTTON, "Sell for " + price, true);
        } else if (entry.isReturned()) {
            backWhereItWas(g);
        }
    }

    private static void askToLayBack(Graphics2D g) {
        Style.paragraph(g, "It goes back where you found it, for good. Nobody pays you, and nobody needs to know.", RIGHT_X + 4, 664,
                RIGHT_W - 60, 27, Style.font(Font.ITALIC, 20), Style.RUST);
        button(g, LAY_CONFIRM, "Lay it back", false);
        button(g, SELL_BUTTON, "Keep it", true);
    }

    private static void backWhereItWas(Graphics2D g) {
        Style.right(g, "Back where it was, with the turf pressed down.", RIGHT_X + RIGHT_W, 745, Style.font(Font.ITALIC, 18), Style.FADED);
    }

    /** Something somebody left on purpose: whose it was, how long ago, and the last thing they wrote. */
    private void paintKeepsake(Graphics2D g, FindLog.Entry entry) {
        GameSession session = getState(GameSession.class);
        ArtefactDefinition d = entry.definition();
        Keepsake keepsake = session.keepsakes().get(entry.keepsake());
        boolean first = keepsake.by() == Keepsake.FIRST_WRITER;
        float cx = RIGHT_X + RIGHT_W / 2f;
        g.setColor(new Color(110, 78, 40, 30));
        g.fill(new Ellipse2D.Float(cx - 98, 88, 196, 196));
        Style.text(g, "Looked like: \u201c" + d.provisionalName() + "\u201d", RIGHT_X, 66, Style.font(Font.ITALIC, 20), Style.FADED);
        Font title = Style.font(Font.BOLD, 30);
        Style.centred(g, Style.fit(g, d.name(), title, RIGHT_W), cx, 322, title, Style.INK);
        String whose = first ? "Left by whoever had the notebook first, some time before you"
                : "Left " + PlainWords.number(session.season() - keepsake.left()) + " seasons ago by " + session.people().all().get(keepsake.by()).voice().who;
        Style.centred(g, whose, cx, 350, Style.snug(g, whose, Style.font(Font.ITALIC, 20), RIGHT_W), Style.FADED);
        Style.rule(g, RIGHT_X + 90, RIGHT_X + RIGHT_W - 90, 366);

        float x = RIGHT_X + 4;
        float w = RIGHT_W - 8;
        String note = d.note() + (!first && session.wasFound(keepsake) ? " Somebody dug this up once already, and thought it looked better here." : "");
        boolean roomy = Style.wrap(g, note, Style.font(Font.PLAIN, 19), w).size() <= 5; // the last line may run to three
        float y = Style.paragraph(g, note, x, 396, w, roomy ? 26 : 22, Style.font(Font.PLAIN, roomy ? 19 : 17), Style.INK);
        if (first) {
            y = Style.paragraph(g, "Told you. Mostly picnics. M.", x + 30, y + 14, w - 40, 30, Hand.M.font(26), Hand.M.ink());
            Style.paragraph(g, "Went down first thing, and it was this. Laughed until the farmer looked over. I've put it back where M. hid it. "
                    + "Somebody else should have a turn.", x + 14, y + 10, w - 28, 29, Hand.FIRST.font(18), Hand.FIRST.ink());
        } else {
            Hand hand = Hand.of(session.people().all(), keepsake.by());
            String last = session.people().all().get(keepsake.by()).last();
            Font label = Style.font(Font.ITALIC, 18);
            if (last.isEmpty()) {
                Style.text(g, "They left the last page empty.", x, y + 14, label, Style.FADED);
            } else {
                Style.text(g, "The last thing they wrote:", x, y + 8, label, Style.FADED);
                Font written = hand.font(Style.wrap(g, last, hand.font(21), w - 28).size() > 2 ? 17 : 21);
                Style.paragraph(g, last, x + 14, y + 37, w - 28, 27, written, hand.ink());
            }
        }

        if (question == Question.LAY_BACK) {
            askToLayBack(g);
            return;
        }
        facts(g, new String[] {"Material", "Reading", "Depth", "Value"}, new String[] {d.material().label, reading(d),
                entry.depthCm() + " cm", entry.isReturned() ? "Returned" : entry.isLeft() ? "Left behind" : "Not for sale"});
        foundLine(g, entry);
        if (entry.isInHand()) {
            button(g, LAY_BUTTON, "Lay it back", false);
        } else if (entry.isReturned()) {
            backWhereItWas(g);
        }
    }

    @Override
    protected void cleanup(Application app) {
        app.getInputManager().removeListener(this);
        portrait.dispose();
        node.removeFromParent();
    }

    @Override
    protected void onEnable() {
    }

    @Override
    protected void onDisable() {
    }
}
