package game.ui;

import com.jme3.math.Vector2f;
import game.artefact.Feature;
import game.artefact.Mosaic;
import game.land.Part;
import game.world.Noise;
import game.world.Tint;
import game.world.TrenchSite;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.awt.geom.Rectangle2D;
import java.util.List;
import java.util.function.UnaryOperator;

/** Field drawings of what stays in the ground: seen from straight above, in ink with a little watercolour. */
final class FeatureSketch {
    private static final Color STONE = new Color(0xCFC3A8);
    private static final Color BURNT = new Color(0xB4603F);
    private static final Color CHARCOAL = new Color(0x4A3D35);
    private static final Color CLAY = new Color(0xC79A54);

    private FeatureSketch() {
    }

    /** A plan with a metre scale under it, centred on a point. @param width how much room there is */
    static void plan(Graphics2D g, Feature feature, float cx, float cy, float width) {
        float u = Math.min(width / (2 * feature.halfX), 245 / (2 * feature.halfZ));
        switch (feature) {
            case MOSAIC -> mosaic(g, cx, cy, u);
            case HEARTH -> hearth(g, cx, cy, u);
            case KILN -> kiln(g, cx, cy, u);
            case WALL -> wall(g, cx, cy, u, feature.halfX);
            case FLOOR, ROAD, DITCH -> throw new IllegalArgumentException("Nobody ever sees the whole of " + feature.phrase);
        }
        scale(g, cx, cy + feature.halfZ * u + 26, u);
    }

