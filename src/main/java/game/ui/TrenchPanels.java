package game.ui;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.math.Vector2f;
import com.jme3.renderer.Camera;
import com.jme3.scene.Node;
import game.trench.Layer;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.geom.RoundRectangle2D;

/** Paper and ink around a trench: which layer this is, how much of it is gone, and the way out. */
public final class TrenchPanels {
    private static final int BAR_W = 520;
    private static final int BAR_H = 116;
    private static final int BUTTON_W = 270;
    private static final int BUTTON_H = 62;
    private static final int HINT_W = 980;
    private static final int HINT_H = 62;
    private static final int MARGIN = 20;

    private final Application app;
    private final Node node = new Node("Trench panels");
    private final PaintedPanel bar;
    private final PaintedPanel leave;
    private final PaintedPanel hint;
    private int width;
    private int height;
    private float scale;
    private String barPainted = "";
    private String leavePainted = "";
    private String hintPainted = "";

    public TrenchPanels(Application app) {
        this.app = app;
        bar = add("Trench progress");
        leave = add("Leave trench");
        hint = add("Trench hint");
        ((SimpleApplication) app).getGuiNode().attachChild(node);
    }

    private PaintedPanel add(String name) {
        PaintedPanel p = new PaintedPanel(name, app.getAssetManager());
        p.setOpacity(0);
        node.attachChild(p);
        return p;
    }

    /**
     * @param shown   0..1, how far the panels have faded in
     * @param layer   what is being dug, or null at the bottom
     * @param cleared share of that layer gone, 0..1
     */
    public void update(float tpf, float shown, Vector2f cursor, Layer layer, float cleared, String advice) {
        if (shown <= 0) {
            for (PaintedPanel p : new PaintedPanel[] {bar, leave, hint}) {
                if (p.getOpacity() > 0) {
                    p.setOpacity(0);
                }
            }
            return;
        }
        Camera cam = app.getCamera();
        if (cam.getWidth() != width || cam.getHeight() != height) {
            width = cam.getWidth();
            height = cam.getHeight();
            scale = Style.scale(cam);
            barPainted = leavePainted = hintPainted = "";
        }
        int percent = Math.round(cleared * 100);
        String state = layer + "/" + percent;
        if (!state.equals(barPainted)) {
            barPainted = state;
            bar.paint(BAR_W, BAR_H, scale, g -> paintBar(g, layer, percent));
            bar.at((width - bar.pixelWidth()) / 2f, MARGIN * scale, 5);
        }
        boolean hot = overLeave(cursor);
        if (!leavePainted.equals("" + hot)) {
            leavePainted = "" + hot;
            leave.paint(BUTTON_W, BUTTON_H, scale,
                    g -> Style.button(g, 6, 5, BUTTON_W - 12, BUTTON_H - 14, "Return to Field", layer == null, hot));
            leave.at(width - (BUTTON_W + MARGIN) * scale, MARGIN * scale, 5);
        }
        if (!advice.equals(hintPainted)) {
            hintPainted = advice;
            leavePainted = ""; // the way out turns brass once there is nothing left to dig
            hint.paint(HINT_W, HINT_H, scale, g -> Style.ribbon(g, advice, HINT_W));
            hint.at((width - hint.pixelWidth()) / 2f, height - hint.pixelHeight() - 18 * scale, 5);
        }
        bar.setOpacity(shown);
        leave.setOpacity(shown);
        hint.setOpacity(shown);
    }

    private static void paintBar(Graphics2D g, Layer layer, int percent) {
        Style.card(g, BAR_W, BAR_H, 0.92f);
        Style.text(g, layer == null ? "Natural clay" : layer.label, 32, 44, Style.font(Font.BOLD, 23), Style.INK);
        if (layer != null) {
            Style.right(g, percent + "% cleared", BAR_W - 32, 43, Style.font(Font.BOLD, 18), Style.FADED);
        }
        Style.text(g, layer == null ? "The bottom of the trench" : layer.look, 32, 69, Style.font(Font.ITALIC, 18), Style.FADED);
        float w = BAR_W - 64;
        g.setColor(new Color(92, 60, 30, 60));
        g.fill(new RoundRectangle2D.Float(32, 80, w, 11, 11, 11));
        g.setColor(Style.BRASS);
        if (layer == null || percent > 0) {
            g.fill(new RoundRectangle2D.Float(32, 80, layer == null ? w : Math.max(11, w * percent / 100f), 11, 11, 11));
        }
    }

    public boolean overLeave(Vector2f cursor) {
        float x = cursor.x - leave.getLocalTranslation().x;
        float y = cursor.y - leave.getLocalTranslation().y;
        return leave.getOpacity() > 0.3f && x >= 0 && y >= 0 && x < leave.pixelWidth() && y < leave.pixelHeight();
    }

    public void dispose() {
        node.removeFromParent();
    }
}
