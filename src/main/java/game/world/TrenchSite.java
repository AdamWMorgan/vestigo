package game.world;

import com.jme3.math.FastMath;
import com.jme3.math.Vector2f;

/**
 * Where a trench goes: a turned rectangle of turf.
 *
 * @param name  no other trench in this land has the same one
 * @param yaw   the long side runs along +x turned by this
 * @param halfX half the length in metres
 * @param halfZ half the width in metres, never more than the length
 */
public record TrenchSite(String name, float x, float z, float yaw, float halfX, float halfZ) {
    /** Bare axes with no size of their own, for measuring other things against. */
    public TrenchSite(String name, float x, float z, float yaw) {
        this(name, x, z, yaw, 0, 0);
    }

    /** A rectangle drawn any way round, turned about if need be so that its long side comes first. */
    public static TrenchSite drawn(String name, float x, float z, float yaw, float sizeX, float sizeZ) {
        return sizeX >= sizeZ ? new TrenchSite(name, x, z, yaw, sizeX / 2, sizeZ / 2)
                : new TrenchSite(name, x, z, yaw + FastMath.HALF_PI, sizeZ / 2, sizeX / 2);
    }

    public TrenchSite named(String other) {
        return new TrenchSite(other, x, z, yaw, halfX, halfZ);
    }

    /** Square metres. */
    public float area() {
        return 4 * halfX * halfZ;
    }

    /** Signed distance to the edge in metres; negative inside. */
    public float distance(float wx, float wz) {
        Vector2f p = toLocal(wx, wz);
        return Valley.roundedBox(p.x, p.y, halfX, halfZ, 0);
    }

    /** Metres of turf between this trench and another; negative where they overlap. */
    public float gap(TrenchSite other) {
        return Math.min(nearest(other), other.nearest(this));
    }

    private float nearest(TrenchSite other) {
        float nearest = distance(other.x, other.z);
        int steps = 24;
        for (int i = 0; i < steps; i++) {
            float t = 2f * i / steps - 1;
            for (int side = -1; side <= 1; side += 2) {
                Vector2f a = other.toWorld(side * t * other.halfX, side * other.halfZ);
                Vector2f b = other.toWorld(side * other.halfX, -side * t * other.halfZ);
                nearest = Math.min(nearest, Math.min(distance(a.x, a.y), distance(b.x, b.y)));
            }
        }
        return nearest;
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
