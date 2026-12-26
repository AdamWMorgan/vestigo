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
import com.jme3.math.Vector2f;
import com.jme3.renderer.Camera;
import com.jme3.scene.Node;
import game.GameSession;
import game.ModeState;
import game.artefact.ArtefactDefinition;
import game.artefact.AssetRegistry;
import game.artefact.FindLog;
import game.artefact.Rarity;
import game.audio.AudioState;
import game.world.WorldState;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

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
    private static final Rectangle SCRAP_BUTTON = new Rectangle(LIST_X + LIST_W - 270, 640, 270, 46);
    private static final Rectangle SELL_BUTTON = new Rectangle(RIGHT_X + RIGHT_W - 200, 716, 200, 46);
    /** Away from the first button, so a double click never parts with a treasure. */
    private static final Rectangle CONFIRM_BUTTON = new Rectangle(RIGHT_X, 716, 230, 46);

    private final Node node = new Node("Journal");
    private PaintedPanel book;
    private ItemPreview portrait;
    private ModeState mode;
    private FindLog finds;
    private boolean open;
    private int selected;
    private int scroll;
    private int seen;
    /** Asked to sell a treasure, and waiting to hear if that was meant. */
    private boolean confirming;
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
        in.addMapping("journal.click", new MouseButtonTrigger(MouseInput.BUTTON_LEFT));
        in.addMapping("journal.wheelup", new MouseAxisTrigger(MouseInput.AXIS_WHEEL, false));
        in.addMapping("journal.wheeldown", new MouseAxisTrigger(MouseInput.AXIS_WHEEL, true));
        in.addListener(this, "journal.up", "journal.down", "journal.click", "journal.wheelup", "journal.wheeldown");
    }

    @Override
    public void onAction(String name, boolean pressed, float tpf) {
        if (!pressed || !open) {
            return;
        }
        switch (name) {
            case "journal.up" -> select(selected - 1);
            case "journal.down" -> select(selected + 1);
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
        FindLog.Entry entry = finds.entries().isEmpty() ? null : finds.entries().get(selected);
        if (confirming) {
            if (CONFIRM_BUTTON.contains(x, y)) {
                sell(List.of(entry));
            } else {
                confirming = false;
                paint();
            }
            return;
        }
        if (SCRAP_BUTTON.contains(x, y) && !finds.scrap().isEmpty()) {
            sell(finds.scrap());
            return;
        }
        if (entry != null && entry.isForSale() && SELL_BUTTON.contains(x, y)) {
            if (entry.definition().rarity() == Rarity.TREASURE) {
                confirming = true;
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

    private void sell(List<FindLog.Entry> lot) {
        confirming = false;
        finds.sell(lot);
        getState(AudioState.class).coins();
        paint();
    }

    private void select(int index) {
        List<FindLog.Entry> entries = finds.entries();
        if (index < 0 || index >= entries.size() || index == selected) {
            return;
        }
        selected = index;
        confirming = false;
        scroll = Math.max(selected - VISIBLE + 1, Math.min(scroll, selected));
        getState(AudioState.class).page();
        refresh();
    }

    private void scrollTo(int row) {
        int clamped = Math.max(0, Math.min(row, finds.entries().size() - VISIBLE));
        if (clamped != scroll) {
            scroll = clamped;
            paint();
        }
    }

    @Override
    public void update(float tpf) {
        boolean wanted = mode.mode() == ModeState.Mode.JOURNAL;
        if (wanted != open) {
            open = wanted;
            confirming = false;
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
        }
    }

    private void show() {
        ((SimpleApplication) getApplication()).getGuiNode().attachChild(node);
        int count = finds.entries().size();
        if (count != seen) { // open at the newest find
            seen = count;
            selected = count - 1;
            scroll = Math.max(0, count - VISIBLE);
        }
        refresh();
    }

    private void refresh() {
        paint();
        if (finds.entries().isEmpty()) {
            portrait.setVisible(false);
        } else {
            FindLog.Entry entry = finds.entries().get(selected);
            AssetRegistry registry = getState(GameSession.class).registry();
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
        float size = 300;
        portrait.place(x + (RIGHT_X + (RIGHT_W - size) / 2) * scale, y + (H - 392) * scale, 11, size * scale);
    }

    private void paintBook(Graphics2D g) {
        Style.card(g, W, H, 1);
        // Gutter shadow between the two pages
        int mid = W / 2 + 5;
        g.setPaint(new GradientPaint(mid - 44, 0, new Color(90, 58, 26, 0), mid, 0, new Color(90, 58, 26, 70)));
        g.fillRect(mid - 44, 14, 44, H - 31);
        g.setPaint(new GradientPaint(mid, 0, new Color(90, 58, 26, 58), mid + 44, 0, new Color(90, 58, 26, 0)));
        g.fillRect(mid, 14, 44, H - 31);

        List<FindLog.Entry> entries = finds.entries();
        Style.text(g, "Field Journal", LIST_X + 6, 82, Style.font(Font.PLAIN, 46), Style.INK);
        Style.text(g, "River meadow, by the old fortress", LIST_X + 8, 112, Style.font(Font.ITALIC, 20), Style.FADED);
        int kinds = finds.kinds();
        if (kinds > 0) {
            Style.right(g, kinds + (kinds == 1 ? " kind" : " kinds"), LIST_X + LIST_W, 82, Style.font(Font.BOLD, 30), Style.INK);
        }
        String learned = kinds == 0 ? "nothing recognised yet"
                : "recognised, from " + finds.eras() + (finds.eras() == 1 ? " era" : " eras");
        Style.right(g, learned, LIST_X + LIST_W, 112, Style.font(Font.ITALIC, 20), Style.FADED);
        Style.rule(g, LIST_X, LIST_X + LIST_W, 134);

        if (entries.isEmpty()) {
            Style.paragraph(g, "Nothing yet. The meadow is quiet, the light is good, and somewhere under the turf "
                    + "there are things waiting to be noticed.", LIST_X + 8, 200, LIST_W - 30, 32, Style.font(Font.PLAIN, 22), Style.INK);
            Style.paragraph(g, "Try the earthwork at the end of the path first. Soldiers were always dropping things.",
                    RIGHT_X, 200, RIGHT_W - 20, 32, Style.font(Font.ITALIC, 22), Style.FADED);
        } else {
            paintList(g, entries);
            FindLog.Entry entry = entries.get(selected);
            if (entry.isCleaned()) {
                paintStory(g, entry);
            } else {
                paintMystery(g, entry);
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
        if (!confirming) {
            Style.text(g, "Arrow keys to browse   \u00b7   Tab to close", RIGHT_X, 745, Style.font(Font.ITALIC, 18), Style.FADED);
        }
    }

    private static void button(Graphics2D g, Rectangle at, String text, boolean primary) {
        Style.button(g, at.x, at.y, at.width, at.height, text, primary, false);
    }

    private void paintList(Graphics2D g, List<FindLog.Entry> entries) {
        Font name = Style.font(Font.PLAIN, 21);
        Font meta = Style.font(Font.ITALIC, 17);
        for (int row = 0; row < VISIBLE && scroll + row < entries.size(); row++) {
            int index = scroll + row;
            FindLog.Entry entry = entries.get(index);
            ArtefactDefinition d = entry.definition();
            float y = LIST_TOP + row * ROW;
            if (index == selected) {
                g.setColor(new Color(185, 138, 60, 62));
                g.fill(new RoundRectangle2D.Float(LIST_X, y - 2, LIST_W, ROW - 4, 14, 14));
            }
            g.setColor(new Color(d.material().accent));
            g.fill(new Ellipse2D.Float(LIST_X + 14, y + 11, 16, 16));
            g.setStroke(new BasicStroke(1.2f));
            g.setColor(new Color(60, 40, 20, 110));
            g.draw(new Ellipse2D.Float(LIST_X + 14, y + 11, 16, 16));
            Style.text(g, Style.fit(g, entry.title(), name, 292), LIST_X + 44, y + 27, name, entry.isForSale() ? Style.INK : Style.FADED);
            if (entry.isCleaned()) {
                Style.text(g, d.era().label, LIST_X + 348, y + 26, meta, Style.FADED);
                if (entry.isSold()) {
                    Style.right(g, "sold", LIST_X + LIST_W - 14, y + 26, meta, Style.FADED);
                } else {
                    Style.stars(g, d.rarity(), LIST_X + 452, y + 20, 13);
                }
            } else {
                Style.right(g, "needs cleaning", LIST_X + LIST_W - 14, y + 26, meta, Style.RUST);
            }
        }
        if (entries.size() > VISIBLE) {
            float track = VISIBLE * ROW - 8;
            float thumb = track * VISIBLE / entries.size();
            float at = (track - thumb) * scroll / (entries.size() - VISIBLE);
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
                new String[] {"Maybe " + d.material().guess, "VDI " + d.vdi(), entry.depthCm() + " cm", entry.roughWeight()});
        foundLine(g, entry);
    }

    private static void facts(Graphics2D g, String[] labels, String[] values) {
        float[] col = {RIGHT_X, RIGHT_X + 140, RIGHT_X + 262, RIGHT_X + 384};
        for (int i = 0; i < 4; i++) {
            Style.text(g, labels[i], col[i], 652, Style.font(Font.ITALIC, 17), Style.FADED);
            Style.text(g, values[i], col[i], 677, Style.font(Font.PLAIN, 20), Style.INK);
        }
    }

    private static void foundLine(Graphics2D g, FindLog.Entry entry) {
        Style.text(g, "Found " + entry.whereabouts() + (entry.tidy() ? ". A neat recovery." : "."), RIGHT_X, 703, Style.font(Font.ITALIC, 17), Style.FADED);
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
        Style.paragraph(g, d.note(), RIGHT_X + 4, 518, RIGHT_W - 8, 29, Style.font(Font.PLAIN, 21), Style.INK);

        String price = Style.pounds(entry.isSold() ? entry.soldFor() : entry.specimen().value());
        facts(g, new String[] {"Material", "Reading", "Depth", entry.isSold() ? "Sold for" : "Value"},
                new String[] {d.material().label, "VDI " + d.vdi(), entry.depthCm() + " cm", price});
        if (confirming) {
            Style.text(g, "Part with a treasure for good? You keep its story, not the thing itself.", RIGHT_X, 703,
                    Style.font(Font.ITALIC, 17), Style.RUST);
            button(g, CONFIRM_BUTTON, "Yes, for " + price, false);
            button(g, SELL_BUTTON, "Keep it", true);
            return;
        }
        foundLine(g, entry);
        if (entry.isForSale()) {
            button(g, SELL_BUTTON, "Sell for " + price, true);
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
