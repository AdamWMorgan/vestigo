package game.world;

import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector4f;

import java.util.List;

/** The soft ring of light under the detector coil, painted by the ground's own shader so it hugs every bump. */
public final class CoilGlow {
    private final List<Material> grounds;

    CoilGlow(Material... grounds) {
        this.grounds = List.of(grounds);
        set(0, 0, 1, 0, ColorRGBA.Black);
    }

    /** @param intensity 0 = off, 1 = right over a strong target */
    public void set(float x, float z, float radius, float intensity, ColorRGBA tint) {
        Vector4f ring = new Vector4f(x, z, radius, intensity);
        for (Material m : grounds) {
            m.setVector4("Glow", ring);
            m.setColor("GlowTint", tint);
        }
    }
}
