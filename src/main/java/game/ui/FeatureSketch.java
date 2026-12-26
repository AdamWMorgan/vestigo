package game.ui;

import game.artefact.Feature;
import game.artefact.Mosaic;
import game.world.Noise;
import game.world.Tint;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;

/** Field drawings of what stays in the ground: seen from straight above, in ink with a little watercolour. */
final class FeatureSketch {
    private static final Color STONE = new Color(0xCFC3A8);
    private static final Color BURNT = new Color(0xB4603F);
    private static final Color CHARCOAL = new Color(0x4A3D35);

    private FeatureSketch() {
    }

    /** A plan with a metre scale under it, centred on a point. @param width how much room there is */
    static void plan(Graphics2D g, Feature feature, float cx, float cy, float width) {
        float u = Math.min(width / (2 * feature.halfX), 245 / (2 * feature.halfZ));
        switch (feature) {
            case MOSAIC -> mosaic(g, cx, cy, u);
            case HEARTH -> hearth(g, cx, cy, u);
            case KILN -> kiln(g, cx, cy, u);
            case WALL -> wall(g, cx, cy, u);
        }
        float metre = u > 160 ? 0.5f : 1;
        float y = cy + feature.halfZ * u + 26;
        float x = cx - metre * u / 2;
        g.setStroke(new BasicStroke(1.4f));
        g.setColor(Style.FADED);
        g.draw(new Line2D.Float(x, y, x + metre * u, y));
        for (int i = 0; i <= 2; i++) {
            g.draw(new Line2D.Float(x + i * metre * u / 2, y - 5, x + i * metre * u / 2, y));
        }
        Style.text(g, metre == 1 ? "1 m" : "50 cm", x + metre * u + 9, y + 3, Style.font(Font.ITALIC, 15), Style.FADED);
    }

    /** The same thing as a mark on the estate map, a few millimetres across. */
    static void mark(Graphics2D g, Feature feature, float x, float y) {
        g.setColor(Style.CREAM);
        g.fill(new Ellipse2D.Float(x - 12, y - 12, 24, 24));
        g.setColor(Style.INK);
        g.setStroke(new BasicStroke(1.5f));
        g.draw(new Ellipse2D.Float(x - 12, y - 12, 24, 24));
        switch (feature) {
            case MOSAIC -> {
                for (int i = 0; i < 9; i++) {
                    g.setColor(i % 2 == 0 ? BURNT : Style.INK);
                    g.fill(new Rectangle2D.Float(x - 7 + i % 3 * 5, y - 7 + i / 3 * 5, 4, 4));
                }
            }
            case HEARTH -> {
                Path2D flame = new Path2D.Float();
                flame.moveTo(x, y - 9);
                flame.curveTo(x + 2, y - 4, x + 7, y - 1, x + 5, y + 4);
                flame.curveTo(x + 4, y + 8, x - 4, y + 8, x - 5, y + 4);
                flame.curveTo(x - 6, y, x - 2, y - 2, x, y - 9);
                g.setColor(BURNT);
                g.fill(flame);
                g.setColor(Style.INK);
                g.draw(flame);
            }
            case KILN -> {
                g.setColor(BURNT);
                g.fill(new Rectangle2D.Float(x - 1, y - 2.5f, 9, 5));
                g.fill(new Ellipse2D.Float(x - 8, y - 5, 10, 10));
                g.setColor(Style.INK);
                g.draw(new Ellipse2D.Float(x - 8, y - 5, 10, 10));
                g.draw(new Line2D.Float(x + 1, y - 2.5f, x + 8, y - 2.5f));
                g.draw(new Line2D.Float(x + 1, y + 2.5f, x + 8, y + 2.5f));
            }
            case WALL -> {
                g.draw(new Rectangle2D.Float(x - 8, y - 5, 16, 10));
                g.draw(new Line2D.Float(x - 8, y, x + 8, y));
                g.draw(new Line2D.Float(x, y - 5, x, y));
                g.draw(new Line2D.Float(x - 4, y, x - 4, y + 5));
                g.draw(new Line2D.Float(x + 4, y, x + 4, y + 5));
            }
        }
    }

    // --- by hand -------------------------------------------------------------------------

    private static Color wash(Color c, int n, float strength) {
        float s = 0.88f + 0.22f * Noise.hash(n, 1, 871);
        return new Color(Math.min(255, Math.round(c.getRed() * s)), Math.min(255, Math.round(c.getGreen() * s)),
                Math.min(255, Math.round(c.getBlue() * s)), Math.round(255 * strength));
    }

    /** A stone nobody drew with a ruler. */
    private static void stone(Graphics2D g, float x, float y, float hx, float hy, float turn, int n, Color c) {
        Path2D p = new Path2D.Float();
        for (int k = 0; k < 12; k++) {
            double a = Math.PI * 2 * k / 12;
            double cos = Math.cos(a);
            double sin = Math.sin(a);
            double box = Math.pow(Math.pow(Math.abs(cos), 5) + Math.pow(Math.abs(sin), 5), -0.2) * (0.90 + 0.16 * Noise.hash(n, k, 873));
            double px = cos * box * hx;
            double py = sin * box * hy;
            double qx = x + px * Math.cos(turn) - py * Math.sin(turn);
            double qy = y + px * Math.sin(turn) + py * Math.cos(turn);
            if (k == 0) {
                p.moveTo(qx, qy);
            } else {
                p.lineTo(qx, qy);
            }
        }
        p.closePath();
        g.setColor(wash(c, n, 0.85f));
        g.fill(p);
        g.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(Style.alpha(Style.INK, 0.85f));
        g.draw(p);
    }

