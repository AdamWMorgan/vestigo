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
            case FLOOR, ROAD, DITCH, FACING, RAMPART, RUBBLE -> throw new IllegalArgumentException("Nobody ever sees the whole of " + feature.phrase);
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
        body(g, part, body, axes, middle.x * u, middle.y * u, u);
        g.setClip(clip);
        g.setTransform(before);
        g.translate(cx - paper.getCenterX() * u, cy - paper.getCenterY() * u);
        g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1, new float[] {9, 6}, 0));
        g.setColor(Style.alpha(Style.INK, 0.7f));
        g.draw(edges);
        g.setTransform(before);
        scale(g, cx, cy + (float) paper.getHeight() * u / 2 + 26, u);
    }

    /** Something built, and the trenches that show it. */
    record Shown(Part part, List<TrenchSite> trenches) {
    }

    /**
     * One place as far as anyone knows it: what the trenches there have shown, and a cross for each thing that said something.
     *
     * @param axes  which way to hold the paper
     * @param spots where things lay, in the world
     */
    static void place(Graphics2D g, List<Shown> parts, List<TrenchSite> trenches, List<Vector2f> spots, TrenchSite axes, float cx, float cy,
                      float width, float height) {
        UnaryOperator<Vector2f> to = p -> axes.toLocal(p.x, p.y);
        Path2D cut = new Path2D.Float();
        trenches.forEach(t -> cut.append(outline(t, to), false));
        Rectangle2D paper = trenches.isEmpty() ? null : cut.getBounds2D();
        for (Vector2f spot : spots) {
            Vector2f at = to.apply(spot);
            Rectangle2D round = new Rectangle2D.Float(at.x - 0.6f, at.y - 0.6f, 1.2f, 1.2f);
            paper = paper == null ? round : paper.createUnion(round);
        }
        if (paper == null) {
            return;
        }
        float u = (float) Math.min(70, Math.min(width / paper.getWidth(), height / paper.getHeight()));
        AffineTransform before = g.getTransform();
        Shape clip = g.getClip();
        g.translate(cx - paper.getCenterX() * u, cy - paper.getCenterY() * u);
        AffineTransform paperAxes = g.getTransform();
        AffineTransform enlarge = AffineTransform.getScaleInstance(u, u);
        g.setColor(Style.alpha(CLAY, 0.22f));
        for (TrenchSite t : trenches) {
            g.fill(enlarge.createTransformedShape(outline(t, to)));
        }
        for (Shown shown : parts) {
            Part part = shown.part;
            for (TrenchSite t : shown.trenches) {
                Shape whole = g.getClip();
                g.clip(enlarge.createTransformedShape(outline(t, to)));
                Shape body = enlarge.createTransformedShape(shape(part, to, 1));
                switch (part.feature()) {
                    case DITCH, FACING, RAMPART, RUBBLE -> body(g, part, body, axes, 0, 0, u);
                    default -> { // these are drawn square to the paper
                        Vector2f middle = axes.toLocal(part.frame().x(), part.frame().z());
                        g.translate(middle.x * u, middle.y * u);
                        g.rotate(axes.yaw() - part.frame().yaw());
                        body(g, part, body, axes, 0, 0, u);
                    }
                }
                g.setTransform(paperAxes);
                g.setClip(whole);
            }
        }
        g.setClip(clip);
        g.setTransform(paperAxes);
        g.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1, new float[] {7, 5}, 0));
        g.setColor(Style.alpha(Style.INK, 0.6f));
        trenches.forEach(t -> g.draw(enlarge.createTransformedShape(outline(t, to))));
        for (Vector2f spot : spots) {
            Vector2f at = to.apply(spot);
            for (int i = 0; i < 2; i++) { // paper first, so that it shows over stones
                g.setStroke(new BasicStroke(i == 0 ? 4.6f : 2, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(i == 0 ? Style.alpha(Style.CREAM, 0.9f) : Style.RUST);
                g.draw(new Line2D.Float(at.x * u - 4, at.y * u - 4, at.x * u + 4, at.y * u + 4));
                g.draw(new Line2D.Float(at.x * u - 4, at.y * u + 4, at.x * u + 4, at.y * u - 4));
            }
        }
        g.setTransform(before);
        scale(g, cx, cy + (float) paper.getHeight() * u / 2 + 24, u);
    }

    /** What it is made of, with its middle at x and y. */
    private static void body(Graphics2D g, Part part, Shape body, TrenchSite axes, float x, float y, float u) {
        float half = part.length() / 2;
        switch (part.feature()) {
            case MOSAIC -> mosaic(g, x, y, u);
            case HEARTH -> hearth(g, x, y, u);
            case KILN -> kiln(g, x, y, u);
            case WALL -> wall(g, x, y, u, half);
            case FLOOR -> flags(g, x, y, u, half, part.half());
            case ROAD -> cobbles(g, x, y, u, half, part.half());
            case DITCH -> silt(g, body, u);
            case FACING -> part.stretches().forEach(s -> blocks(g, s, axes, u));
            case RAMPART -> sods(g, body, u);
            case RUBBLE -> fallen(g, body, u);
        }
    }

    /** The outline of a trench, on any sheet of paper. */
    static Path2D outline(TrenchSite site, UnaryOperator<Vector2f> to) {
        Path2D p = new Path2D.Float();
        for (int i = 0; i < 4; i++) {
            Vector2f at = to.apply(site.toWorld((i == 1 || i == 2 ? 1 : -1) * site.halfX(), (i > 1 ? 1 : -1) * site.halfZ()));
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
        float metre = u > 160 ? 0.5f : u < 22 ? 5 : 1;
        float x = cx - metre * u / 2;
        g.setStroke(new BasicStroke(1.4f));
        g.setColor(Style.FADED);
        g.draw(new Line2D.Float(x, y, x + metre * u, y));
        for (int i = 0; i <= 2; i++) {
            g.draw(new Line2D.Float(x + i * metre * u / 2, y - 5, x + i * metre * u / 2, y));
        }
        Style.text(g, metre == 5 ? "5 m" : metre == 1 ? "1 m" : "50 cm", x + metre * u + 9, y + 3, Style.font(Font.ITALIC, 15), Style.FADED);
    }

    /**
     * The same thing sliced through from the side, from the turf at the top down past the clay.
     *
     * @param x  left edge of the slice
     * @param w  how wide it is
     * @param cm how long a centimetre is on the paper
     */
    static void cut(Graphics2D g, Part part, float x, float turf, float w, float cm) {
        float top = turf + part.depthCm() * cm;
        float base = turf + part.baseCm() * cm;
        float mid = x + w / 2;
        switch (part.feature()) {
            case WALL, FACING -> {
                float half = Math.min(w / 2 - 2, 15);
                float course = 13;
                int n = 0;
                for (float y = base; y > top + 3; y -= course, n++) { // squared off at the top, like the real one
                    float h = Math.min(course, y - top) / 2;
                    float split = n % 2 == 0 ? 0.1f : -0.2f;
                    stone(g, mid - half * (1 - split) / 2, y - h, half * (1 + split) / 2 - 0.5f, h - 0.5f, 0, n * 2 + 1, STONE);
                    stone(g, mid + half * (1 + split) / 2, y - h, half * (1 - split) / 2 - 0.5f, h - 0.5f, 0, n * 2 + 2, STONE);
                }
            }
            case RAMPART -> {
                g.setColor(new Color(0xBFA874));
                g.fill(new Rectangle2D.Float(x, top, w, base - top));
                int n = 0;
                for (float y = top + 5; y < base - 3; y += 11.5f, n++) {
                    for (float at = x - (n % 2) * 11; at < x + w; at += 22) {
                        stone(g, at + 11, y, 10, 4.6f, 0, 900 + n * 5 + (int) (at - x), new Color(0x7C7347));
                    }
                }
            }
            case DITCH -> { // silted right up, and cut on down into the clay
                float half = Math.min(w / 2, 24);
                Path2D hollow = new Path2D.Float();
                hollow.moveTo(mid - half, top);
                hollow.curveTo(mid - half * 0.7f, base, mid - half * 0.5f, base + 14, mid, base + 15);
                hollow.curveTo(mid + half * 0.5f, base + 14, mid + half * 0.7f, base, mid + half, top);
                hollow.closePath();
                g.setColor(new Color(0x54483A));
                g.fill(hollow);
                g.setStroke(new BasicStroke(1.3f));
                g.setColor(Style.alpha(Style.INK, 0.8f));
                g.draw(hollow);
            }
            case RUBBLE -> {
                for (int i = 0; i < w / 8; i++) {
                    stone(g, x + 4 + i * 8, top + (0.15f + 0.65f * Noise.hash(i, 1, 897)) * (base - top), 6, 4.5f, 0.4f * i, 910 + i, STONE);
                }
            }
            case ROAD -> {
                g.setColor(new Color(0x7A6A52));
                g.fill(new Rectangle2D.Float(x, top + 4, w, base - top - 4));
                for (int i = 0; i < w / 9; i++) {
                    stone(g, x + 4.5f + i * 9, top + 5, 5, 5, 0, 920 + i, new Color(0xA7A08F));
                }
            }
            case FLOOR -> {
                for (int i = 0; i < w / 18; i++) {
                    stone(g, x + 9 + i * 18, (top + base) / 2, 9, (base - top) / 2, 0, 930 + i, STONE);
                }
            }
            case MOSAIC -> {
                g.setColor(STONE);
                g.fill(new Rectangle2D.Float(x, top + 4, w, base - top - 4));
                for (int i = 0; i < w / 5; i++) {
                    g.setColor(i % 3 == 0 ? BURNT : i % 3 == 1 ? Style.INK : Style.CREAM);
                    g.fill(new Rectangle2D.Float(x + i * 5, top, 4, 5));
                }
            }
            case HEARTH, KILN -> {
                g.setColor(BURNT);
                g.fill(new Rectangle2D.Float(x + 2, top + 4, w - 4, base - top - 4));
                stone(g, x + 5, (top + base) / 2, 5, (base - top) / 2, 0, 940, STONE);
                stone(g, x + w - 5, (top + base) / 2, 5, (base - top) / 2, 0, 941, STONE);
                g.setColor(CHARCOAL);
                g.fill(new Rectangle2D.Float(x + 10, top + 4, Math.max(2, w - 20), 5));
            }
        }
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
            case FACING -> { // merlons
                for (int i = -1; i <= 1; i++) {
                    g.fill(new Rectangle2D.Float(x + i * 6 - 2, y - 6, 4, 4));
                }
                g.draw(new Rectangle2D.Float(x - 8, y - 2, 16, 8));
                g.draw(new Line2D.Float(x, y - 2, x, y + 6));
            }
            case RAMPART -> {
                for (int i = 0; i < 4; i++) {
                    g.draw(new Line2D.Float(x - 3 - 1.8f * i, y - 5 + 3.4f * i, x + 3 + 1.8f * i, y - 5 + 3.4f * i));
                }
            }
            case RUBBLE -> {
                g.draw(new Ellipse2D.Float(x - 7, y - 1, 7, 5.5f));
                g.draw(new Ellipse2D.Float(x + 1.5f, y + 1, 6, 4.5f));
                g.draw(new Ellipse2D.Float(x - 2, y - 7, 6, 5));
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

    /** Squared blocks along the front of a rampart, with rough packing behind. */
    private static void blocks(Graphics2D g, TrenchSite stretch, TrenchSite axes, float u) {
        AffineTransform before = g.getTransform();
        Vector2f middle = axes.toLocal(stretch.x(), stretch.z());
        g.translate(middle.x * u, middle.y * u);
        g.rotate(axes.yaw() - stretch.yaw());
        int n = Math.max(1, Math.round(stretch.halfX() / 0.30f));
        float hx = stretch.halfX() / n;
        for (int i = 0; i < n; i++) {
            float x = (2 * i + 1) * hx - stretch.halfX();
            int seed = Math.round(stretch.x() * 7 + stretch.z() * 13) + i;
            for (int k = 0; k < 2; k++) {
                stone(g, (x + (k - 0.5f) * hx) * u, -0.18f * u, 0.45f * hx * u, 0.13f * u, 0.2f, 40 + seed + k * 31, new Color(0xB3A78F));
            }
            stone(g, x * u, 0.14f * u, 0.94f * hx * u, 0.20f * u, 0, seed, STONE);
        }
        g.setTransform(before);
    }

    /** Turves like bricks, with clay in the joints. */
    private static void sods(Graphics2D g, Shape body, float u) {
        Shape clip = g.getClip();
        g.setColor(new Color(0xBFA874));
        g.fill(body);
        g.clip(body);
        Rectangle2D box = g.getClipBounds();
        float w = 0.46f * u;
        float h = 0.30f * u;
        for (int row = (int) Math.floor(box.getMinY() / h) - 1; row * h < box.getMaxY(); row++) {
            for (int i = (int) Math.floor(box.getMinX() / w) - 1; i * w < box.getMaxX() + w; i++) {
                stone(g, (i + 0.5f * (row & 1)) * w, (row + 0.5f) * h, 0.45f * w, 0.42f * h, 0, row * 57 + i, new Color(0x7C7347));
            }
        }
        g.setClip(clip);
    }

    /** Stones lying as they fell. */
    private static void fallen(Graphics2D g, Shape body, float u) {
        Shape clip = g.getClip();
        g.clip(body);
        Rectangle2D box = g.getClipBounds();
        float step = 0.5f * u;
        for (int j = (int) Math.floor(box.getMinY() / step); j * step < box.getMaxY(); j++) {
            for (int i = (int) Math.floor(box.getMinX() / step); i * step < box.getMaxX(); i++) {
                if (Noise.hash(i, j, 891) < 0.6f) {
                    float r = (0.09f + 0.09f * Noise.hash(i, j, 892)) * u;
                    stone(g, (i + 0.2f + 0.6f * Noise.hash(i, j, 893)) * step, (j + 0.2f + 0.6f * Noise.hash(i, j, 894)) * step, r, r * 0.75f,
                            3 * Noise.hash(i, j, 895), i * 41 + j, STONE);
                }
            }
        }
        g.setClip(clip);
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
