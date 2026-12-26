package game.artefact;

import com.jme3.math.FastMath;
import com.jme3.math.Vector2f;
import game.world.Obstacles;
import game.world.Valley;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Scatters the season's forty finds where history would have dropped them. */
public final class BurialField {
    public static final int TOTAL = 40;
    private static final float SPACING = 2.2f;

    private final List<BuriedArtefact> buried = new ArrayList<>();
    private final Valley valley;
    private final Obstacles obstacles;
    private final Random rnd;
    private final long seed;

    public BurialField(Valley valley, Obstacles obstacles, ArtefactCatalog catalog, long seed) {
        this.valley = valley;
        this.obstacles = obstacles;
        this.rnd = new Random(seed);
        this.seed = seed;

        // A friendly first signal a few paces up the path, so the loop explains itself.
        place(catalog.byId("claudian_as"), FindSpot.MEADOW, Valley.START.x - 0.6f, Valley.START.y - 6.5f, 0.12f);

        // One great prize by the old crossing, and a prouder one inside the earthwork.
        scatter(catalog.byId(rnd.nextBoolean() ? "aureus" : "intaglio_ring"), FindSpot.FORD);
        scatter(catalog.byId("eagle_mount"), FindSpot.EARTHWORK);
        scatter(catalog.byId("denarius"), FindSpot.EARTHWORK);

        fill(catalog, FindSpot.EARTHWORK, 13);
        fill(catalog, FindSpot.OLD_WALL, 6);
        fill(catalog, FindSpot.FORD, 5);
        fill(catalog, FindSpot.BOUNDARY, 7);
        fill(catalog, FindSpot.MEADOW, TOTAL - buried.size());
    }

    private void fill(ArtefactCatalog catalog, FindSpot spot, int count) {
        for (int i = 0; i < count; i++) {
            scatter(catalog.draw(spot, rnd), spot);
        }
    }

    private void scatter(ArtefactDefinition definition, FindSpot spot) {
        Vector2f at = candidate(spot);
        for (int attempt = 0; attempt < 4000 && !diggable(at); attempt++) {
            at = candidate(spot);
        }
        place(definition, spot, at.x, at.y, 0.07f + 0.25f * rnd.nextFloat() * (0.5f + 0.5f * rnd.nextFloat()));
    }

    private void place(ArtefactDefinition definition, FindSpot spot, float x, float z, float depth) {
        buried.add(new BuriedArtefact(Specimen.of(definition, seed, buried.size()), spot, x, z, depth));
    }

    private Vector2f candidate(FindSpot spot) {
        return switch (spot) {
            case EARTHWORK -> valley.fromFort(gauss(11), 3 + gauss(8.5f));
            case OLD_WALL -> {
                Vector2f[] run = Valley.WALL[rnd.nextInt(2)];
                int s = rnd.nextInt(run.length - 1);
                Vector2f p = new Vector2f().interpolateLocal(run[s], run[s + 1], rnd.nextFloat());
                yield p.addLocal(gauss(1.5f), 1.4f + Math.abs(gauss(2.4f)));
            }
            case FORD -> {
                float z = Valley.FORD_Z + gauss(5);
                float side = rnd.nextInt(3) == 0 ? 1 : -1; // most losses are on the near bank
                yield new Vector2f(valley.streamX(z) + side * (valley.streamHalfWidth(z) + 1.6f + Math.abs(gauss(3.6f))), z);
            }
            case BOUNDARY -> {
                float x = -58 + 84 * rnd.nextFloat();
                yield new Vector2f(x, valley.southLimit(x) - 1.6f - Math.abs(gauss(3)));
            }
            case MEADOW -> new Vector2f(-55 + 80 * rnd.nextFloat(), 6 + 46 * rnd.nextFloat());
        };
    }

    private float gauss(float spread) {
        return (float) FastMath.clamp((float) rnd.nextGaussian(), -2.2f, 2.2f) * spread;
    }

    private boolean diggable(Vector2f p) {
        if (Math.abs(p.x) > 80 || p.y < -78 || p.y > valley.southLimit(p.x) - 1.5f) {
            return false;
        }
        if (p.distance(Valley.BENCH) < 3) { // E means "use the bench" here, never "dig"
            return false;
        }
        if (valley.streamDistance(p.x, p.y) < valley.streamHalfWidth(p.y) + 1.4f || obstacles.blocks(p.x, p.y, 0.8f)) {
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
