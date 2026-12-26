package game.ui;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.math.Vector2f;
import com.jme3.renderer.Camera;
import com.jme3.scene.Node;
import game.artefact.ArtefactDefinition;
import game.artefact.FindLog;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;
import java.util.function.ToIntFunction;

/** Paper and ink around the bench: the satchel strip, the progress bar, the reveal card and two buttons. */
public final class BenchPanels {
    /** What a click on the panels asks for. */
    public enum Action {
        NONE, PICK, NEXT, LEAVE
    }

    private static final int STRIP_W = 320;
    private static final int STRIP_TOP = 72;
    private static final int ROW = 56;
    private static final int VISIBLE = 8;
    private static final int BAR_W = 520;
    private static final int BAR_H = 92;
    private static final int CARD_W = 470;
    private static final int CARD_H = 452;
    private static final int BUTTON_W = 270;
    private static final int BUTTON_H = 62;
    private static final int HINT_W = 980;
    private static final int HINT_H = 62;
    private static final int MARGIN = 20;

    private final Application app;
    private final Node node = new Node("Bench panels");
    private final PaintedPanel strip;
    private final PaintedPanel bar;
    private final PaintedPanel card;
    private final PaintedPanel next;
    private final PaintedPanel leave;
    private final PaintedPanel hint;

    private List<FindLog.Entry> waiting = List.of();
    private FindLog.Entry picked;
    private boolean revealed;
    private int scroll;
    private float shown;
    private int width;
    private int height;
    private float scale;
    private String stripPainted = "";
    private String barPainted = "";
    private String nextPainted = "";
    private String leavePainted = "";
    private String hintPainted = "";
    private FindLog.Entry cardPainted;

    public BenchPanels(Application app) {
        this.app = app;
        strip = add("Satchel strip");
        bar = add("Cleaning progress");
        card = add("Reveal card");
        next = add("Next button");
        leave = add("Leave button");
        hint = add("Bench hint");
        ((SimpleApplication) app).getGuiNode().attachChild(node);
    }

    private PaintedPanel add(String name) {
        PaintedPanel p = new PaintedPanel(name, app.getAssetManager());
        p.setOpacity(0);
        node.attachChild(p);
        return p;
    }

    /**
     * @param shown    0..1, how far the panels have faded in
     * @param current  the find on the mat, or null
     * @param cleaned  0..1
     * @param progress percentage cleaned of any waiting find
     */
    public void update(float tpf, float shown, Vector2f cursor, FindLog finds, FindLog.Entry current, float cleaned,
                       ToIntFunction<FindLog.Entry> progress, String advice) {
        this.shown = shown;
        if (shown <= 0) {
            hideAll();
            return;
        }
        Camera cam = app.getCamera();
        if (cam.getWidth() != width || cam.getHeight() != height) {
            width = cam.getWidth();
            height = cam.getHeight();
            scale = Style.scale(cam);
            stripPainted = barPainted = nextPainted = leavePainted = hintPainted = "";
            cardPainted = null;
        }
        waiting = finds.uncleaned();
        revealed = current != null && current.isCleaned();
        updateStrip(cursor, current, progress);
        updateBar(tpf, current, cleaned);
        updateCard(tpf, current, finds);
        updateButtons(tpf, cursor);
        updateHint(tpf, advice);
    }

    private void hideAll() {
        for (PaintedPanel p : new PaintedPanel[] {strip, bar, card, next, leave, hint}) {
            if (p.getOpacity() > 0) {
                p.setOpacity(0);
            }
        }
    }

    private void fade(PaintedPanel p, boolean on, float tpf) {
        float goal = on ? shown : 0;
        p.setOpacity(Math.min(shown, p.getOpacity() + (goal - p.getOpacity()) * Math.min(1, tpf * 8)));
    }

    // --- mouse -------------------------------------------------------------------------

