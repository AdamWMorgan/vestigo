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
import game.artefact.FindLog;
import game.audio.AudioState;
import game.world.WorldState;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

/** The field journal: every find on the left page, the story of the chosen one on the right. */
public final class JournalState extends BaseAppState implements ActionListener, AnalogListener {
    private static final int W = 1240;
    private static final int H = 800;
    private static final int ROW = 46;
    private static final int LIST_TOP = 168;
    private static final int VISIBLE = 11;
    private static final int LIST_X = 48;
    private static final int LIST_W = 530;
    private static final int RIGHT_X = 672;
    private static final int RIGHT_W = 510;

    private final Node node = new Node("Journal");
    private PaintedPanel book;
    private ItemPreview portrait;
    private ModeState mode;
    private FindLog finds;
    private boolean open;
    private int selected;
    private int scroll;
    private int seen;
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
        int row = (int) Math.floor((y - LIST_TOP) / ROW);
        if (x > LIST_X && x < LIST_X + LIST_W && row >= 0 && row < VISIBLE) {
            select(scroll + row);
        }
    }

    private void select(int index) {
        List<FindLog.Entry> entries = finds.entries();
        if (index < 0 || index >= entries.size() || index == selected) {
            return;
        }
        selected = index;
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
            ArtefactDefinition d = finds.entries().get(selected).definition();
            portrait.show(getState(GameSession.class).registry().encrusted(d, 1));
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
        Style.right(g, entries.size() + " / " + finds.total(), LIST_X + LIST_W, 82, Style.font(Font.BOLD, 34), Style.INK);
        Style.right(g, "recovered", LIST_X + LIST_W, 112, Style.font(Font.ITALIC, 20), Style.FADED);
        Style.rule(g, LIST_X, LIST_X + LIST_W, 134);

        if (entries.isEmpty()) {
            Style.paragraph(g, "Nothing yet. The meadow is quiet, the light is good, and somewhere under the turf "
                    + "there are " + finds.total() + " things waiting to be noticed.", LIST_X + 8, 200, LIST_W - 30, 32, Style.font(Font.PLAIN, 22), Style.INK);
            Style.paragraph(g, "Try the earthwork at the end of the path first. Soldiers were always dropping things.",
                    RIGHT_X, 200, RIGHT_W - 20, 32, Style.font(Font.ITALIC, 22), Style.FADED);
        } else {
            paintList(g, entries);
            paintStory(g, entries.get(selected));
        }

        Style.rule(g, LIST_X, LIST_X + LIST_W, 706);
        Style.text(g, "Estimated value", LIST_X + 8, 738, Style.font(Font.ITALIC, 20), Style.FADED);
        Style.right(g, "\u00a3" + String.format("%,d", finds.value()), LIST_X + LIST_W, 740, Style.font(Font.BOLD, 26), Style.INK);
        Style.right(g, "Click or use the arrow keys to browse   \u00b7   Tab to close", RIGHT_X + RIGHT_W, 740, Style.font(Font.ITALIC, 18), Style.FADED);
    }

    private void paintList(Graphics2D g, List<FindLog.Entry> entries) {
        Font name = Style.font(Font.PLAIN, 21);
        Font meta = Style.font(Font.ITALIC, 17);
        for (int row = 0; row < VISIBLE && scroll + row < entries.size(); row++) {
            int index = scroll + row;
            ArtefactDefinition d = entries.get(index).definition();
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
            Style.text(g, Style.fit(g, d.name(), name, 292), LIST_X + 44, y + 27, name, Style.INK);
            Style.text(g, d.era().label, LIST_X + 348, y + 26, meta, Style.FADED);
            Style.stars(g, d.rarity(), LIST_X + 452, y + 20, 13);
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

    private void paintStory(Graphics2D g, FindLog.Entry entry) {
        ArtefactDefinition d = entry.definition();
        float cx = RIGHT_X + RIGHT_W / 2f;
        g.setColor(new Color(110, 78, 40, 30));
        g.fill(new Ellipse2D.Float(cx - 142, 98, 284, 284));
        Style.text(g, "Looked like: \u201c" + d.provisionalName() + "\u201d", RIGHT_X, 66, Style.font(Font.ITALIC, 20), Style.FADED);

        Font title = Style.font(Font.BOLD, 30);
        Style.centred(g, Style.fit(g, d.name(), title, RIGHT_W), cx, 436, title, Style.INK);
        Style.centred(g, d.era().label + ", " + d.era().span, cx, 466, Style.font(Font.ITALIC, 20), Style.FADED);
        Style.rule(g, RIGHT_X + 90, RIGHT_X + RIGHT_W - 90, 484);
        Style.paragraph(g, d.note(), RIGHT_X + 4, 518, RIGHT_W - 8, 29, Style.font(Font.PLAIN, 21), Style.INK);

        Font label = Style.font(Font.ITALIC, 17);
        Font value = Style.font(Font.PLAIN, 20);
        float[] col = {RIGHT_X, RIGHT_X + 140, RIGHT_X + 262, RIGHT_X + 384};
        String[] labels = {"Material", "Reading", "Depth", "Value"};
        String[] values = {d.material().label, "VDI " + d.vdi(), entry.depthCm() + " cm", d.valuePounds() == 0 ? "Sentimental" : "\u00a3" + String.format("%,d", d.valuePounds())};
        for (int i = 0; i < 4; i++) {
            Style.text(g, labels[i], col[i], 652, label, Style.FADED);
            Style.text(g, values[i], col[i], 677, value, Style.INK);
        }
        Style.text(g, "Found " + entry.spot().label + (entry.tidy() ? ". A neat recovery." : "."), RIGHT_X, 707, label, Style.FADED);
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
