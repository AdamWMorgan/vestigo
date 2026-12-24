package game.world;

import com.jme3.math.FastMath;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** Round trunks and capsule-shaped walls that gently slide the player aside. */
public final class Obstacles {
    private record Post(float x, float z, float r) {
    }

    private record Bar(Vector2f a, Vector2f b, float r) {
    }

    private final List<Post> posts = new ArrayList<>();
    private final List<Bar> bars = new ArrayList<>();

    void post(float x, float z, float r) {
        posts.add(new Post(x, z, r));
    }

    void bar(Vector2f a, Vector2f b, float r) {
        bars.add(new Bar(a, b, r));
    }

    /** Pushes feet (radius body) out of anything solid, in place. */
    public void resolve(Vector3f feet, float body) {
        for (Post p : posts) {
            push(feet, p.x, p.z, p.r + body);
        }
        for (Bar b : bars) {
            float dx = b.b.x - b.a.x;
            float dz = b.b.y - b.a.y;
            float t = FastMath.clamp(((feet.x - b.a.x) * dx + (feet.z - b.a.y) * dz) / (dx * dx + dz * dz), 0, 1);
            push(feet, b.a.x + dx * t, b.a.y + dz * t, b.r + body);
        }
    }

    private static void push(Vector3f feet, float x, float z, float r) {
        float dx = feet.x - x;
        float dz = feet.z - z;
        float d2 = dx * dx + dz * dz;
        if (d2 < r * r && d2 > 1e-6f) {
            float k = r / FastMath.sqrt(d2);
            feet.x = x + dx * k;
            feet.z = z + dz * k;
        }
    }

    /** True when something solid lies within margin of this spot. */
    public boolean blocks(float x, float z, float margin) {
        for (Post p : posts) {
            if (FastMath.sqr(p.x - x) + FastMath.sqr(p.z - z) < FastMath.sqr(p.r + margin)) {
                return true;
            }
        }
        for (Bar b : bars) {
            if (Valley.segmentDistance(b.a, b.b, x, z) < b.r + margin) {
                return true;
            }
        }
        return false;
    }
}