    /** True when the cursor is over paper rather than over the bench. */
    public boolean covers(Vector2f cursor) {
        return over(strip, cursor) || over(card, cursor) || over(next, cursor) || over(leave, cursor);
    }

    public Action click(Vector2f cursor) {
        if (over(leave, cursor)) {
            return Action.LEAVE;
        }
        if (over(next, cursor)) {
            return Action.NEXT;
        }
        int row = rowAt(cursor);
        if (row >= 0) {
            picked = waiting.get(row);
            return Action.PICK;
        }
        return Action.NONE;
    }

    public FindLog.Entry picked() {
        return picked;
    }

    public void scroll(int by) {
        scroll += by;
    }

    private static boolean over(PaintedPanel p, Vector2f cursor) {
        float x = cursor.x - p.getLocalTranslation().x;
        float y = cursor.y - p.getLocalTranslation().y;
        return p.getOpacity() > 0.3f && x >= 0 && y >= 0 && x < p.pixelWidth() && y < p.pixelHeight();
    }

    private int rowAt(Vector2f cursor) {
        if (!over(strip, cursor)) {
            return -1;
        }
        float y = (strip.pixelHeight() - (cursor.y - strip.getLocalTranslation().y)) / scale - STRIP_TOP;
        int row = (int) Math.floor(y / ROW);
        return row >= 0 && row < VISIBLE && scroll + row < waiting.size() ? scroll + row : -1;
    }

    // --- satchel -----------------------------------------------------------------------

    private void updateStrip(Vector2f cursor, FindLog.Entry current, ToIntFunction<FindLog.Entry> progress) {
        scroll = Math.max(0, Math.min(scroll, waiting.size() - VISIBLE));
        int hover = rowAt(cursor);
        StringBuilder state = new StringBuilder().append(hover).append('/').append(scroll).append('/').append(waiting.indexOf(current));
        for (int i = scroll; i < Math.min(waiting.size(), scroll + VISIBLE); i++) {
            state.append('/').append(waiting.get(i).definition().id()).append(progress.applyAsInt(waiting.get(i)));
        }
        state.append('/').append(waiting.size());
        if (!state.toString().equals(stripPainted)) {
            stripPainted = state.toString();
            int h = STRIP_TOP + Math.max(1, Math.min(VISIBLE, waiting.size())) * ROW + 26;
            strip.paint(STRIP_W, h, scale, g -> paintStrip(g, h, hover, current, progress));
        }
        strip.at(MARGIN * scale - (1 - shown) * 60 * scale, (height - strip.pixelHeight()) / 2f, 5);
        strip.setOpacity(shown);
    }

    private void paintStrip(Graphics2D g, int h, int hover, FindLog.Entry current, ToIntFunction<FindLog.Entry> progress) {
        Style.card(g, STRIP_W, h, 0.94f);
        Style.text(g, "Satchel", 30, 48, Style.font(Font.PLAIN, 27), Style.INK);
        Style.right(g, waiting.size() + " to clean", STRIP_W - 30, 47, Style.font(Font.ITALIC, 17), Style.FADED);
        Style.rule(g, 28, STRIP_W - 28, 60);
        if (waiting.isEmpty()) {
            Style.centred(g, "Empty, for now", STRIP_W / 2f, STRIP_TOP + 34, Style.font(Font.ITALIC, 19), Style.FADED);
            return;
        }
        for (int i = scroll; i < Math.min(waiting.size(), scroll + VISIBLE); i++) {
            FindLog.Entry e = waiting.get(i);
            float y = STRIP_TOP + (i - scroll) * ROW;
            if (e == current || i == hover) {
                g.setColor(new Color(185, 138, 60, e == current ? 74 : 36));
                g.fill(new RoundRectangle2D.Float(22, y + 2, STRIP_W - 44, ROW - 5, 13, 13));
            }
            g.setColor(new Color(e.definition().material().accent));
            g.fill(new Ellipse2D.Float(33, y + 19, 15, 15));
            g.setStroke(new BasicStroke(1.2f));
            g.setColor(new Color(60, 40, 20, 110));
            g.draw(new Ellipse2D.Float(33, y + 19, 15, 15));
            int percent = progress.applyAsInt(e);
            Font name = Style.font(Font.PLAIN, 19);
            Style.text(g, Style.fit(g, e.title(), name, percent > 0 ? 178 : 222), 60, y + 24, name, Style.INK);
            String below = e.definition().material().guess + "?, " + e.roughWeight();
            Style.text(g, below, 60, y + 43, Style.font(Font.ITALIC, 15), Style.FADED);
            if (percent > 0) {
                Style.right(g, percent + "%", STRIP_W - 34, y + 25, Style.font(Font.BOLD, 16), Style.RUST);
            }
        }
        if (waiting.size() > VISIBLE) {
            float track = VISIBLE * ROW - 8;
            float thumb = track * VISIBLE / waiting.size();
            float at = (track - thumb) * scroll / (waiting.size() - VISIBLE);
            g.setColor(new Color(120, 90, 50, 150));
            g.fill(new RoundRectangle2D.Float(STRIP_W - 21, STRIP_TOP + 2 + at, 4, thumb, 4, 4));
        }
    }