    private static void mosaic(Graphics2D g, float cx, float cy, float u) {
        float cube = 2 * Feature.MOSAIC.halfX * u / Mosaic.COLUMNS;
        float left = cx - Feature.MOSAIC.halfX * u;
        float top = cy - Feature.MOSAIC.halfZ * u;
        g.setStroke(new BasicStroke(1.3f));
        for (int row = 0; row < Mosaic.ROWS; row++) {
            for (int column = 0; column < Mosaic.COLUMNS; column++) {
                Tint t = Mosaic.at(column, row);
                if (t == null) {
                    continue;
                }
                float x = left + column * cube;
                float y = top + row * cube;
                g.setColor(new Color(Math.min(1, t.r()), Math.min(1, t.g()), Math.min(1, t.b()), 0.82f));
                g.fill(new Rectangle2D.Float(x + 0.35f, y + 0.35f, cube - 0.7f, cube - 0.7f));
                g.setColor(Style.alpha(Style.INK, 0.8f)); // and a line where the floor is broken off
                if (Mosaic.at(column - 1, row) == null) {
                    g.draw(new Line2D.Float(x, y, x, y + cube));
                }
                if (Mosaic.at(column + 1, row) == null) {
                    g.draw(new Line2D.Float(x + cube, y, x + cube, y + cube));
                }
                if (Mosaic.at(column, row - 1) == null) {
                    g.draw(new Line2D.Float(x, y, x + cube, y));
                }
                if (Mosaic.at(column, row + 1) == null) {
                    g.draw(new Line2D.Float(x, y + cube, x + cube, y + cube));
                }
            }
        }
    }

    private static void scorch(Graphics2D g, float x, float y, float rx, float ry, float strength) {
        for (int i = 0; i < 14; i++) {
            float s = 1 - i / 15f;
            g.setColor(Style.alpha(CHARCOAL, strength / 9));
            g.fill(new Ellipse2D.Float(x - rx * s, y - ry * s, 2 * rx * s, 2 * ry * s));
        }
    }

    private static void hearth(Graphics2D g, float cx, float cy, float u) {
        int n = 0;
        for (int row = 0; row < 7; row++) {
            for (int i = 0; i < 24; i++, n++) {
                stone(g, cx + (-0.46f + i * 0.040f) * u, cy + (-0.36f + row * 0.115f) * u, 0.017f * u, 0.051f * u, 0, n, BURNT);
            }
        }
        scorch(g, cx, cy + 0.08f * u, 0.36f * u, 0.30f * u, 0.9f);
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < 5; i++) {
                stone(g, cx + side * 0.595f * u, cy + (-0.42f + i * 0.21f) * u, 0.075f * u, 0.097f * u, 0, 200 + n++, STONE);
            }
        }
        for (int i = 0; i < 6; i++) {
            stone(g, cx + (-0.50f + i * 0.20f) * u, cy - 0.50f * u, 0.094f * u, 0.072f * u, 0, 200 + n++, STONE);
        }
    }

    private static void kiln(Graphics2D g, float cx, float cy, float u) {
        float x0 = cx - 0.40f * u;
        scorch(g, x0, cy, 0.42f * u, 0.42f * u, 1.1f);
        scorch(g, cx + 0.48f * u, cy, 0.50f * u, 0.18f * u, 0.8f);
        for (int i = 0; i < 20; i++) {
            double a = Math.PI * 2 * i / 20;
            if (Math.min(a, Math.PI * 2 - a) > 0.42) {
                stone(g, x0 + (float) Math.cos(a) * 0.47f * u, cy + (float) Math.sin(a) * 0.47f * u, 0.085f * u, 0.080f * u, (float) a, i, BURNT);
            }
        }
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < 6; i++) {
                stone(g, cx + (0.11f + i * 0.155f) * u, cy + side * 0.24f * u, 0.080f * u, 0.070f * u, 0, 40 + i * 2 + side, STONE);
            }
        }
        stone(g, x0 - 0.04f * u, cy, 0.17f * u, 0.10f * u, 0.1f, 60, BURNT);
    }

    private static void wall(Graphics2D g, float cx, float cy, float u) {
        g.setColor(wash(STONE, 3, 0.4f));
        g.fill(new Rectangle2D.Float(cx - (Feature.WALL.halfX - 0.05f) * u, cy - 0.2f * u, (2 * Feature.WALL.halfX - 0.1f) * u, 0.4f * u));
        for (int i = 0; i < 90; i++) {
            float r = (0.030f + 0.030f * Noise.hash(i, 4, 877)) * u;
            stone(g, cx + (Noise.hash(i, 1, 877) * 2 - 1) * (Feature.WALL.halfX - 0.1f) * u, cy + (Noise.hash(i, 2, 877) - 0.5f) * 0.30f * u, r, r, i, 400 + i,
                    STONE);
        }
        int n = 0;
        for (int side = -1; side <= 1; side += 2) {
            float x = -Feature.WALL.halfX;
            while (x < Feature.WALL.halfX - 0.10f) {
                float length = Math.min(Feature.WALL.halfX - x, 0.20f + 0.15f * Noise.hash(n, 3, 859));
                stone(g, cx + (x + length / 2) * u, cy + side * 0.255f * u, (length / 2 - 0.01f) * u, 0.095f * u, 0, 600 + n++, STONE);
                x += length;
            }
        }
    }
}
