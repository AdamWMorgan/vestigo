package game.ui;

import com.jme3.renderer.Camera;
import game.artefact.Rarity;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RadialGradientPaint;
import java.awt.font.FontRenderContext;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.HashSet;

/** Cream paper, umber ink and a little brass: the shared look of every panel. */
public final class Style {
    static final Color INK = new Color(0x43301F);
    static final Color FADED = new Color(0x7B6248);
    static final Color CREAM = new Color(0xF6EAD0);
    static final Color PAPER = new Color(0xEBD9B4);
    static final Color BRASS = new Color(0xB98A3C);
    static final Color RUST = new Color(0xA4502F);
    private static final String FAMILY = pickFamily();

    private Style() {
    }

    private static String pickFamily() {
        Set<String> installed = new HashSet<>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String name : List.of("Palatino Linotype", "Palatino", "Book Antiqua", "Georgia", "DejaVu Serif")) {
            if (installed.contains(name)) {
                return name;
            }
        }
        return Font.SERIF;
    }

    static Font font(int style, float size) {
        return new Font(FAMILY, style, 1).deriveFont(size);
    }

    /** Pixels per design unit: layouts are drawn for a 1080-line window. */
    static float scale(Camera camera) {
        return Math.max(0.55f, Math.min(camera.getHeight() / 1080f, camera.getWidth() / 1500f));
    }

    /** Weathered card with a soft shadow; content area is inset 10 units on every side. */
    static void card(Graphics2D g, int w, int h, float opacity) {
        for (int i = 0; i < 8; i++) {
            g.setColor(new Color(40, 24, 10, 11));
            g.fill(new RoundRectangle2D.Float(2 + i, 4 + i, w - 4 - 2 * i, h - 5 - 2 * i, 30 - i, 30 - i));
        }
        RoundRectangle2D body = new RoundRectangle2D.Float(8, 7, w - 16, h - 17, 20, 20);
        g.setPaint(new GradientPaint(0, 0, alpha(CREAM, opacity), 0, h, alpha(PAPER, opacity)));
        g.fill(body);
        var clip = g.getClip();
        g.clip(body);
        Random rnd = new Random(w * 31L + h);
        for (int i = 0; i < w * h / 900; i++) { // foxing
            float s = 0.6f + rnd.nextFloat() * rnd.nextFloat() * 3.4f;
            g.setColor(new Color(120, 82, 40, 8 + rnd.nextInt(16)));
            g.fill(new Ellipse2D.Float(rnd.nextFloat() * w, rnd.nextFloat() * h, s, s));
        }
        g.setStroke(new BasicStroke(9));
        g.setColor(new Color(130, 90, 45, 20));
        g.draw(body);
        g.setClip(clip);
        g.setStroke(new BasicStroke(1.3f));
        g.setColor(alpha(BRASS, 0.75f));
        g.draw(new RoundRectangle2D.Float(13, 12, w - 26, h - 27, 14, 14));
    }

    static Color alpha(Color c, float a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.round(255 * Math.max(0, Math.min(1, a))));
    }

    static void text(Graphics2D g, String s, float x, float y, Font f, Color c) {
        g.setFont(f);
        g.setColor(c);
        g.drawString(s, x, y);
    }

    static void centred(Graphics2D g, String s, float x, float y, Font f, Color c) {
        text(g, s, x - width(g, s, f) / 2, y, f, c);
    }

    static void right(Graphics2D g, String s, float x, float y, Font f, Color c) {
        text(g, s, x - width(g, s, f), y, f, c);
    }

    static float width(Graphics2D g, String s, Font f) {
        FontRenderContext frc = g.getFontRenderContext();
        return (float) f.getStringBounds(s, frc).getWidth();
    }

    /** Shortens a line that would overrun its space. */
    static String fit(Graphics2D g, String s, Font f, float max) {
        if (width(g, s, f) <= max) {
            return s;
        }
        String cut = s;
        while (cut.length() > 1 && width(g, cut + "\u2026", f) > max) {
            cut = cut.substring(0, cut.length() - 1);
        }
        return cut.stripTrailing() + "\u2026";
    }

    /** The same font, or a little smaller if that lets the whole line into its space. */
    static Font snug(Graphics2D g, String s, Font f, float max) {
        float w = width(g, s, f);
        return w <= max ? f : f.deriveFont(f.getSize2D() * Math.max(0.78f, max / w * 0.99f));
    }

    /** Draws wrapped text and returns the baseline after the last line. */
    static float paragraph(Graphics2D g, String s, float x, float y, float width, float leading, Font f, Color c) {
        for (String line : wrap(g, s, f, width)) {
            text(g, line, x, y, f, c);
            y += leading;
        }
        return y;
    }

    /** A story of two or three sentences, in slightly smaller type if it would run past four lines. */
    static void note(Graphics2D g, String s, float x, float y, float width) {
        Font f = font(Font.PLAIN, 21);
        boolean roomy = wrap(g, s, f, width).size() <= 4;
        paragraph(g, s, x, y, width, roomy ? 29 : 25, roomy ? f : font(Font.PLAIN, 19), INK);
    }

    private static List<String> wrap(Graphics2D g, String s, Font f, float width) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : s.split(" ")) {
            String longer = line.isEmpty() ? word : line + " " + word;
            if (width(g, longer, f) > width && !line.isEmpty()) {
                lines.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(longer);
            }
        }
        lines.add(line.toString());
        return lines;
    }

    static String pounds(int value) {
        return "\u00a3" + String.format("%,d", value);
    }

    /** A raised paper button, brass for the one most people want. */
    static void button(Graphics2D g, float x, float y, float w, float h, String label, boolean primary, boolean hot) {
        RoundRectangle2D shape = new RoundRectangle2D.Float(x, y, w, h, 22, 22);
        g.setColor(new Color(40, 24, 10, 60));
        g.fill(new RoundRectangle2D.Float(x + 1, y + 4, w - 2, h, 22, 22));
        Color base = primary ? BRASS : CREAM;
        g.setColor(hot ? base.brighter() : base);
        g.fill(shape);
        g.setStroke(new BasicStroke(hot ? 2.2f : 1.4f));
        g.setColor(primary ? new Color(0x7D5A20) : BRASS);
        g.draw(shape);
        centred(g, label, x + w / 2, y + h / 2 + 8, font(primary ? Font.BOLD : Font.PLAIN, 21), INK);
    }

    /** One line of advice on a soft dark ribbon, centred in a panel 62 units high. */
    static void ribbon(Graphics2D g, String line, int panelWidth) {
        Font f = font(Font.ITALIC, 21);
        float w = width(g, line, f) + 56;
        g.setColor(new Color(43, 29, 16, 150));
        g.fill(new RoundRectangle2D.Float((panelWidth - w) / 2, 10, w, 42, 42, 42));
        centred(g, line, panelWidth / 2f, 38, f, CREAM);
    }

    static void stars(Graphics2D g, Rarity rarity, float x, float y, float size) {
        for (int i = 0; i < Rarity.TREASURE.stars; i++) {
            g.setColor(i < rarity.stars ? BRASS : new Color(120, 90, 50, 50));
            g.fill(star(x + i * size * 1.25f + size / 2, y, size / 2));
        }
    }

    private static Path2D star(float cx, float cy, float r) {
        Path2D p = new Path2D.Float();
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2 + i * Math.PI / 5;
            double q = i % 2 == 0 ? r : r * 0.45;
            double px = cx + Math.cos(a) * q;
            double py = cy + Math.sin(a) * q;
            if (i == 0) {
                p.moveTo(px, py);
            } else {
                p.lineTo(px, py);
            }
        }
        p.closePath();
        return p;
    }

    static void rule(Graphics2D g, float x1, float x2, float y) {
        g.setStroke(new BasicStroke(1.1f));
        g.setColor(alpha(BRASS, 0.65f));
        g.draw(new java.awt.geom.Line2D.Float(x1, y, x2, y));
    }

    public static void titleCard(Graphics2D g, int w, int h) {
        g.setPaint(new RadialGradientPaint(w / 2f, h * 0.55f, Math.max(w, h) * 0.7f, new float[] {0, 0.55f, 1},
                new Color[] {new Color(0xE9C98C), new Color(0x9A7440), new Color(0x2C1E12)}));
        g.fillRect(0, 0, w, h);
        float u = h / 1080f;
        centred(g, "Vestigo", w / 2f, h * 0.49f, font(Font.PLAIN, 148 * u), new Color(0x3A2816));
        centred(g, "a quiet afternoon with a metal detector", w / 2f, h * 0.49f + 58 * u, font(Font.ITALIC, 33 * u), new Color(0x4A351F));
        centred(g, "Walking down to the meadow\u2026", w / 2f, h * 0.86f, font(Font.PLAIN, 24 * u), new Color(0xE7CF9F));
    }
}