    // --- progress ----------------------------------------------------------------------

    private void updateBar(float tpf, FindLog.Entry current, float cleaned) {
        if (current != null) {
            int percent = (int) (cleaned * 100);
            String state = current.title() + percent;
            if (!state.equals(barPainted)) {
                barPainted = state;
                bar.paint(BAR_W, BAR_H, scale, g -> paintBar(g, current, percent));
                bar.at((width - bar.pixelWidth()) / 2f, MARGIN * scale, 5);
            }
        }
        fade(bar, current != null, tpf);
    }

    private static void paintBar(Graphics2D g, FindLog.Entry e, int percent) {
        Style.card(g, BAR_W, BAR_H, 0.92f);
        Font name = Style.font(Font.PLAIN, 21);
        Style.text(g, Style.fit(g, e.title(), name, 350), 32, 42, name, Style.INK);
        Style.right(g, percent >= 100 ? "Clean" : percent + "% clean", BAR_W - 32, 42, Style.font(Font.BOLD, 19), percent >= 100 ? Style.BRASS : Style.FADED);
        float w = BAR_W - 64;
        g.setColor(new Color(92, 60, 30, 60));
        g.fill(new RoundRectangle2D.Float(32, 53, w, 12, 12, 12));
        if (percent > 0) {
            g.setColor(Style.BRASS);
            g.fill(new RoundRectangle2D.Float(32, 53, Math.max(12, w * percent / 100f), 12, 12, 12));
        }
    }

    // --- reveal ------------------------------------------------------------------------

    private void updateCard(float tpf, FindLog.Entry current, FindLog finds) {
        if (revealed && cardPainted != current) {
            cardPainted = current;
            int done = finds.entries().size() - waiting.size();
            card.paint(CARD_W, CARD_H, scale, g -> paintCard(g, current, done, finds.total()));
        }
        fade(card, revealed, tpf);
        float slide = (1 - (shown > 0 ? card.getOpacity() / shown : 0)) * 46 * scale;
        card.at(width - (CARD_W + MARGIN) * scale + slide, (2 * BUTTON_H + 34 + MARGIN) * scale, 5);
    }

