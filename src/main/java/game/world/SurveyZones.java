package game.world;

import com.jme3.math.FastMath;
import com.jme3.math.Vector2f;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.stream.Stream;

/**
 * Which ground is open field and which hides something. The known anomalies are the valley's own
 * earthworks and are the same everywhere; one to three more depend on the seed.
 */
public final class SurveyZones {
    private static final int MOST_HIDDEN = 3;

    private final List<Anomaly> known;
    private final List<Anomaly.Hidden> hidden = new ArrayList<>();

    /** Reads only plan distances from the valley, never its heights: those already include our traces. */
    SurveyZones(Valley valley, long seed) {
        known = List.of(
                new Anomaly.Known("Gate road", (x, z) -> {
                    Vector2f p = valley.toFort(x, z);
                    return Math.max(Math.abs(p.x - 1) - 2.4f, Math.max(2 - p.y, valley.fortDistance(x, z) - 5.5f));
                }),
                new Anomaly.Known("Barrack footings", (x, z) -> valley.barrackDistance(x, z) - 1.2f),
                new Anomaly.Known("Earthwork ditch", (x, z) -> Math.abs(valley.fortDistance(x, z) - 4.1f) - 2.2f),
                new Anomaly.Known("Old field wall", (x, z) -> valley.wallDistance(x, z) - 2.6f));

        SplittableRandom rnd = new SplittableRandom(seed ^ 0x3C6EF372FE94F82BL);
        int count = 1 + rnd.nextInt(MOST_HIDDEN);
        Anomaly.Kind[] kinds = Anomaly.Kind.values();
        while (hidden.size() < count) {
            // Settle on the kind first, or the small ones would win just by fitting in more places.
            Anomaly.Kind kind = kinds[rnd.nextInt(kinds.length)];
            for (int attempt = 0; attempt < 2000; attempt++) {
                Anomaly.Hidden place = invent(kind, rnd);
                if (isOpenGround(valley, place)) {
                    hidden.add(place);
                    break;
                }
            }
        }
    }

    private static Anomaly.Hidden invent(Anomaly.Kind kind, SplittableRandom rnd) {
        float half = between(rnd, kind.minLength, kind.maxLength);
        return new Anomaly.Hidden(kind, new Vector2f(between(rnd, -74, 74), between(rnd, -38, 52)),
                between(rnd, 0, FastMath.PI), half, half * between(rnd, kind.minSlim, kind.maxSlim));
    }

    private static float between(SplittableRandom rnd, float from, float to) {
        return from + (to - from) * (float) rnd.nextDouble();
    }

    /** Clear of everything the valley already has, so a trace in the grass is a real clue. */
    private boolean isOpenGround(Valley valley, Anomaly.Hidden place) {
        float x = place.centre().x;
        float z = place.centre().y;
        float r = place.reach();
        return valley.streamDistance(x, z) > r + valley.streamHalfWidth(z) + 3
                && valley.fortDistance(x, z) > r + 8
                && valley.wallDistance(x, z) > r + 4
                && valley.trackDistance(x, z) > r + 2
                && valley.southLimit(x) - z > r + 3
                && place.centre().distance(Valley.START) > r + 10
                && place.centre().distance(Valley.BENCH) > r + 5
                && hidden.stream().allMatch(h -> h.centre().distance(place.centre()) > r + h.reach() + 8);
    }

    public ZoneType at(float x, float z) {
        return anomalyAt(x, z) == null ? ZoneType.OPEN_FIELD : ZoneType.SURVEY_ANOMALY;
    }

    /** The anomaly this spot lies deepest inside, or null in open field. */
    public Anomaly anomalyAt(float x, float z) {
        Anomaly best = null;
        float deepest = 0;
        for (Anomaly a : all()) {
            float d = a.distance(x, z);
            if (d <= deepest) {
                deepest = d;
                best = a;
            }
        }
        return best;
    }

    public List<Anomaly> all() {
        return Stream.concat(known.stream(), hidden.stream()).toList();
    }

    public List<Anomaly> known() {
        return known;
    }

    public List<Anomaly.Hidden> hidden() {
        return List.copyOf(hidden);
    }

    /** Faint surface sign of the hidden places: above 0 over stone, below 0 over a silted ditch. */
    float trace(float x, float z) {
        float sum = 0;
        for (Anomaly.Hidden h : hidden) {
            sum += h.trace(x, z);
        }
        return sum;
    }
}
