package game.artefact;

import com.jme3.math.FastMath;
import com.jme3.math.Vector2f;
import game.world.Anomaly;
import game.world.Obstacles;
import game.world.Valley;
import game.world.ZoneType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.SplittableRandom;
import java.util.function.Supplier;

/**
 * Decides what the ground holds this season. The seed fixes the character of the land for good: how
 * rich each part is, where things gather and what people here kept losing. The season then decides
 * what the plough has actually turned up. Nothing is promised except one easy signal near the start.
 */
public final class BurialField {
    private static final float SPACING = 2.2f;
    /** Chance that a given treasure is in the ground at all. */
    private static final float TREASURE_CHANCE = 0.28f;
    /** Finds per 100 square metres of a hidden anomaly. */
    private static final float ANOMALY_DENSITY = 2.6f;

    private final List<BuriedArtefact> buried = new ArrayList<>();
    private final Valley valley;
    private final Obstacles obstacles;
    private final ArtefactCatalog catalog;
    /** What stays true of this land from one season to the next. */
    private final Random land;
    private final Random rnd;
    private final long seasonSeed;
    /** How often people here lost each kind of thing, compared with the usual. */
    private final Map<ArtefactDefinition, Float> leanings = new HashMap<>();

    public BurialField(Valley valley, Obstacles obstacles, ArtefactCatalog catalog, long seed, long season) {
        this.valley = valley;
        this.obstacles = obstacles;
        this.catalog = catalog;
        // Scrambled first: neighbouring seeds would otherwise open with nearly the same draws.
        this.land = new Random(new SplittableRandom(seed).nextLong());
        this.seasonSeed = new SplittableRandom(seed ^ (season + 1) * 0xD1B54A32D192ED03L).nextLong();
        this.rnd = new Random(seasonSeed);

        // A friendly first signal a few paces up the path, so the loop explains itself.
        place(catalog.byId("claudian_as"), FindSpot.MEADOW, Valley.START.x - 0.6f, Valley.START.y - 6.5f, 0.12f);

        for (ArtefactDefinition d : catalog.all()) {
            leanings.put(d, 0.15f + 2.2f * land.nextFloat() * land.nextFloat());
        }
        for (ArtefactDefinition d : catalog.all()) {
            if (d.rarity() == Rarity.TREASURE && rnd.nextFloat() < TREASURE_CHANCE) {
                List<FindSpot> spots = d.spots().stream().sorted().toList();
                FindSpot spot = spots.get(rnd.nextInt(spots.size()));
                scatter(spot, () -> candidate(spot, rnd), d);
            }
        }

        float plenty = between(0.5f, 1.15f, land) * between(0.8f, 1.2f, rnd);
        for (Anomaly.Hidden place : valley.zones().hidden()) {
            float density = ANOMALY_DENSITY * plenty * between(0.6f, 1.4f, land);
            sow(FindSpot.MEADOW, 2 + density * place.area() / 100, () -> within(place));
        }
        for (FindSpot spot : FindSpot.values()) {
            float density = usualDensity(spot) * plenty * between(0.35f, 1.65f, land);
            // A few patches where things gathered: a stall, a stile, a favourite place to sit.
            Vector2f[] patches = new Vector2f[1 + land.nextInt(3)];
            for (int i = 0; i < patches.length; i++) {
                patches[i] = candidate(spot, land);
            }
            float gathered = between(0.1f, 0.7f, land);
            sow(spot, density * area(spot) / 100, () -> rnd.nextFloat() < gathered
                    ? patches[rnd.nextInt(patches.length)].add(new Vector2f(gauss(2.6f, rnd), gauss(2.6f, rnd)))
                    : candidate(spot, rnd));
        }
    }

    /** Finds per 100 square metres in an ordinary season. */
    private static float usualDensity(FindSpot spot) {
        return switch (spot) {
            case EARTHWORK -> 0.9f;
            case OLD_WALL -> 0.95f;
            case FORD -> 1.6f;
            case BOUNDARY -> 1.35f;
            case MEADOW -> 0.28f;
        };
    }

    /** Rough extent in square metres of the ground {@code candidate} draws from. */
    private static float area(FindSpot spot) {
        return switch (spot) {
            case EARTHWORK -> 1650;
            case OLD_WALL -> 600;
            case FORD -> 330;
            case BOUNDARY -> 500;
            case MEADOW -> 3700;
        };
    }

