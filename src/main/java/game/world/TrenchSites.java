package game.world;

import com.jme3.math.FastMath;
import com.jme3.math.Vector2f;

import java.util.HashMap;
import java.util.Map;
import java.util.SplittableRandom;

/** The one spot in each anomaly where a trench would go. Fixed by the seed, like the anomalies themselves. */
public final class TrenchSites {
    private static final int GOOD_ENOUGH = 30;
    private static final int ATTEMPTS = 40000;
    /** Most the turf may rise across a trench, in metres; relaxed only where nothing flatter exists. */
    private static final float[] STEEPEST = {0.5f, 0.7f, 0.95f};
    /** The way through the old field wall stays open. */
    private static final Vector2f WALL_GAP = new Vector2f(-17.75f, -47.75f);

    private final Valley valley;
    private final Heightfield ground;
    private final Obstacles obstacles;
    private final Map<Anomaly, TrenchSite> sites = new HashMap<>();

    /** Call once everything solid stands in the valley. */
    public TrenchSites(Valley valley, Heightfield ground, Obstacles obstacles, long seed) {
        this.valley = valley;
        this.ground = ground;
        this.obstacles = obstacles;
        for (Anomaly a : valley.zones().all()) {
            String key = key(valley.zones(), a);
            for (int leniency = 0; leniency < STEEPEST.length && !sites.containsKey(a); leniency++) {
                TrenchSite best = choose(a, key, new SplittableRandom(seed ^ key.hashCode() * 0x9E3779B97F4A7C15L), leniency);
                if (best != null) {
                    sites.put(a, best);
                }
            }
        }
    }

    /** Stays the same for one seed. Names alone will not do: a valley can have two lost farmsteads. */
    public static String key(SurveyZones zones, Anomaly a) {
        int n = zones.hidden().indexOf(a);
        return n < 0 ? a.name() : "Hidden " + (n + 1);
    }

    /** Null if the whole place is too steep, wet or cluttered. */
    public TrenchSite of(Anomaly a) {
        return sites.get(a);
    }

    /** Of a handful of workable spots, the one lying most fully inside. */
    private TrenchSite choose(Anomaly a, String key, SplittableRandom rnd, int leniency) {
        TrenchSite best = null;
        float most = 0;
        int found = 0;
        for (int i = 0; i < ATTEMPTS && found < GOOD_ENOUGH; i++) {
            float x = between(rnd, -80, 80);
            float z = between(rnd, -78, 57);
            if (a instanceof Anomaly.Hidden h) {
                x = h.centre().x + between(rnd, -h.reach(), h.reach());
                z = h.centre().y + between(rnd, -h.reach(), h.reach());
            }
            float jitter = between(rnd, -0.05f, 0.05f);
            if (!a.contains(x, z)) {
                continue;
            }
            // The long side follows the edge of whatever is down there, as the wall and ditch leave no room across.
            float e = 0.4f;
            float gx = a.distance(x + e, z) - a.distance(x - e, z);
            float gz = a.distance(x, z + e) - a.distance(x, z - e);
            TrenchSite site = new TrenchSite(key, x, z, FastMath.atan2(gx, gz) + jitter);
            if (isWorkable(site, leniency)) {
                found++;
                float inside = 0;
                for (int k = 0; k < 9; k++) {
                    Vector2f p = site.toWorld((k % 3 - 1) * TrenchSite.HALF_X, (k / 3 - 1) * TrenchSite.HALF_Z);
                    inside += a.contains(p.x, p.y) ? 1 : 0;
                }
                if (inside > most) {
                    most = inside;
                    best = site;
                }
            }
        }
        return best;
    }

    private static float between(SplittableRandom rnd, float from, float to) {
        return from + (to - from) * (float) rnd.nextDouble();
    }

    private boolean isWorkable(TrenchSite site, int leniency) {
        if (site.distance(Valley.BENCH.x, Valley.BENCH.y) < 3.5f || site.distance(Valley.START.x, Valley.START.y) < 4
                || site.distance(WALL_GAP.x, WALL_GAP.y) < 2.5f) {
            return false;
        }
        for (float[] tree : PropBuilder.TREES) {
            if (site.distance(tree[0], tree[1]) < 1.8f) { // roots
                return false;
            }
        }
        for (TrenchSite other : sites.values()) {
            if (Math.hypot(other.x() - site.x(), other.z() - site.z()) < 7) {
                return false;
            }
        }
        float low = Float.MAX_VALUE;
        float high = -Float.MAX_VALUE;
        for (int i = 0; i <= 4; i++) {
            for (int j = 0; j <= 4; j++) {
                Vector2f p = site.toWorld((i / 2f - 1) * TrenchSite.HALF_X, (j / 2f - 1) * TrenchSite.HALF_Z);
                float y = ground.height(p.x, p.y);
                low = Math.min(low, y);
                high = Math.max(high, y);
                if (high - low > STEEPEST[leniency] || Math.abs(p.x) > 80 || p.y < -78 || p.y > valley.southLimit(p.x) - 1.5f
                        || obstacles.blocks(p.x, p.y, 0.56f) // enough to walk between a trench and a wall
                        || valley.streamDistance(p.x, p.y) < valley.streamHalfWidth(p.y) + 1.6f
                        || leniency == 0 && valley.trackDistance(p.x, p.y) < 1) {
                    return false;
                }
            }
        }
        return true;
    }
}