    private static void paintCard(Graphics2D g, FindLog.Entry e, int done, int total) {
        ArtefactDefinition d = e.definition();
        float mid = CARD_W / 2f;
        Style.card(g, CARD_W, CARD_H, 0.96f);
        Style.centred(g, "So that\u2019s what it is", mid, 50, Style.font(Font.ITALIC, 19), Style.FADED);
        Font title = Style.font(Font.BOLD, 28);
        Style.centred(g, Style.fit(g, d.name(), title, CARD_W - 50), mid, 88, title, Style.INK);
        String when = e.specimen().condition().label + "  \u00b7  " + d.era().label + ", " + d.era().span;
        Style.centred(g, when, mid, 118, Style.snug(g, when, Style.font(Font.ITALIC, 19), CARD_W - 56), Style.FADED);
        Style.stars(g, d.rarity(), mid - 82, 146, 17);
        Style.text(g, d.rarity().label, mid + 14, 152, Style.font(Font.PLAIN, 18), Style.FADED);
        Style.rule(g, 80, CARD_W - 80, 174);
        Style.paragraph(g, d.note(), 34, 206, CARD_W - 68, 27, Style.font(Font.PLAIN, 19), Style.INK);
        Font label = Style.font(Font.ITALIC, 16);
        Font value = Style.font(Font.PLAIN, 19);
        String[] labels = {"Material", "Weight", "Value"};
        String[] values = {d.material().label, d.grams() + " g", Style.pounds(e.specimen().value())};
        for (int i = 0; i < 3; i++) {
            Style.text(g, labels[i], 34 + i * 145, 366, label, Style.FADED);
            Style.text(g, values[i], 34 + i * 145, 390, value, Style.INK);
        }
        Style.centred(g, "Written up in your journal   \u00b7   " + done + " of " + total + " cleaned", mid, 421, label, Style.FADED);
    }

    private void updateButtons(float tpf, Vector2f cursor) {
        boolean more = !waiting.isEmpty();
        String nextState = "" + over(next, cursor);
        if (!nextState.equals(nextPainted)) {
            nextPainted = nextState;
            boolean hot = over(next, cursor);
            next.paint(BUTTON_W, BUTTON_H, scale, g -> paintButton(g, "Next Uncleaned", true, hot));
        }
        String leaveState = "" + over(leave, cursor);
        if (!leaveState.equals(leavePainted)) {
            leavePainted = leaveState;
            boolean hot = over(leave, cursor);
            leave.paint(BUTTON_W, BUTTON_H, scale, g -> paintButton(g, "Return to Field", false, hot));
        }
        float x = width - (BUTTON_W + MARGIN) * scale;
        leave.at(x, MARGIN * scale, 5);
        next.at(x, (MARGIN + BUTTON_H + 10) * scale, 5);
        fade(leave, true, tpf);
        fade(next, revealed && more, tpf);
    }

    private static void paintButton(Graphics2D g, String label, boolean primary, boolean hot) {
        RoundRectangle2D shape = new RoundRectangle2D.Float(6, 5, BUTTON_W - 12, BUTTON_H - 14, 22, 22);
        g.setColor(new Color(40, 24, 10, 60));
        g.fill(new RoundRectangle2D.Float(7, 9, BUTTON_W - 14, BUTTON_H - 14, 22, 22));
        Color base = primary ? Style.BRASS : Style.CREAM;
        g.setColor(hot ? base.brighter() : base);
        g.fill(shape);
        g.setStroke(new BasicStroke(hot ? 2.2f : 1.4f));
        g.setColor(primary ? new Color(0x7D5A20) : Style.BRASS);
        g.draw(shape);
        Style.centred(g, label, BUTTON_W / 2f, 37, Style.font(primary ? Font.BOLD : Font.PLAIN, 21), Style.INK);
    }

    private void updateHint(float tpf, String advice) {
        if (!advice.isEmpty() && !advice.equals(hintPainted)) {
            hintPainted = advice;
            hint.paint(HINT_W, HINT_H, scale, g -> Style.ribbon(g, advice, HINT_W));
            hint.at((width - hint.pixelWidth()) / 2f, height - hint.pixelHeight() - 18 * scale, 5);
        }
        fade(hint, !advice.isEmpty(), tpf);
    }

    public void dispose() {
        node.removeFromParent();
    }
}
