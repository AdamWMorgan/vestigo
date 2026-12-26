package game.ui;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.math.Vector2f;
import com.jme3.renderer.Camera;
import com.jme3.scene.Node;
import game.GameSession;
import game.artefact.FindLog;
import game.world.WorldState;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;

/** Everything on screen while the year turns: the question at the gate, a page to look back on, and three pictures. */
public final class SeasonPanels {
    private static final int ASK_W = 720;
    private static final int ASK_H = 400;
    /** Apart from each other, so a double click never ends anything. */
    private static final Rectangle STAY = new Rectangle(ASK_W - 50 - 270, 318, 270, 48);
    private static final Rectangle END = new Rectangle(50, 318, 230, 48);
    private static final int PAGE_W = 610;
    private static final int PAGE_H = 800;
    private static final int PAGE_X = 50;
    private static final int GAP = 34;
    private static final int LINE_W = 900;
    private static final int LINE_H = 120;

    private final Application app;
    private final GameSession session;
    private final Node node = new Node("Seasons");
    private final PaintedPanel veil;
    private final PaintedPanel question;
    private final PaintedPanel page;
    private final PaintedPanel line;
    private final PaintedPanel[] pictures = new PaintedPanel[SeasonArt.values().length];
    private final ItemPreview portrait;
    private SeasonPage looking;
    private String asked = "";
    private long ending;
    private float scale;
    private int width;
    private int height;

    public SeasonPanels(Application app, GameSession session) {
        this.app = app;
        this.session = session;
        veil = add("Season veil");
        question = add("Season question");
        page = add("Season page");
        line = add("Season line");
        for (int i = 0; i < pictures.length; i++) {
            pictures[i] = add("Season picture");
        }
        portrait = new ItemPreview("Season portrait", app, app.getStateManager().getState(WorldState.class).skyProbe());
        node.attachChild(portrait.picture());
        veil.paint(8, 8, 1, g -> {
            g.setColor(new Color(0x1C130B));
            g.fillRect(0, 0, 8, 8);
        });
    }

    private PaintedPanel add(String name) {
        PaintedPanel p = new PaintedPanel(name, app.getAssetManager());
        p.setOpacity(0);
        node.attachChild(p);
        return p;
    }

    /** True if everything needs painting again because the window has changed. */
    private boolean measure() {
        Camera cam = app.getCamera();
        if (cam.getWidth() == width && cam.getHeight() == height) {
            return false;
        }
        width = cam.getWidth();
        height = cam.getHeight();
        scale = Math.min(Style.scale(cam), Math.min(width / (3f * SeasonArt.W + 2 * GAP + 60), height / (PAGE_H + 40f)));
        veil.setLocalScale(width / 8f + 1, height / 8f + 1, 1);
        veil.at(0, 0, 30);
        return true;
    }

    private void centre(PaintedPanel p, float up, float z) {
        p.at((width - p.pixelWidth()) / 2f, (height - p.pixelHeight()) / 2f + up * scale, z);
    }

    // --- the question ------------------------------------------------------------------

    public void ask(long season) {
        ending = season;
        asked = "";
        width = 0; // measured and painted on the next update
        ((SimpleApplication) app).getGuiNode().attachChild(node);
    }

    public void updateAsking(float tpf, Vector2f cursor) {
        if (measure()) {
            asked = "";
        }
        boolean stay = overStay(cursor);
        boolean end = overEnd(cursor);
        String state = stay + "/" + end;
        if (!state.equals(asked)) {
            asked = state;
            question.paint(ASK_W, ASK_H, scale, g -> paintQuestion(g, stay, end));
            centre(question, 0, 31);
        }
        ease(question, 1, tpf);
        ease(veil, 0.35f, tpf);
    }

    private void paintQuestion(Graphics2D g, boolean stay, boolean end) {
        Style.card(g, ASK_W, ASK_H, 0.98f);
        float mid = ASK_W / 2f;
        Style.centred(g, "Shut the gate on season " + ending + "?", mid, 74, Style.font(Font.PLAIN, 36), Style.INK);
        Style.rule(g, 180, ASK_W - 180, 96);
        Font f = Style.font(Font.PLAIN, 21);
        float y = Style.paragraph(g, "The plough will go over and the turf will close. Come spring the meadow has something new to say.",
                50, 134, ASK_W - 100, 29, f, Style.INK);
        y = Style.paragraph(g, "Your journal, satchel, purse and map stay as they are. Finished trenches are filled in. "
                + "One you are still digging waits for you.", 50, y + 8, ASK_W - 100, 29, f, Style.INK);
        Style.paragraph(g, "There is no hurry, and no way back to this season afterwards.", 50, y + 8, ASK_W - 100, 29,
                Style.font(Font.ITALIC, 20), Style.FADED);
        Style.button(g, END.x, END.y, END.width, END.height, "End the season", false, end);
        Style.button(g, STAY.x, STAY.y, STAY.width, STAY.height, "Stay a while longer", true, stay);
    }

    public boolean overStay(Vector2f cursor) {
        return over(STAY, cursor);
    }

