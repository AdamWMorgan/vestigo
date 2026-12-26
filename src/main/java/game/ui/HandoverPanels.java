package game.ui;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.math.Vector2f;
import com.jme3.renderer.Camera;
import com.jme3.scene.Node;
import game.GameSession;
import game.artefact.FindLog;
import game.artefact.Specimen;
import game.people.Voice;
import game.world.WorldState;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;
import java.util.function.Consumer;

/** Everything asked on the last evening: whether to leave something, what, where, one last line, and who comes next. */
public final class HandoverPanels {
    /** Something that could be left. @param find the find it is, or null for something of the player's own */
    public record Choice(Specimen specimen, FindLog.Entry find) {
    }

    private enum Card {
        NONE, GATE, CHOICES, SPOT, LINE, WHO
    }

    private static final int ASK_W = 720;
    private static final int ASK_H = 300;
    private static final int CHOICE_W = 980;
    private static final int CHOICE_H = 740;
    private static final int SPOT_W = 460;
    private static final int SPOT_H = 190;
    private static final int LINE_W = 760;
    private static final int LINE_H = 380;
    private static final int WHO_W = 760;
    private static final int WHO_H = 470;

    public static final Rectangle CHOOSE = new Rectangle(50, 216, 250, 48);
    public static final Rectangle NOT_YET = new Rectangle(ASK_W - 50 - 210, 216, 210, 48);
    public static final Rectangle PUT_BACK = new Rectangle(CHOICE_W - 50 - 180, CHOICE_H - 78, 180, 46);
    public static final Rectangle HERE = new Rectangle(40, 112, 150, 46);
    public static final Rectangle FURTHER = new Rectangle(SPOT_W - 40 - 190, 112, 190, 46);
    public static final Rectangle WRITE = new Rectangle(50, 296, 220, 48);
    public static final Rectangle BLANK = new Rectangle(LINE_W - 50 - 220, 296, 220, 48);

    /** Who might come through the gate, in the order they are listed. */
    public static final List<Voice> NEXT = List.of(Voice.FAMILY, Voice.CHILD, Voice.STRANGER);
    private static final String[][] PEOPLE = {
        {"Family", "They already know where the flask is kept."},
        {"The neighbour's child", "Old enough now, just about."},
        {"A stranger", "There was a card in the shop window."}};
    private static final int WHO_TOP = 116;
    private static final int WHO_ROW = 104;

    private static final String[][] MINE = {
        {"Your ring", "It hasn't been off in years. It takes some persuading."},
        {"Your pocket knife", "One good blade, and one you never found a use for."},
        {"Your tobacco tin", "No tobacco in it for years. Only the things that end up in tins."},
        {"The cup off your flask", "The flask will leak without it. It always leaked with it."}};
    private static final int ROW_X = 40;
    private static final int ROW_W = 560;
    private static final int MINE_TOP = 112;
    private static final int MINE_ROW = 66;
    private static final int LENT_TOP = 436;
    private static final int LENT_ROW = 36;
    private static final int LENT_SHOWN = 6;

    private final Application app;
    private final GameSession session;
    private final Node node = new Node("Handover");
    private final PaintedPanel panel;
    private final ItemPreview portrait;
    private Card card = Card.NONE;
    private boolean closing;
    private List<Choice> choices = List.of();
    private int scroll;
    private int shown = -1;
    private String painted = "";
    private Hand hand;
    private int width;
    private int height;
    private int panelH;
    private float scale;
    private float blink;

    public HandoverPanels(Application app, GameSession session) {
        this.app = app;
        this.session = session;
        panel = new PaintedPanel("Handover card", app.getAssetManager());
        panel.setOpacity(0);
        node.attachChild(panel);
        portrait = new ItemPreview("Handover portrait", app, app.getStateManager().getState(WorldState.class).skyProbe());
        node.attachChild(portrait.picture());
        portrait.setVisible(false);
    }

    private void show(Card next) {
        card = next;
        closing = false;
        painted = "";
        panel.setOpacity(0);
        portrait.setVisible(false);
        if (node.getParent() == null) {
            ((SimpleApplication) app).getGuiNode().attachChild(node);
        }
    }

    public void open() {
        show(Card.GATE);
    }

