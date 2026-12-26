package game.world;

import com.jme3.math.FastMath;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** Round trunks, capsule-shaped walls and open trenches that gently slide the player aside. */
public final class Obstacles {
    private record Post(float x, float z, float r) {
    }

    private record Bar(Vector2f a, Vector2f b, float r) {
    }

    /** How near the edge of a trench a boot may come. */
    private static final float BRINK = 0.2f;

    private final List<TrenchSite> trenches = new ArrayList<>();
    private final List<Post> posts = new ArrayList<>();
    private final List<Bar> bars = new ArrayList<>();
    /** How many of the posts and bars have always been there. Whatever comes after them is of this season. */
    private int firstPosts;
    private int firstBars;

    /** Everything so far stands for good. */
    void settle() {
        firstPosts = posts.size();
        firstBars = bars.size();
    }

    /** Takes away whatever has come since then, for the next season to put up its own. */
    void clearNew() {
        posts.subList(firstPosts, posts.size()).clear();
        bars.subList(firstBars, bars.size()).clear();
    }

    void post(float x, float z, float r) {
        posts.add(new Post(x, z, r));
    }

    void bar(Vector2f a, Vector2f b, float r) {
        bars.add(new Bar(a, b, r));
    }

    void trench(TrenchSite site) {
        trenches.add(site);
    }

    void fill(TrenchSite site) {
        trenches.remove(site);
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
        for (TrenchSite t : trenches) {
            Vector2f p = t.toLocal(feet.x, feet.z);
            float overX = t.halfX() + BRINK - Math.abs(p.x);
            float overZ = t.halfZ() + BRINK - Math.abs(p.y);
            if (overX > 0 && overZ > 0) {
                Vector2f out = overX < overZ ? t.toWorld(p.x + Math.copySign(overX, p.x), p.y)
                        : t.toWorld(p.x, p.y + Math.copySign(overZ, p.y));
                feet.x = out.x;
                feet.z = out.y;
            }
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

    /** True when something solid lies within margin of this spot. Trenches come and go, so they don't count. */
    public boolean blocks(float x, float z, float margin) {
        return blocks(posts, bars, x, z, margin);
    }

    /**
     * The same, but only for what has always stood there. Whatever is buried goes by this: if it minded a new
     * tree, everything else in the ground would move over as well.
     */
    public boolean blockedFromTheStart(float x, float z, float margin) {
        return blocks(posts.subList(0, firstPosts), bars.subList(0, firstBars), x, z, margin);
    }

    private static boolean blocks(List<Post> posts, List<Bar> bars, float x, float z, float margin) {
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