    private static float between(float from, float to, Random rnd) {
        return from + (to - from) * rnd.nextFloat();
    }

    /** Buries about {@code expected} things: the odd fraction becomes a chance of one more. */
    private void sow(FindSpot spot, float expected, Supplier<Vector2f> where) {
        int count = (int) (expected + rnd.nextFloat());
        for (int i = 0; i < count; i++) {
            scatter(spot, where, null);
        }
    }

    /** @param what the thing to bury, or null to let the place decide */
    private void scatter(FindSpot spot, Supplier<Vector2f> where, ArtefactDefinition what) {
        for (int attempt = 0; attempt < 2000; attempt++) {
            Vector2f at = where.get();
            if (diggable(at)) {
                ZoneType zone = valley.zones().at(at.x, at.y);
                ArtefactDefinition d = what != null ? what
                        : catalog.draw(spot, k -> leanings.get(k) * ageBias(zone, k.era()), rnd);
                place(d, spot, at.x, at.y, 0.07f + 0.25f * rnd.nextFloat() * (0.5f + 0.5f * rnd.nextFloat()));
                return;
            }
        } // no room left here: this ground simply holds one thing fewer
    }

    /** Open fields are full of last century; ground that hides something leans older. */
    private static float ageBias(ZoneType zone, Era era) {
        boolean field = zone == ZoneType.OPEN_FIELD;
        return switch (era) {
            case ROMAN -> field ? 0.35f : 3;
            case MEDIEVAL -> field ? 0.8f : 1.8f;
            case POST_MEDIEVAL -> field ? 1.2f : 0.5f;
            case MODERN -> field ? 2 : 0.12f;
        };
    }

    private Vector2f within(Anomaly.Hidden place) {
        while (true) {
            float r = place.reach();
            Vector2f p = place.centre().add(new Vector2f(between(-r, r, rnd), between(-r, r, rnd)));
            if (place.contains(p.x, p.y)) {
                return p;
            }
        }
    }

    private void place(ArtefactDefinition definition, FindSpot spot, float x, float z, float depth) {
        buried.add(new BuriedArtefact(Specimen.of(definition, seasonSeed, buried.size()), spot, x, z, depth));
    }

    private Vector2f candidate(FindSpot spot, Random rnd) {
        return switch (spot) {
            case EARTHWORK -> valley.fromFort(gauss(11, rnd), 3 + gauss(8.5f, rnd));
            case OLD_WALL -> {
                Vector2f[] run = Valley.WALL[rnd.nextInt(2)];
                int s = rnd.nextInt(run.length - 1);
                Vector2f p = new Vector2f().interpolateLocal(run[s], run[s + 1], rnd.nextFloat());
                yield p.addLocal(gauss(1.5f, rnd), 1.4f + Math.abs(gauss(2.4f, rnd)));
            }
            case FORD -> {
                float z = Valley.FORD_Z + gauss(5, rnd);
                float side = rnd.nextInt(3) == 0 ? 1 : -1; // most losses are on the near bank
                yield new Vector2f(valley.streamX(z) + side * (valley.streamHalfWidth(z) + 1.6f + Math.abs(gauss(3.6f, rnd))), z);
            }
            case BOUNDARY -> {
                float x = -58 + 84 * rnd.nextFloat();
                yield new Vector2f(x, valley.southLimit(x) - 1.6f - Math.abs(gauss(3, rnd)));
            }
            case MEADOW -> new Vector2f(-55 + 80 * rnd.nextFloat(), 6 + 46 * rnd.nextFloat());
        };
    }

    private static float gauss(float spread, Random rnd) {
        return (float) FastMath.clamp((float) rnd.nextGaussian(), -2.2f, 2.2f) * spread;
    }

    private boolean diggable(Vector2f p) {
        if (Math.abs(p.x) > 80 || p.y < -78 || p.y > valley.southLimit(p.x) - 1.5f) {
            return false;
        }
        if (p.distance(Valley.BENCH) < 3) { // E means "use the bench" here, never "dig"
            return false;
        }
        if (valley.streamDistance(p.x, p.y) < valley.streamHalfWidth(p.y) + 1.4f || obstacles.blockedFromTheStart(p.x, p.y, 0.8f)) {
            return false;
        }
        for (BuriedArtefact other : buried) {
            if (p.distanceSquared(other.x, other.z) < SPACING * SPACING) {
                return false;
            }
        }
        return true;
    }

    public List<BuriedArtefact> all() {
        return buried;
    }
}
