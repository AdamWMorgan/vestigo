package game.world;

import com.jme3.math.FastMath;
import com.jme3.math.Vector2f;

/**
 * Where a trench goes: a turned rectangle of turf.
 *
 * @param anomaly which anomaly it cuts into, see {@link TrenchSites#key}
 * @param yaw     the long side runs along +x turned by this
 */
public record TrenchSite(String anomaly, float x, float z, float yaw) {
    public static final float HALF_X = 2;
    public static final float HALF_Z = 1.5f;

    /** Signed distance to the edge in metres; negative inside. */
    public float distance(float wx, float wz) {
        Vector2f p = toLocal(wx, wz);
        return Valley.roundedBox(p.x, p.y, HALF_X, HALF_Z, 0);
    }

    /** x runs along the trench, y across it. */
    public Vector2f toLocal(float wx, float wz) {
        float dx = wx - x;
        float dz = wz - z;
        float c = FastMath.cos(yaw);
        float s = FastMath.sin(yaw);
        return new Vector2f(dx * c - dz * s, dx * s + dz * c);
    }

    public Vector2f toWorld(float along, float across) {
        float c = FastMath.cos(yaw);
        float s = FastMath.sin(yaw);
        return new Vector2f(x + along * c + across * s, z - along * s + across * c);
    }
}