    public boolean overEnd(Vector2f cursor) {
        return over(END, cursor);
    }

    private boolean over(Rectangle button, Vector2f cursor) {
        return width > 0 && button.contains((cursor.x - question.getLocalTranslation().x) / scale,
                ASK_H - (cursor.y - question.getLocalTranslation().y) / scale);
    }

    // --- looking back ------------------------------------------------------------------

    public void darken(float progress) {
        float shown = Math.min(1, progress);
        measure();
        question.setOpacity(Math.min(question.getOpacity(), 1 - shown * 2));
        veil.setOpacity(Math.max(veil.getOpacity(), shown * shown * (3 - 2 * shown)));
    }

    /** Writes the closing page. Call before the season turns. */
    public void close(long season) {
        looking = SeasonPage.of(session, app.getStateManager().getState(WorldState.class).valley().zones(), season);
        layOut();
        FindLog.Entry best = looking.best();
        if (best != null) {
            portrait.show(best.isCleaned() ? session.registry().model(best.specimen(), 1) : session.registry().encrusted(best.specimen(), 1));
            portrait.setOpacity(0);
        }
    }

    /** All of it at once, behind the veil, so nothing stutters later. */
    private void layOut() {
        page.paint(PAGE_W, PAGE_H, scale, g -> {
            Style.card(g, PAGE_W, PAGE_H, 1);
            looking.paint(g, PAGE_X, PAGE_W - 2 * PAGE_X);
            Style.centred(g, "Click to carry on", PAGE_W / 2f, 756, Style.font(Font.ITALIC, 18), Style.FADED);
        });
        centre(page, 0, 31);
        float size = 300 * scale;
        portrait.place(page.getLocalTranslation().x + (page.pixelWidth() - size) / 2, page.getLocalTranslation().y + (PAGE_H - 392) * scale, 32, size);
        float across = SeasonArt.W + GAP;
        for (int i = 0; i < pictures.length; i++) {
            SeasonArt art = SeasonArt.values()[i];
            pictures[i].paint(SeasonArt.W, SeasonArt.H, scale, art::paint);
            pictures[i].at(width / 2f + ((i - 1) * across - SeasonArt.W / 2f) * scale, height / 2f + (70 - SeasonArt.H / 2f) * scale, 31);
        }
        long next = looking.season() + 1;
        line.paint(LINE_W, LINE_H, scale, g -> Style.centred(g, "Season " + next, LINE_W / 2f, 70, Style.font(Font.PLAIN, 54), Style.CREAM));
        line.at((width - line.pixelWidth()) / 2f, height / 2f + (70 - SeasonArt.H / 2f - LINE_H - 16) * scale, 31);
    }

    public void updateReading(float tpf, float clock) {
        if (measure()) {
            layOut();
        }
        ease(page, 1, tpf);
        portrait.setOpacity(page.getOpacity());
        portrait.update(tpf);
    }

    // --- the year ----------------------------------------------------------------------

    /** @param season how many pictures' worth of time has gone by */
    public void updateTurning(float tpf, float season) {
        if (measure()) {
            layOut();
        }
        ease(page, 0, tpf * 1.6f);
        portrait.setOpacity(page.getOpacity());
        portrait.update(tpf);
        for (int i = 0; i < pictures.length; i++) {
            pictures[i].setOpacity(soft(season * 1.4f - 0.5f - i * 1.4f));
        }
        line.setOpacity(soft(season * 1.4f - 4.4f));
    }

    /** Only the dark is left, for whoever is about to walk out of it. */
    public void updateMeeting(float tpf) {
        measure();
        ease(page, 0, tpf * 2);
        portrait.setOpacity(page.getOpacity());
        for (PaintedPanel p : pictures) {
            ease(p, 0, tpf);
        }
        ease(line, 0, tpf);
    }

    public void lighten(float tpf, float progress) {
        float left = 1 - soft(progress);
        ease(page, 0, tpf * 2);
        portrait.setOpacity(page.getOpacity());
        for (PaintedPanel p : pictures) {
            p.setOpacity(Math.min(p.getOpacity(), 1 - soft(progress * 1.8f)));
        }
        line.setOpacity(Math.min(line.getOpacity(), 1 - soft(progress * 1.8f)));
        veil.setOpacity(left);
    }

    private static float soft(float t) {
        float c = Math.max(0, Math.min(1, t));
        return c * c * (3 - 2 * c);
    }

    private static void ease(PaintedPanel p, float to, float tpf) {
        float next = p.getOpacity() + (to - p.getOpacity()) * Math.min(1, tpf * 7);
        p.setOpacity(Math.abs(to - next) < 0.01f ? to : next);
    }

    /** Nothing of this is on screen, or in the scene, between one season's end and the next. */
    public void hide() {
        node.removeFromParent();
        portrait.setVisible(false);
        for (PaintedPanel p : new PaintedPanel[] {veil, question, page, line, pictures[0], pictures[1], pictures[2]}) {
            p.setOpacity(0);
        }
    }

    public void dispose() {
        portrait.dispose();
        node.removeFromParent();
    }
}