    /**
     * As much of something as the trenches here show, with their edges dashed in.
     *
     * @param axes which way to hold the paper: what it runs along goes across the page
     */
    static void part(Graphics2D g, Part part, List<TrenchSite> trenches, TrenchSite axes, float cx, float cy, float width) {
        Path2D cut = new Path2D.Float();
        trenches.forEach(t -> cut.append(outline(t, p -> axes.toLocal(p.x, p.y)), false));
        Rectangle2D paper = cut.getBounds2D();
        float u = (float) Math.min(width / paper.getWidth(), 245 / paper.getHeight());
        AffineTransform before = g.getTransform();
        Shape clip = g.getClip();
        g.translate(cx - paper.getCenterX() * u, cy - paper.getCenterY() * u);
        AffineTransform enlarge = AffineTransform.getScaleInstance(u, u);
        Shape edges = enlarge.createTransformedShape(cut);
        Shape body = enlarge.createTransformedShape(shape(part, p -> axes.toLocal(p.x, p.y), 1));
        g.setColor(Style.alpha(CLAY, 0.22f));
        g.fill(edges);
        g.clip(edges);
        Vector2f middle = axes.toLocal(part.frame().x(), part.frame().z());
        float x = middle.x * u;
        float y = middle.y * u;
        float half = part.length() / 2;
        switch (part.feature()) {
            case MOSAIC -> mosaic(g, x, y, u);
            case HEARTH -> hearth(g, x, y, u);
            case KILN -> kiln(g, x, y, u);
            case WALL -> wall(g, x, y, u, half);
            case FLOOR -> flags(g, x, y, u, half, part.half());
            case ROAD -> cobbles(g, x, y, u, half, part.half());
            case DITCH -> silt(g, body, u);
        }
        g.setClip(clip);
        g.setTransform(before);
        g.translate(cx - paper.getCenterX() * u, cy - paper.getCenterY() * u);
        g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1, new float[] {9, 6}, 0));
        g.setColor(Style.alpha(Style.INK, 0.7f));
        g.draw(edges);
        g.setTransform(before);
        scale(g, cx, cy + (float) paper.getHeight() * u / 2 + 26, u);
    }

    /** The outline of a trench, on any sheet of paper. */
    static Path2D outline(TrenchSite site, UnaryOperator<Vector2f> to) {
        Path2D p = new Path2D.Float();
        for (int i = 0; i < 4; i++) {
            Vector2f at = to.apply(site.toWorld((i == 1 || i == 2 ? 1 : -1) * TrenchSite.HALF_X, (i > 1 ? 1 : -1) * TrenchSite.HALF_Z));
            if (i == 0) {
                p.moveTo(at.x, at.y);
            } else {
                p.lineTo(at.x, at.y);
            }
        }
        p.closePath();
        return p;
    }

    /** The outline of something in the plan of the land, on any sheet of paper. @param unit how long a metre is there */
    static Shape shape(Part part, UnaryOperator<Vector2f> to, float unit) {
        Path2D line = new Path2D.Float();
        for (Vector2f p : part.line()) {
            Vector2f at = to.apply(p);
            if (line.getCurrentPoint() == null) {
                line.moveTo(at.x, at.y);
            } else {
                line.lineTo(at.x, at.y);
            }
        }
        return new BasicStroke(2 * part.half() * unit, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND).createStrokedShape(line);
    }

    private static void scale(Graphics2D g, float cx, float y, float u) {
        float metre = u > 160 ? 0.5f : 1;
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
            case FLOOR -> {
                g.setColor(STONE);
                g.fill(new Rectangle2D.Float(x - 7, y - 7, 14, 14));
                g.setColor(Style.INK);
                g.draw(new Rectangle2D.Float(x - 7, y - 7, 14, 14));
                g.draw(new Line2D.Float(x - 7, y, x + 7, y));
                g.draw(new Line2D.Float(x - 2, y - 7, x - 2, y));
                g.draw(new Line2D.Float(x + 2, y, x + 2, y + 7));
            }
            case ROAD -> {
                for (int i = 0; i < 9; i++) {
                    g.draw(new Ellipse2D.Float(x - 7.5f + i % 3 * 5, y - 7 + i / 3 * 5, 4, 3.6f));
                }
            }
            case DITCH -> {
                for (int side = -1; side <= 1; side += 2) { // the way a surveyor draws a hollow
                    g.draw(new Line2D.Float(x - 8, y + side * 6, x + 8, y + side * 6));
                    for (int i = -1; i <= 1; i++) {
                        g.draw(new Line2D.Float(x + i * 5, y + side * 6, x + i * 5, y + side * 2));
                    }
                }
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

    private static void wall(Graphics2D g, float cx, float cy, float u, float half) {
        g.setColor(wash(STONE, 3, 0.4f));
        g.fill(new Rectangle2D.Float(cx - (half - 0.05f) * u, cy - 0.2f * u, (2 * half - 0.1f) * u, 0.4f * u));
        for (int i = 0; i < 24.3f * 2 * half; i++) {
            float r = (0.030f + 0.030f * Noise.hash(i, 4, 877)) * u;
            stone(g, cx + (Noise.hash(i, 1, 877) * 2 - 1) * (half - 0.1f) * u, cy + (Noise.hash(i, 2, 877) - 0.5f) * 0.30f * u, r, r, i, 400 + i,
                    STONE);
        }
        int n = 0;
        for (int side = -1; side <= 1; side += 2) {
            float x = -half;
            while (x < half - 0.10f) {
                float length = Math.min(half - x, 0.20f + 0.15f * Noise.hash(n, 3, 859));
                stone(g, cx + (x + length / 2) * u, cy + side * 0.255f * u, (length / 2 - 0.01f) * u, 0.095f * u, 0, 600 + n++, STONE);
                x += length;
            }
        }
    }

    private static void flags(Graphics2D g, float cx, float cy, float u, float halfX, float halfZ) {
        int rows = Math.max(1, Math.round(2 * halfZ / 0.33f));
        float deep = 2 * halfZ / rows;
        int n = 0;
        for (int row = 0; row < rows; row++) {
            float x = -halfX - 0.4f * Noise.hash(row, 7, 859);
            while (x < halfX) {
                float length = 0.32f + 0.30f * Noise.hash(n, 5, 859);
                float from = Math.max(x, -halfX);
                float to = Math.min(x + length, halfX);
                stone(g, cx + (from + to) / 2 * u, cy + (-halfZ + (row + 0.5f) * deep) * u, ((to - from) / 2 + 0.004f) * u, (deep / 2 + 0.004f) * u, 0,
                        900 + n++, STONE);
                x += length;
            }
        }
    }

    private static void cobbles(Graphics2D g, float cx, float cy, float u, float halfX, float halfZ) {
        float gap = 0.15f;
        int n = 0;
        for (float z = -halfZ + gap / 2; z < halfZ; z += gap) {
            for (float x = -halfX + gap / 2; x < halfX; x += gap, n++) {
                float r = (0.058f + 0.018f * Noise.hash(n, 1, 881)) * u;
                stone(g, cx + (x + 0.06f * (Noise.hash(n, 2, 881) - 0.5f)) * u, cy + (z + 0.06f * (Noise.hash(n, 3, 881) - 0.5f)) * u, r, r * 0.85f,
                        6 * Noise.hash(n, 4, 881), 1200 + n, STONE);
            }
        }
    }

    /** Dark soil in lighter, with short strokes running down from the lip. */
    private static void silt(Graphics2D g, Shape body, float u) {
        g.setColor(Style.alpha(CHARCOAL, 0.45f));
        g.fill(body);
        g.setStroke(new BasicStroke(1.6f));
        g.setColor(Style.alpha(Style.INK, 0.8f));
        g.draw(body);
        PathIterator edge = body.getPathIterator(null, 0.5);
        float[] c = new float[6];
        float px = 0;
        float py = 0;
        float since = 0;
        g.setStroke(new BasicStroke(1.2f));
        for (; !edge.isDone(); edge.next()) {
            int kind = edge.currentSegment(c);
            if (kind == PathIterator.SEG_LINETO) {
                float dx = c[0] - px;
                float dy = c[1] - py;
                float length = (float) Math.hypot(dx, dy);
                for (; since < length; since += 0.16f * u) {
                    float x = px + dx * since / length;
                    float y = py + dy * since / length;
                    float reach = 0.14f * u / length;
                    float side = body.contains(x - dy * reach * 0.2f, y + dx * reach * 0.2f) ? 1 : -1;
                    g.draw(new Line2D.Float(x, y, x - dy * reach * side, y + dx * reach * side));
                }
                since -= length;
            }
            if (kind != PathIterator.SEG_CLOSE) {
                px = c[0];
                py = c[1];
            }
        }
    }
}