    public void offer(List<Choice> choices) {
        this.choices = choices;
        scroll = 0;
        shown = -1;
        show(Card.CHOICES);
    }

    public void askHere() {
        show(Card.SPOT);
    }

    public void askForLine() {
        hand = Hand.of(session.people().all(), session.people().all().size() - 1);
        blink = 0;
        show(Card.LINE);
    }

    public void askWho() {
        show(Card.WHO);
    }

    public void finishLine() {
        closing = true;
    }

    public void finishWho() {
        closing = true;
    }

    public void hide() {
        card = Card.NONE;
        portrait.setVisible(false);
        node.removeFromParent();
    }

    public boolean canWrite(char c) {
        return hand.canWrite(c);
    }

    // --- what is under the mouse ------------------------------------------------------------------

    private Vector2f onPanel(Vector2f cursor) {
        return new Vector2f((cursor.x - panel.getLocalTranslation().x) / scale, panelH - (cursor.y - panel.getLocalTranslation().y) / scale);
    }

    public boolean over(Rectangle button, Vector2f cursor) {
        Vector2f p = onPanel(cursor);
        return !painted.isEmpty() && button.contains(p.x, p.y);
    }

    /** Which of the choices, or -1. */
    public int row(Vector2f cursor) {
        Vector2f p = onPanel(cursor);
        if (painted.isEmpty() || p.x < ROW_X || p.x > ROW_X + ROW_W) {
            return -1;
        }
        int mine = (int) Math.floor((p.y - MINE_TOP) / MINE_ROW);
        if (mine >= 0 && mine < MINE.length) {
            return mine;
        }
        int lent = (int) Math.floor((p.y - LENT_TOP) / LENT_ROW);
        int row = MINE.length + scroll + lent;
        return lent >= 0 && lent < LENT_SHOWN && row < choices.size() ? row : -1;
    }

    public Choice choice(int row) {
        return choices.get(row);
    }

    /** Which of the people, or -1. */
    public int who(Vector2f cursor) {
        Vector2f p = onPanel(cursor);
        int row = (int) Math.floor((p.y - WHO_TOP) / WHO_ROW);
        return !painted.isEmpty() && p.x > 60 && p.x < WHO_W - 60 && row >= 0 && row < PEOPLE.length && p.y - WHO_TOP - row * WHO_ROW < WHO_ROW - 12 ? row : -1;
    }

    public void scroll(int by) {
        scroll = Math.max(0, Math.min(scroll + by, choices.size() - MINE.length - LENT_SHOWN));
    }

    // --- painting --------------------------------------------------------------------------------

    /** @param line what has been written so far */
    public void update(float tpf, Vector2f cursor, String line) {
        if (card == Card.NONE) {
            return;
        }
        float goal = closing ? 0 : 1;
        float next = panel.getOpacity() + (goal - panel.getOpacity()) * Math.min(1, tpf * 7);
        panel.setOpacity(Math.abs(goal - next) < 0.01f ? goal : next);
        if (closing && panel.getOpacity() == 0) {
            hide();
            return;
        }
        Camera cam = app.getCamera();
        if (cam.getWidth() != width || cam.getHeight() != height) {
            width = cam.getWidth();
            height = cam.getHeight();
            painted = "";
        }
        blink += tpf;
        switch (card) {
            case GATE -> paint(ASK_W, ASK_H, 0, over(CHOOSE, cursor) + "/" + over(NOT_YET, cursor),
                    g -> paintGate(g, over(CHOOSE, cursor), over(NOT_YET, cursor)));
            case CHOICES -> {
                int row = row(cursor);
                if (row >= 0 && row != shown) {
                    shown = row;
                    portrait.show(session.registry().model(choices.get(row).specimen(), 1));
                }
                paint(CHOICE_W, CHOICE_H, 0, row + "/" + scroll + "/" + shown + over(PUT_BACK, cursor), g -> paintChoices(g, row, over(PUT_BACK, cursor)));
                float size = 280 * scale;
                portrait.place(panel.getLocalTranslation().x + 652 * scale, panel.getLocalTranslation().y + (CHOICE_H - 430) * scale, 42, size);
                portrait.setOpacity(shown < 0 ? 0 : panel.getOpacity());
                portrait.update(tpf);
            }
            case SPOT -> paint(SPOT_W, SPOT_H, -190, over(HERE, cursor) + "/" + over(FURTHER, cursor),
                    g -> paintSpot(g, over(HERE, cursor), over(FURTHER, cursor)));
            case LINE -> {
                boolean caret = !closing && blink % 1.1f < 0.6f;
                paint(LINE_W, LINE_H, 0, line + "/" + caret + over(WRITE, cursor) + over(BLANK, cursor),
                        g -> paintLine(g, line, caret, over(WRITE, cursor), over(BLANK, cursor)));
            }
            default -> {
                int who = who(cursor);
                paint(WHO_W, WHO_H, 0, "who" + who, g -> paintWho(g, who));
            }
        }
    }

