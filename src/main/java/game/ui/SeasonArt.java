package game.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.Shape;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.Random;

import static game.world.Noise.fbm;

/** Three small paintings of the meadow with nobody in it: the plough, the snow, and the grass coming back. */
enum SeasonArt {
    PLOUGH("The plough goes over") {
        @Override
        void scene(Graphics2D g, Random rnd) {
            sky(g, 0xD98F4E, 0xF5D9A0);
            glow(g, 300, 150, 0xFFF0C0);
            hills(g, 196, 26, 0x9A7F6A, 0.9f);
            hills(g, 226, 18, 0x7D6240, 1.7f);
            ground(g, 250, 0x8A5A34, 0x3E2716);
            for (int i = -15; i <= 15; i++) { // furrows running up to one point on the skyline
                Path2D furrow = new Path2D.Float();
                furrow.moveTo(196 + i * 5, 250);
                furrow.lineTo(196 + i * 46, H);
                furrow.lineTo(196 + i * 46 + 21, H);
                furrow.lineTo(196 + i * 5 + 2, 250);
                g.setColor(new Color(i % 2 == 0 ? 0x5A3A20 : 0x4B2F1A));
                g.fill(furrow);
                g.setStroke(new BasicStroke(1.6f));
                g.setColor(new Color(214, 150, 92, 90)); // low sun along each ridge
                g.draw(new Line2D.Float(196 + i * 5 + 2, 250, 196 + i * 46 + 21, H));
            }
            tractor(g, 196, 292);
            g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(0xFBF2DC));
            for (int i = 0; i < 9; i++) { // gulls after the worms
                float x = 70 + 250 * rnd.nextFloat();
                float y = 175 + 120 * rnd.nextFloat();
                float s = 6 + 6 * rnd.nextFloat();
                Path2D gull = new Path2D.Float();
                gull.moveTo(x - s, y - s * 0.35f);
                gull.quadTo(x - s * 0.4f, y - s * 0.7f, x, y);
                gull.quadTo(x + s * 0.4f, y - s * 0.7f, x + s, y - s * 0.35f);
                g.draw(gull);
            }
        }
    },
    WINTER("Winter settles in") {
        @Override
        void scene(Graphics2D g, Random rnd) {
            sky(g, 0x8C9DB4, 0xE9DCCB);
            glow(g, 110, 190, 0xFFF1DA);
            hills(g, 200, 26, 0xB7C2CF, 0.9f);
            hills(g, 232, 18, 0xCED6DC, 1.7f);
            ground(g, 262, 0xF2F1EC, 0xB9C6D6);
            Path2D bank = new Path2D.Float(); // the old earthwork under the snow
            bank.moveTo(0, 300);
            bank.curveTo(90, 262, 170, 262, 232, 290);
            bank.curveTo(300, 316, 350, 300, W, 296);
            bank.lineTo(W, 330);
            bank.curveTo(300, 336, 140, 318, 0, 334);
            bank.closePath();
            g.setColor(new Color(126, 146, 176, 70));
            g.fill(bank);
            tree(g, 292, 372, 118, -Math.PI / 2, 11, new Random(5), new Color(0x4A3B33));
            for (int post = 0; post < 5; post++) {
                float x = 26 + post * 52;
                float y = 432 - post * 5;
                g.setColor(new Color(0x5A4636));
                g.fill(new Rectangle2D.Float(x, y - 58, 9, 66));
                g.setColor(Color.WHITE);
                g.fill(new Ellipse2D.Float(x - 3, y - 64, 15, 9));
                if (post < 4) {
                    for (int rail = 0; rail < 2; rail++) {
                        g.setStroke(new BasicStroke(5));
                        g.setColor(new Color(0x6B5442));
                        g.draw(new Line2D.Float(x + 8, y - 42 + rail * 22, x + 53, y - 47 + rail * 22));
                        g.setStroke(new BasicStroke(2.6f));
                        g.setColor(new Color(0xF7F6F1));
                        g.draw(new Line2D.Float(x + 8, y - 45 + rail * 22, x + 53, y - 50 + rail * 22));
                    }
                }
            }
            robin(g, 134, 358);
            for (int i = 0; i < 190; i++) {
                float s = 1.4f + 3.6f * rnd.nextFloat() * rnd.nextFloat();
                g.setColor(new Color(255, 255, 255, 120 + rnd.nextInt(120)));
                g.fill(new Ellipse2D.Float(rnd.nextFloat() * W, rnd.nextFloat() * H, s, s));
            }
        }
    },
    SPRING("The grass comes back") {
        @Override
        void scene(Graphics2D g, Random rnd) {
            sky(g, 0x7FB2CF, 0xF6EBC6);
            glow(g, 250, 120, 0xFFFBE2);
            for (int i = 0; i < 16; i++) {
                float x = 40 + 130 * rnd.nextFloat();
                float s = 26 + 34 * rnd.nextFloat();
                g.setColor(new Color(255, 250, 236, 90));
                g.fill(new Ellipse2D.Float(x, 116 + 26 * rnd.nextFloat(), s * 1.5f, s * 0.7f));
            }
            hills(g, 206, 26, 0x8FAE86, 0.9f);
            hills(g, 236, 18, 0x76A05A, 1.7f);
            ground(g, 262, 0x9CBC55, 0x4C7A2E);
            Path2D stream = new Path2D.Float();
            stream.moveTo(226, 268);
            stream.curveTo(180, 320, 330, 350, 250, H);
            stream.lineTo(348, H);
            stream.curveTo(390, 350, 212, 316, 233, 268);
            stream.closePath();
            g.setPaint(new GradientPaint(0, 268, new Color(0xE6F0E2), 0, H, new Color(0x6FA3B4)));
            g.fill(stream);
            tree(g, 92, 372, 92, -Math.PI / 2, 10, new Random(9), new Color(0x5B4230));
            for (int i = 0; i < 330; i++) { // may blossom
                double a = rnd.nextDouble() * 2 * Math.PI;
                double r = Math.sqrt(rnd.nextDouble());
                float s = 5 + 8 * rnd.nextFloat();
                Color petal = new Color(rnd.nextInt(3) == 0 ? 0xF6C9CC : 0xFDF4EA);
                g.setColor(Style.alpha(petal, 0.75f));
                g.fill(new Ellipse2D.Float((float) (92 + Math.cos(a) * r * 88), (float) (228 + Math.sin(a) * r * 58), s, s * 0.85f));
            }
            lamb(g, 176, 396, 1);
            lamb(g, 214, 412, -0.85f);
            for (int i = 0; i < 520; i++) {
                float t = rnd.nextFloat();
                float y = 330 + (H - 330) * t;
                float x = rnd.nextFloat() * W;
                if (x > 215 && x < 365 && y < 540) { // clear of the water, near enough
                    continue;
                }
                float h = 5 + 15 * t;
                g.setStroke(new BasicStroke(1.3f + t));
                g.setColor(new Color(rnd.nextBoolean() ? 0xB5D063 : 0x3F6B27));
                g.draw(new Line2D.Float(x, y, x + (rnd.nextFloat() - 0.5f) * h * 0.6f, y - h));
                if (i % 7 == 0) {
                    g.setColor(new Color(i % 2 == 0 ? 0xF7DD5E : 0xFFFDF2));
                    g.fill(new Ellipse2D.Float(x - 2 - 2 * t, y - h - 3, 4 + 4 * t, 4 + 3 * t));
                }
            }
        }
    };

    static final int W = 400;
    static final int H = 540;
    private static final int CAPTION = 66;

    private final String caption;

    SeasonArt(String caption) {
        this.caption = caption;
    }

    abstract void scene(Graphics2D g, Random rnd);

    /** A card with a round-headed window in it, like something kept from an old book. */
    void paint(Graphics2D g) {
        Style.card(g, W, H, 1);
        Path2D window = new Path2D.Float();
        float side = 34;
        float top = 38;
        float foot = H - CAPTION - 14;
        float r = W / 2f - side;
        window.moveTo(side, foot);
        window.lineTo(side, top + r);
        window.append(new Arc2D.Float(side, top, 2 * r, 2 * r, 180, -180, Arc2D.OPEN), true);
        window.lineTo(W - side, foot);
        window.closePath();
        Shape clip = g.getClip();
        g.clip(window);
        scene(g, new Random(ordinal() * 71L + 3));
        Random grain = new Random(ordinal());
        for (int i = 0; i < 2600; i++) { // dry brush
            float s = 3 + 12 * grain.nextFloat();
            float x = grain.nextFloat() * W;
            float y = grain.nextFloat() * H;
            g.setStroke(new BasicStroke(0.8f + grain.nextFloat()));
            g.setColor(grain.nextBoolean() ? new Color(255, 246, 222, 20) : new Color(50, 28, 10, 16));
            g.draw(new Line2D.Float(x, y, x + s, y + (grain.nextFloat() - 0.5f) * 4));
        }
        g.setClip(clip);
        g.setStroke(new BasicStroke(3.4f));
        g.setColor(Style.alpha(Style.BRASS, 0.9f));
        g.draw(window);
        g.setStroke(new BasicStroke(1));
        g.setColor(Style.alpha(Style.INK, 0.5f));
        g.draw(window);
        Style.centred(g, caption, W / 2f, H - 40, Style.font(Font.ITALIC, 25), Style.INK);
    }

    // --- brushwork ---------------------------------------------------------------------

    private static void sky(Graphics2D g, int above, int below) {
        g.setPaint(new GradientPaint(0, 30, new Color(above), 0, 250, new Color(below)));
        g.fill(new Rectangle2D.Float(0, 0, W, 300));
    }

    private static void glow(Graphics2D g, float x, float y, int colour) {
        Color c = new Color(colour);
        g.setPaint(new RadialGradientPaint(x, y, 130, new float[] {0, 0.16f, 0.2f, 1},
                new Color[] {c, c, Style.alpha(c, 0.5f), Style.alpha(c, 0)}));
        g.fill(new Rectangle2D.Float(0, 0, W, 320));
    }

    private static void hills(Graphics2D g, float y, float rise, int colour, float seed) {
        Path2D ridge = new Path2D.Float();
        ridge.moveTo(0, H);
        for (int x = 0; x <= W; x += 6) {
            ridge.lineTo(x, y + rise - rise * 2.4f * fbm(x * 0.011f + seed * 9, seed, 3, 907));
        }
        ridge.lineTo(W, H);
        ridge.closePath();
        g.setColor(new Color(colour));
        g.fill(ridge);
    }

    private static void ground(Graphics2D g, float y, int far, int near) {
        Path2D field = new Path2D.Float();
        field.moveTo(0, H);
        field.lineTo(0, y + 6);
        field.curveTo(W * 0.3f, y - 8, W * 0.7f, y + 8, W, y - 2);
        field.lineTo(W, H);
        field.closePath();
        g.setPaint(new GradientPaint(0, y, new Color(far), 0, H, new Color(near)));
        g.fill(field);
    }

    private static void tree(Graphics2D g, double x, double y, double length, double angle, float thick, Random rnd, Color bark) {
        double ex = x + Math.cos(angle) * length;
        double ey = y + Math.sin(angle) * length;
        g.setStroke(new BasicStroke(thick, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(bark);
        g.draw(new Line2D.Double(x, y, ex, ey));
        if (thick < 1.1f) {
            return;
        }
        int limbs = thick > 6 ? 3 : 2;
        for (int i = 0; i < limbs; i++) {
            double turn = (i - (limbs - 1) / 2.0) * 0.72 + (rnd.nextDouble() - 0.5) * 0.4;
            tree(g, ex, ey, length * (0.58 + 0.16 * rnd.nextDouble()), angle + turn, thick * 0.62f, rnd, bark);
        }
    }

    /** A small grey one from behind, going away, with its plough. */
    private static void tractor(Graphics2D g, float x, float y) {
        g.setColor(new Color(30, 16, 8, 90));
        g.fill(new Ellipse2D.Float(x - 48, y + 26, 96, 14));
        g.setColor(new Color(0x2B2420));
        g.fillRoundRect((int) x - 38, (int) y - 20, 19, 54, 9, 9);
        g.fillRoundRect((int) x + 19, (int) y - 20, 19, 54, 9, 9);
        g.setColor(new Color(0x857E74));
        g.fillRoundRect((int) x - 20, (int) y - 26, 40, 36, 10, 10);
        g.setColor(new Color(0x6A645C));
        g.fillRoundRect((int) x - 40, (int) y - 28, 23, 13, 9, 9);
        g.fillRoundRect((int) x + 17, (int) y - 28, 23, 13, 9, 9);
        g.setColor(new Color(0x4B3A2C)); // a farmer in a flat cap
        g.fillRoundRect((int) x - 12, (int) y - 52, 24, 32, 12, 12);
        g.setColor(new Color(0xC49A78));
        g.fill(new Ellipse2D.Float(x - 7, y - 65, 14, 15));
        g.setColor(new Color(0x5E5340));
        g.fill(new Ellipse2D.Float(x - 10, y - 69, 20, 10));
        g.setStroke(new BasicStroke(4));
        g.setColor(new Color(0x9A3F28));
        g.draw(new Line2D.Float(x - 34, y + 22, x + 34, y + 22));
        for (int i = -1; i <= 1; i++) {
            g.draw(new Line2D.Float(x + i * 24, y + 22, x + i * 24 + 6, y + 40));
        }
    }

    private static void robin(Graphics2D g, float x, float y) {
        g.setStroke(new BasicStroke(1.4f));
        g.setColor(new Color(0x3A2A20));
        g.draw(new Line2D.Float(x - 2, y + 7, x - 2, y + 13));
        g.draw(new Line2D.Float(x + 3, y + 7, x + 3, y + 13));
        g.setColor(new Color(0x7A6248));
        g.fill(new Ellipse2D.Float(x - 11, y - 9, 22, 18));
        g.fill(new Ellipse2D.Float(x + 1, y - 18, 14, 13));
        Path2D tail = new Path2D.Float();
        tail.moveTo(x - 9, y - 2);
        tail.lineTo(x - 21, y + 4);
        tail.lineTo(x - 8, y + 5);
        g.fill(tail);
        g.setColor(new Color(0xD5602C));
        g.fill(new Ellipse2D.Float(x + 1, y - 13, 13, 16));
        g.setColor(new Color(0x221814));
        g.fill(new Ellipse2D.Float(x + 8.5f, y - 15, 2.6f, 2.6f));
        g.draw(new Line2D.Float(x + 14, y - 11, x + 18, y - 10.5f));
    }

    /** @param size its height, negative to face the other way */
    private static void lamb(Graphics2D g, float x, float y, float size) {
        var before = g.getTransform();
        g.translate(x, y);
        g.scale(size, Math.abs(size));
        g.setStroke(new BasicStroke(3));
        g.setColor(new Color(0x4A3D34));
        for (int leg : new int[] {-9, -5, 6, 10}) {
            g.draw(new Line2D.Float(leg, 6, leg, 20));
        }
        g.setColor(new Color(0xFBF5E6));
        for (int i = 0; i < 7; i++) {
            g.fill(new Ellipse2D.Float(-17 + i * 4.4f, -9 + (i % 2) * 3, 13, 15));
        }
        g.setColor(new Color(0x4A3D34));
        g.fill(new Ellipse2D.Float(14, -13, 12, 10));
        g.fill(new Ellipse2D.Float(11, -13, 7, 4));
        g.setTransform(before);
    }
}
