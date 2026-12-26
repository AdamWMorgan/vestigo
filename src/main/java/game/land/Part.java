package game.land;

import com.jme3.math.FastMath;
import com.jme3.math.Vector2f;
import game.artefact.Era;
import game.artefact.Feature;
import game.world.TrenchSite;
import game.world.Valley;

import java.util.List;

/**
 * One thing somebody built or dug, lying where they left it: a band of even width along a line. A wall,
 * floor or hearth has a straight line and square ends; a ditch may bend.
 *
 * @param id      never changes for one seed, e.g. {@code Hidden 2/wall.north}
 * @param place   the anomaly it belongs to, see {@link game.world.TrenchSites#key}
 * @param depthCm how far down its top lies
 * @param line    its middle, in world x and z
 * @param half    half its width in metres
 */
public record Part(String id, String place, Feature feature, Era era, int depthCm, List<Vector2f> line, float half) {
    /** Metres between the points at which areas are measured. */
    private static final float STEP = 0.10f;

    /** Signed distance to its edge in metres; negative inside. */
    public float distance(float x, float z) {
        if (line.size() > 2) {
            return Valley.polylineDistance(line.toArray(Vector2f[]::new), x, z) - half;
        }
        TrenchSite frame = frame();
        Vector2f p = frame.toLocal(x, z);
        float qx = Math.abs(p.x) - length() / 2;
        float qz = Math.abs(p.y) - half;
        return FastMath.sqrt(FastMath.sqr(Math.max(qx, 0)) + FastMath.sqr(Math.max(qz, 0))) + Math.min(Math.max(qx, qz), 0);
    }

    public boolean covers(float x, float z) {
        return distance(x, z) <= 0;
    }

    public float length() {
        return length(line);
    }

    static float length(List<Vector2f> line) {
        float sum = 0;
        for (int i = 0; i + 1 < line.size(); i++) {
            sum += line.get(i).distance(line.get(i + 1));
        }
        return sum;
    }

    /** Its own axes, for a straight one: the middle of it, with x along the line. */
    public TrenchSite frame() {
        Vector2f a = line.get(0);
        Vector2f b = line.get(line.size() - 1);
        return new TrenchSite(place, (a.x + b.x) / 2, (a.y + b.y) / 2, FastMath.atan2(a.y - b.y, b.x - a.x));
    }

    /** Which way it runs at the point nearest to this one, as a yaw. */
    public float heading(float x, float z) {
        float nearest = Float.MAX_VALUE;
        float yaw = 0;
        for (int i = 0; i + 1 < line.size(); i++) {
            Vector2f a = line.get(i);
            Vector2f b = line.get(i + 1);
            float d = Valley.segmentDistance(a, b, x, z);
            if (d < nearest) {
                nearest = d;
                yaw = FastMath.atan2(a.y - b.y, b.x - a.x);
            }
        }
        return yaw;
    }

    /** Square metres of it inside this trench. */
    public float area(TrenchSite trench) {
        if (distance(trench.x(), trench.z()) > TrenchSite.HALF_X + TrenchSite.HALF_Z) {
            return 0;
        }
        int inside = 0;
        for (float a = -TrenchSite.HALF_X + STEP / 2; a < TrenchSite.HALF_X; a += STEP) {
            for (float b = -TrenchSite.HALF_Z + STEP / 2; b < TrenchSite.HALF_Z; b += STEP) {
                Vector2f p = trench.toWorld(a, b);
                inside += covers(p.x, p.y) ? 1 : 0;
            }
        }
        return inside * STEP * STEP;
    }

    /** Length and width in metres of what these trenches show of it, measured along the given axes. */
    public Vector2f extent(List<TrenchSite> trenches, TrenchSite axes) {
        Vector2f least = new Vector2f(Float.MAX_VALUE, Float.MAX_VALUE);
        Vector2f most = new Vector2f(-Float.MAX_VALUE, -Float.MAX_VALUE);
        for (TrenchSite trench : trenches) {
            for (float a = -TrenchSite.HALF_X; a <= TrenchSite.HALF_X; a += STEP / 2) {
                for (float b = -TrenchSite.HALF_Z; b <= TrenchSite.HALF_Z; b += STEP / 2) {
                    Vector2f p = trench.toWorld(a, b);
                    if (covers(p.x, p.y)) {
                        Vector2f at = axes.toLocal(p.x, p.y);
                        least.set(Math.min(least.x, at.x), Math.min(least.y, at.y));
                        most.set(Math.max(most.x, at.x), Math.max(most.y, at.y));
                    }
                }
            }
        }
        return most.x < least.x ? new Vector2f() : most.subtractLocal(least);
    }

    /** How much of the whole of it these trenches show, 0 to 1. For the record only: the player is never told. */
    public float share(List<TrenchSite> trenches) {
        int all = 0;
        int seen = 0;
        for (int i = 0; i + 1 < line.size(); i++) {
            Vector2f a = line.get(i);
            Vector2f b = line.get(i + 1);
            TrenchSite axes = new TrenchSite(place, a.x, a.y, FastMath.atan2(a.y - b.y, b.x - a.x));
            float length = a.distance(b);
            for (float s = STEP / 2; s < length; s += STEP) {
                for (float t = -half + STEP / 2; t < half; t += STEP) {
                    Vector2f p = axes.toWorld(s, t);
                    all++;
                    seen += trenches.stream().anyMatch(site -> site.distance(p.x, p.y) <= 0) ? 1 : 0;
                }
            }
        }
        return seen / (float) Math.max(1, all);
    }
}