    private void paint(int w, int h, float up, String state, Consumer<Graphics2D> art) {
        if (state.equals(painted)) {
            return;
        }
        panelH = h;
        scale = Math.min(Style.scale(app.getCamera()), Math.min(width / (w + 40f), height / (h + 40f)));
        panel.paint(w, h, scale, art);
        panel.at((width - panel.pixelWidth()) / 2f, (height - panel.pixelHeight()) / 2f + up * scale, 41);
        painted = state;
    }

    private static void button(Graphics2D g, Rectangle at, String label, boolean primary, boolean hot) {
        Style.button(g, at.x, at.y, at.width, at.height, label, primary, hot);
    }

    private static void paintGate(Graphics2D g, boolean choose, boolean notYet) {
        Style.card(g, ASK_W, ASK_H, 0.98f);
        Style.paragraph(g, "You stand here longer than you meant to. It's been a good meadow. It might be nice to leave something in it.",
                56, 84, ASK_W - 112, 38, Style.font(Font.PLAIN, 27), Style.INK);
        button(g, CHOOSE, "Choose something", false, choose);
        button(g, NOT_YET, "Not yet", true, notYet);
    }

    private void paintChoices(Graphics2D g, int over, boolean back) {
        Style.card(g, CHOICE_W, CHOICE_H, 0.98f);
        Style.text(g, "What will you leave?", ROW_X + 10, 74, Style.font(Font.PLAIN, 36), Style.INK);
        Style.rule(g, ROW_X, ROW_X + ROW_W, 94);
        for (int i = 0; i < MINE.length; i++) {
            float y = MINE_TOP + i * MINE_ROW;
            lit(g, y, MINE_ROW - 4, over == i);
            Style.text(g, MINE[i][0], ROW_X + 14, y + 27, Style.font(Font.BOLD, 22), Style.INK);
            Font f = Style.snug(g, MINE[i][1], Style.font(Font.ITALIC, 18), ROW_W - 28);
            Style.text(g, MINE[i][1], ROW_X + 14, y + 50, f, Style.FADED);
        }
        int lent = choices.size() - MINE.length;
        if (lent > 0) {
            Style.text(g, "Or something the meadow lent you.", ROW_X + 14, LENT_TOP - 20, Style.font(Font.ITALIC, 21), Style.RUST);
            for (int i = 0; i < LENT_SHOWN && scroll + i < lent; i++) {
                FindLog.Entry e = choices.get(MINE.length + scroll + i).find();
                float y = LENT_TOP + i * LENT_ROW;
                lit(g, y, LENT_ROW - 3, over == MINE.length + scroll + i);
                g.setColor(new Color(e.definition().material().accent));
                g.fill(new Ellipse2D.Float(ROW_X + 14, y + 9, 14, 14));
                Font name = Style.font(Font.PLAIN, 20);
                Style.text(g, Style.fit(g, e.title(), name, 320), ROW_X + 40, y + 23, name, Style.INK);
                Style.right(g, e.specimen().condition().label, ROW_X + ROW_W - 14, y + 23, Style.font(Font.ITALIC, 17), Style.FADED);
            }
            if (lent > LENT_SHOWN) {
                float track = LENT_SHOWN * LENT_ROW - 6;
                float thumb = Math.max(18, track * LENT_SHOWN / lent);
                g.setColor(new Color(120, 90, 50, 40));
                g.fill(new RoundRectangle2D.Float(ROW_X + ROW_W + 8, LENT_TOP, 6, track, 6, 6));
                g.setColor(new Color(120, 90, 50, 150));
                g.fill(new RoundRectangle2D.Float(ROW_X + ROW_W + 8, LENT_TOP + (track - thumb) * scroll / (lent - LENT_SHOWN), 6, thumb, 6, 6));
            }
        }
        g.setColor(new Color(110, 78, 40, 30));
        g.fill(new Ellipse2D.Float(660, 158, 264, 264));
        button(g, PUT_BACK, "Not yet", true, back);
    }

