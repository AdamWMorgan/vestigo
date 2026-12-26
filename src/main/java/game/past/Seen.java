package game.past;

import com.jme3.math.FastMath;
import com.jme3.math.Vector2f;
import game.land.Part;
import game.world.TrenchSite;

import java.util.ArrayList;
import java.util.List;

/**
 * The stretches of one buried thing that trenches have laid bare, in metres along its line. Everything in
 * the vision is measured out from these, so nothing can stand where nobody has looked.
 */
final class Seen {
    private static final float STEP = 0.1f;
    /** Nobody needs to see more than this many metres of something to know what it was, however far it goes on. */
    private static final float ENOUGH = 40;
    /** Trenches must keep half a metre of turf between them; a baulk this wide does not break a wall. */
    private static final float BAULK = 0.9f;

    /** @param from {@code -inf} if this end is the real end of the thing, like {@code +inf} for {@code to} */
    record Stretch(float from, float to) {
        boolean covers(float s) {
            return s >= from && s <= to;
        }
    }

    final Part part;
    final float length;
    /** How firmly it stands, 0 to 1: a little for a glimpse of it, all of it well before the last corner is dug. */
    final float solid;
    final List<Stretch> stretches = new ArrayList<>();
    private final List<TrenchSite> trenches;

    Seen(Part part, float share, List<TrenchSite> trenches) {
        this.part = part;
        this.trenches = trenches;
        this.length = part.length();
        float t = FastMath.clamp((share * Math.max(1, length / ENOUGH) - 0.04f) / 0.56f, 0, 1);
        this.solid = 0.16f + 0.84f * t * t * (3 - 2 * t);
        int steps = Math.max(1, Math.round(length / STEP));
        float from = -1;
        float last = -1;
        for (int i = 0; i <= steps; i++) {
            float s = length * i / steps;
            if (!isBare(s)) {
                continue;
            }
            if (from < 0) {
                from = s;
            } else if (s - last > BAULK) {
                add(from, last);
                from = s;
            }
            last = s;
        }
        if (from >= 0) {
            add(from, last);
        }
    }

    private void add(float from, float to) {
        if (to - from > STEP / 2) {
            stretches.add(new Stretch(from < 2 * STEP ? Float.NEGATIVE_INFINITY : from, to > length - 2 * STEP ? Float.POSITIVE_INFINITY : to));
        }
    }

    /** Whether a trench shows any of its width here. */
    private boolean isBare(float s) {
        Vector2f p = at(s);
        float yaw = heading(s);
        float w = part.half() * 0.8f;
        for (int side = -1; side <= 1; side++) {
            if (isBare(p.x + side * w * FastMath.sin(yaw), p.y + side * w * FastMath.cos(yaw))) {
                return true;
            }
        }
        return false;
    }

    /** Whether a trench has been dug here. */
    boolean isBare(float x, float z) {
        for (TrenchSite t : trenches) {
            if (t.distance(x, z) <= 0) {
                return true;
            }
        }
        return false;
    }

    /** The stretch that reaches into these metres of it, or null. */
    Stretch within(float from, float to) {
        for (Stretch s : stretches) {
            if (Math.min(to, s.to) - Math.max(from, s.from) > 0.05f) {
                return s;
            }
        }
        return null;
    }

    boolean covers(float s) {
        return stretches.stream().anyMatch(t -> t.covers(s));
    }

    Vector2f at(float s) {
        List<Vector2f> line = part.line();
        float left = s;
        for (int i = 0; i + 1 < line.size(); i++) {
            float length = line.get(i).distance(line.get(i + 1));
            if (left <= length || i + 2 == line.size()) {
                return new Vector2f().interpolateLocal(line.get(i), line.get(i + 1), Math.min(1, left / length));
            }
            left -= length;
        }
        return line.get(0);
    }

    private float heading(float s) {
        Vector2f a = at(Math.max(0, s - 0.05f));
        Vector2f b = at(Math.min(length, s + 0.05f));
        return FastMath.atan2(a.y - b.y, b.x - a.x);
    }
}
