package game.world;

import com.jme3.math.ColorRGBA;

/** An sRGB colour, so tints are mixed the way a painter reads them off a palette. */
public record Tint(float r, float g, float b) {

    public static Tint hex(int rgb) {
        return new Tint(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f);
    }

    public Tint mix(Tint o, float t) {
        return new Tint(r + (o.r - r) * t, g + (o.g - g) * t, b + (o.b - b) * t);
    }

    public Tint scale(float s) {
        return new Tint(r * s, g * s, b * s);
    }

    /** Converts to the linear space jME shaders work in. */
    public ColorRGBA linear() {
        return new ColorRGBA().setAsSrgb(r, g, b, 1f);
    }

    public static ColorRGBA linear(int rgb) {
        return hex(rgb).linear();
    }
}