    private static void lit(Graphics2D g, float y, float h, boolean over) {
        if (over) {
            g.setColor(new Color(185, 138, 60, 62));
            g.fill(new RoundRectangle2D.Float(ROW_X, y, ROW_W, h, 14, 14));
        }
    }

    private static void paintSpot(Graphics2D g, boolean here, boolean further) {
        Style.card(g, SPOT_W, SPOT_H, 0.98f);
        Style.centred(g, "Here?", SPOT_W / 2f, 74, Style.font(Font.PLAIN, 36), Style.INK);
        button(g, HERE, "Here", false, here);
        button(g, FURTHER, "A little further", true, further);
    }

    private void paintLine(Graphics2D g, String line, boolean caret, boolean write, boolean blank) {
        Style.card(g, LINE_W, LINE_H, 0.98f);
        Style.centred(g, "One last line for the notebook, if you'd like.", LINE_W / 2f, 70, Style.font(Font.PLAIN, 29), Style.INK);
        g.setColor(new Color(0xF3ECD9));
        g.fill(new RoundRectangle2D.Float(50, 100, LINE_W - 100, 168, 6, 6));
        g.setStroke(new BasicStroke(1));
        g.setColor(new Color(90, 120, 150, 70));
        for (float y = 154; y < 260; y += 42) {
            g.draw(new Line2D.Float(50, y, LINE_W - 50, y));
        }
        g.setColor(new Color(90, 62, 30, 90));
        g.draw(new RoundRectangle2D.Float(50, 100, LINE_W - 100, 168, 6, 6));
        Font f = hand.font(27);
        float room = LINE_W - 148;
        while (f.getSize2D() > 18 && Style.wrap(g, line, f, room).size() > 3) {
            f = f.deriveFont(f.getSize2D() - 1);
        }
        Style.paragraph(g, line, 74, 146, room, 42, f, hand.ink());
        if (caret) {
            List<String> rows = Style.wrap(g, line, f, room);
            String end = rows.get(rows.size() - 1);
            float x = 77 + Style.width(g, end, f) + (line.endsWith(" ") && !end.endsWith(" ") ? 8 : 0);
            float y = 146 + 42 * (rows.size() - 1);
            g.setColor(hand.ink());
            g.setStroke(new BasicStroke(1.6f));
            g.draw(new Line2D.Float(x, y - 22, x, y + 5));
        }
        button(g, WRITE, "Write it down", !line.isBlank(), write && !line.isBlank());
        button(g, BLANK, "Leave it blank", line.isBlank(), blank);
    }

    private static void paintWho(Graphics2D g, int over) {
        Style.card(g, WHO_W, WHO_H, 0.98f);
        Style.centred(g, "Somebody new comes through the gate.", WHO_W / 2f, 72, Style.font(Font.PLAIN, 32), Style.INK);
        for (int i = 0; i < PEOPLE.length; i++) {
            float y = WHO_TOP + i * WHO_ROW;
            RoundRectangle2D row = new RoundRectangle2D.Float(60, y, WHO_W - 120, WHO_ROW - 12, 18, 18);
            g.setColor(over == i ? new Color(185, 138, 60, 80) : new Color(185, 138, 60, 26));
            g.fill(row);
            g.setStroke(new BasicStroke(over == i ? 2 : 1.2f));
            g.setColor(Style.BRASS);
            g.draw(row);
            Style.text(g, PEOPLE[i][0], 90, y + 39, Style.font(Font.BOLD, 25), Style.INK);
            Style.text(g, PEOPLE[i][1], 90, y + 69, Style.font(Font.ITALIC, 21), Style.FADED);
        }
    }

    public void dispose() {
        portrait.dispose();
        node.removeFromParent();
    }
}
