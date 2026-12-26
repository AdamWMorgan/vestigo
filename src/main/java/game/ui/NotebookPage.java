package game.ui;

import game.notebook.Notebook;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RadialGradientPaint;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** Draws one leaf of the old notebook: cheap ruled paper that has been rained on, in somebody else's hand. */
final class NotebookPage {
    static final int W = 468;
    static final int H = 588;
    private static final int MARGIN = 58;
    private static final int LINE = 40;
    private static final int FIRST = 104;
    private static final Color BIRO = new Color(0x2B3550);
    private static final String HAND = pickHand();

    private NotebookPage() {
    }

    private static String pickHand() {
        Set<String> installed = new HashSet<>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        return List.of("Segoe Print", "Ink Free", "Bradley Hand ITC", "Bradley Hand", "Noteworthy", "Chalkboard", "Comic Neue", "Purisa")
                .stream().filter(installed::contains).findFirst().orElse(null);
    }

    private static Font hand(float size) {
        return HAND == null ? Style.font(Font.ITALIC, size) : new Font(HAND, Font.PLAIN, 1).deriveFont(size);
    }

    /** @param leaf 0 for the inside of the cover */
    static void paint(Graphics2D g, Notebook notebook, int leaf, float x, float y) {
        Random rnd = new Random(leaf * 7919L + 5);
        AffineTransform flat = g.getTransform();
        g.translate(x + W / 2f, y + H / 2f);
        g.rotate((rnd.nextFloat() - 0.5f) * 0.030f);
        g.translate(-W / 2f, -H / 2f);
        for (int i = 0; i < 7; i++) {
            g.setColor(new Color(40, 24, 10, 12));
            g.fill(new Rectangle2D.Float(i - 2, i + 1, W + 6 - 2 * i, H + 6 - 2 * i));
        }
        Shape paper = edge(rnd);
        g.setPaint(leaf == 0 ? new GradientPaint(0, 0, new Color(0xCDB58A), W, H, new Color(0xBFA377))
                : new GradientPaint(0, 0, new Color(0xF3ECD9), W, H, new Color(0xE6DABD)));
        g.fill(paper);
        Shape clip = g.getClip();
        g.clip(paper);
        stains(g, rnd);
        if (leaf == 0) {
            cover(g, rnd);
        } else {
            g.setStroke(new BasicStroke(1));
            g.setColor(new Color(90, 120, 150, 70));
            for (float line = FIRST + 9; line < H - 16; line += LINE) {
                g.draw(new Line2D.Float(0, line, W, line));
            }
            g.setColor(new Color(176, 84, 74, 80));
            g.draw(new Line2D.Float(MARGIN - 14, 0, MARGIN - 14, H));
            Style.paragraph(g, notebook.page(leaf), MARGIN, FIRST, W - MARGIN - 22, LINE, hand(23.5f), BIRO);
        }
        g.setClip(clip);
        g.setStroke(new BasicStroke(1));
        g.setColor(new Color(90, 62, 30, 90));
        g.draw(paper);
        g.setTransform(flat);
    }

    /** Never quite straight, after the wet. */
    private static Shape edge(Random rnd) {
        Path2D p = new Path2D.Float();
        float[][] corners = {{0, 0}, {W, 0}, {W, H}, {0, H}, {0, 0}};
        p.moveTo(0, 0);
        for (int side = 0; side < 4; side++) {
            for (int i = 1; i <= 14; i++) {
                float t = i / 14f;
                float wobble = i == 14 ? 0 : (rnd.nextFloat() - 0.5f) * 2.6f;
                float px = corners[side][0] + (corners[side + 1][0] - corners[side][0]) * t;
                float py = corners[side][1] + (corners[side + 1][1] - corners[side][1]) * t;
                p.lineTo(px + (side % 2 == 1 ? wobble : 0), py + (side % 2 == 0 ? wobble : 0));
            }
        }
        p.closePath();
        return p;
    }

    /** Tide marks, darkest where the water stopped. */
    private static void stains(Graphics2D g, Random rnd) {
        for (int i = 0; i < 3; i++) {
            float r = 90 + 130 * rnd.nextFloat();
            float cx = rnd.nextBoolean() ? W * rnd.nextFloat() * 0.25f : W * (0.8f + 0.25f * rnd.nextFloat());
            float cy = H * rnd.nextFloat();
            g.setPaint(new RadialGradientPaint(cx, cy, r, new float[] {0, 0.86f, 0.96f, 1}, new Color[] {
                    new Color(150, 110, 60, 14), new Color(150, 110, 60, 26), new Color(130, 90, 45, 62), new Color(130, 90, 45, 0)}));
            g.fill(new Ellipse2D.Float(cx - r, cy - r, 2 * r, 2 * r));
        }
    }

    /** A name and an address went here once. */
    private static void cover(Graphics2D g, Random rnd) {
        Style.text(g, Notebook.COVER, 46, 176, hand(27), BIRO);
        for (int row = 0; row < 3; row++) { // still handwriting, if you squint
            Path2D line = new Path2D.Float();
            float y = 232 + row * 46;
            float end = 350 - row * 62;
            line.moveTo(50, y);
            for (float x = 50; x < end; x += 9) {
                float up = (rnd.nextFloat() < 0.25f ? 24 : 11) * (0.7f + 0.5f * rnd.nextFloat());
                line.curveTo(x + 2, y - up, x + 8, y - up, x + 5, y);
                line.curveTo(x + 4, y + 5, x + 8, y + 3, x + 9, y);
                if (rnd.nextFloat() < 0.16f) { // between words
                    x += 11;
                    line.moveTo(x + 9, y);
                }
            }
            g.setColor(Style.alpha(BIRO, 0.035f));
            for (int run = 0; run < 46; run++) {
                float far = run / 46f;
                g.setStroke(new BasicStroke(2 + 7 * far, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(AffineTransform.getTranslateInstance(rnd.nextGaussian() * 4 * far, rnd.nextGaussian() * 3 * far + 13 * far * far).createTransformedShape(line));
            }
        }
    }
}
