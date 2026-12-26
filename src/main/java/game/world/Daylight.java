package game.world;

import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;

/** The one golden hour everything is lit by, and the longer one at the end of somebody's time here. */
public final class Daylight {
    /** Unit vector towards the low western sun. */
    public static final Vector3f SUN_DIR = new Vector3f(-0.80f, 0.40f, -0.36f).normalizeLocal();
    public static final ColorRGBA SUN = new ColorRGBA(2.35f, 1.72f, 0.98f, 1);
    public static final ColorRGBA SKY_AMBIENT = new ColorRGBA(0.50f, 0.62f, 0.78f, 1);
    public static final ColorRGBA GROUND_AMBIENT = new ColorRGBA(0.34f, 0.29f, 0.18f, 1);

    /** The last season: a lower sun over the same meadow. */
    static final Vector3f EVENING_DIR = new Vector3f(-0.85f, 0.185f, -0.39f).normalizeLocal();
    static final ColorRGBA EVENING_SUN = new ColorRGBA(2.62f, 1.55f, 0.66f, 1);
    static final ColorRGBA EVENING_SKY = new ColorRGBA(0.47f, 0.54f, 0.72f, 1);
    static final ColorRGBA EVENING_GROUND = new ColorRGBA(0.35f, 0.27f, 0.17f, 1);

    private Daylight() {
    }

    public static Material light(Material m) {
        m.setVector3("SunDir", SUN_DIR);
        m.setColor("SunColor", SUN);
        m.setColor("SkyAmbient", SKY_AMBIENT);
        m.setColor("GroundAmbient", GROUND_AMBIENT);
        return m;
    }
}
