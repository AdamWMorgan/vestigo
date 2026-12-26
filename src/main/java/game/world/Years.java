package game.world;

import com.jme3.math.FastMath;
import com.jme3.math.Vector2f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.SplittableRandom;

import static game.world.Noise.fbm;
import static game.world.Noise.smooth;

/**
 * What the years have done to the valley by this season: the trees, the wall, the gate, the hedge and the bench.
 * All of it follows from the seed and the season, so it is the same after every visit and is never saved. In the
 * first season nothing has changed yet.
 *
 * <p>New things only ever stand where nobody could dig in the first place: in the spot of an older tree, in the
 * middle of a bush, or outside the farm. So whatever lies buried, and whatever anyone has dug, pegged out or
 * left behind, stays within reach.
 */
public final class Years {
    // --- trees, in seasons ----------------------------------------------------------------------
    /** When the first old tree comes down, how long until the next one, and how much of that is luck. */
    private static final int FIRST_FALL = 4;
    private static final int BETWEEN_FALLS = 5;
    private static final int LUCK = 3;
    /** A tree that has fallen clear of the field is left to lie for so long. Any other is sawn up straight away. */
    private static final int LEFT_LYING = 3;
    /** Until a new one shoots from the stump, and from then until it is full-grown. */
    private static final int BARE_STUMP = 3;
    private static final int GROWING = 16;
    /** One more sapling every so often, along the edges and up through the bushes. */
    private static final int BETWEEN_SAPLINGS = 2;
    private static final int MOST_AT_EDGES = 12;
    private static final int MOST_IN_BUSHES = 7;
    /** How much the trees that were there from the start still put on, in the end. */
    private static final float STILL_GROWING = 0.10f;

    // --- everything else, in seasons --------------------------------------------------------------
    private static final int FIRST_GATE = 6;
    private static final int GATE_LASTS = 13;
    private static final int FIRST_MEND = 4;
    private static final int BETWEEN_MENDS = 5;
    /** Most the top of the wall can sink, in courses, and how long half of that takes. */
    private static final float WALL_SINKS = 2.6f;
    private static final float WALL_HALF_LIFE = 14;

    /** What has become of a tree. */
    public enum Stage {
        /** Full-grown, or growing: see {@link Tree#size}. */
        ALIVE,
        /** Its last season on its feet, without a leaf. */
        DEAD,
        /** Down, and nobody minds it there. */
        LYING,
        /** Down, sawn into rounds and stacked by its stump. */
        SAWN,
        STUMP
    }

    /**
     * @param kind  which of the grown shapes it has
     * @param scale how large it is when full-grown
     * @param size  how much of that it has reached, 0 to 1
     * @param yaw   which way it is turned, or fell
     * @param since seasons since it came down, or shot up
     * @param first whether it was here from the start, or stands where one was
     */
    public record Tree(float x, float z, int kind, float scale, float size, float yaw, Stage stage, int since, boolean first) {
        /** How near a trench may come: roots reach as far as branches. */
        float roots() {
            return stage == Stage.ALIVE || stage == Stage.DEAD ? 1.8f * Math.max(0.4f, size) : 0;
        }
    }

    /**
     * @param make  0 for the gate that was always there, then whatever replaced it
     * @param age   seasons since it was hung
     * @param tired whether it is about to be replaced
     */
    record Gate(int make, int age, boolean tired) {
    }

    /**
     * How old each part of the bench is, in seasons.
     *
     * @param age     of whatever has never been replaced
     * @param planks  of the table top
     * @param legs    in the order they are made
     * @param patches on the canvas, the oldest first
     */
    record Bench(int age, int[] planks, int[] legs, List<Integer> patches) {
    }

    private final Valley valley;
    private final long seed;
    private final long season;
    private final List<Tree> trees = new ArrayList<>();

    /** @param bushes x, z and size of every bush in the meadow, always the same ones */
    Years(Valley valley, List<float[]> bushes, long seed, long season) {
        this.valley = valley;
        this.seed = seed;
        this.season = season;
        old();
        List<Vector2f> taken = new ArrayList<>();
        for (float[] t : PropBuilder.TREES) {
            taken.add(new Vector2f(t[0], t[1]));
        }
        edges(taken);
        thickets(bushes, taken);
    }

    private SplittableRandom dice(int salt) {
        return new SplittableRandom(seed * 0x9E3779B97F4A7C15L + salt);
    }

    private int luck(long n, int salt, int most) {
        return new SplittableRandom(seed * 0x9E3779B97F4A7C15L + salt * 7919L + n * 104729).nextInt(most);
    }

    /** From 0 in the first season towards 1, half of the way there after so many. */
    private float gone(float half) {
        return 1 - FastMath.pow(2, -Math.max(0, season - 1) / half);
    }

    public long season() {
        return season;
    }

    // --- trees -------------------------------------------------------------------------------------

    /** Every tree in the farm's own field, and those shooting up around it. */
    public List<Tree> trees() {
        return Collections.unmodifiableList(trees);
    }

    /** One after another the old trees come down, and new ones shoot from their stumps. When all have, the first is old again. */
    private void old() {
        int n = PropBuilder.TREES.length;
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            order.add(i);
        }
        Collections.shuffle(order, new Random(seed ^ 0x7EE5));
        bringForward(order);
        Random turns = new Random(seed ^ 0xFA11);
        for (int i = 0; i < n; i++) {
            float[] t = PropBuilder.TREES[i];
            float way = turns.nextFloat() * FastMath.TWO_PI;
            long fell = lastFall(order.indexOf(i), n);
            if (fell == 0) {
                trees.add(new Tree(t[0], t[1], i, t[2], 1 + STILL_GROWING * gone(20), 0, Stage.ALIVE, 0, true));
                continue;
            }
            int since = (int) (season - fell);
            Float clear = since >= 0 && since < LEFT_LYING ? clearFall(t[0], t[1], way) : null;
            Stage stage = since < 0 ? Stage.DEAD : since >= BARE_STUMP ? Stage.ALIVE
                    : clear != null ? Stage.LYING : since < 2 ? Stage.SAWN : Stage.STUMP;
            float size = stage == Stage.ALIVE ? grown(since - BARE_STUMP) : 1;
            trees.add(new Tree(t[0], t[1], i, t[2], size, clear != null ? clear : way, stage, since, true));
        }
    }

    /** One with room to fall is among the first to go, so that everybody sees a tree lying in the grass one day. */
    private void bringForward(List<Integer> order) {
        for (int i = 0; i < PropBuilder.TREES.length; i++) {
            if (clearFall(PropBuilder.TREES[i][0], PropBuilder.TREES[i][1], 0) != null) {
                order.remove((Integer) i);
                order.add(luck(0, 5, 2), i);
                return;
            }
        }
    }

    /** The season in which this tree last came down, or is about to, or 0 if it never has. */
    private long lastFall(int turn, int trees) {
        long round = Math.max(0, (season - FIRST_FALL) / BETWEEN_FALLS / trees + 1);
        for (long r = round; r >= Math.max(0, round - 2); r--) {
            long n = turn + r * trees;
            long fall = FIRST_FALL + n * BETWEEN_FALLS + luck(n, 3, LUCK);
            if (fall - 1 <= season) {
                return fall;
            }
        }
        return 0;
    }

    private static float grown(int seasons) {
        return Math.min(1, 0.12f + 0.88f * seasons / GROWING);
    }

    /** A way for a whole tree to lie where nobody may dig or needs to walk, as a yaw, or null. */
    private Float clearFall(float x, float z, float first) {
        for (int k = 0; k < 24; k++) {
            float yaw = first + k * FastMath.TWO_PI / 24;
            boolean clear = true;
            for (float along = 1.2f; clear && along < 6.5f; along += 0.5f) {
                for (int side = -1; side <= 1; side++) {
                    float across = side * (0.4f + 0.33f * along);
                    clear &= isOutside(x + along * FastMath.cos(yaw) + across * FastMath.sin(yaw),
                            z - along * FastMath.sin(yaw) + across * FastMath.cos(yaw), 0.4f);
                }
            }
            if (clear) {
                return yaw;
            }
        }
        return null;
    }

    /** Beyond where anyone may dig, or bury anything, by at least so much. */
    private boolean isOutside(float x, float z, float by) {
        return (Math.abs(x) > 80 + by || z < -78 - by) && Math.abs(x) < 86.5f && z > -85.5f && z < 50
                && valley.trackDistance(x, z) > 3 && valley.streamDistance(x, z) > valley.streamHalfWidth(z) + 1;
    }

    /** Along the hedges, where no plough goes. */
    private void edges(List<Vector2f> taken) {
        SplittableRandom rnd = dice(11);
        int n = 0;
        for (int i = 0; i < 400 && n < MOST_AT_EDGES; i++) {
            int side = rnd.nextInt(3);
            float run = (float) rnd.nextDouble();
            float in = 82.2f + 2.6f * (float) rnd.nextDouble();
            float x = side == 0 ? -in : side == 1 ? in : -78 + 156 * run;
            float z = side == 2 ? -in : -78 + 126 * run;
            if (isOutside(x, z, 1.5f)) {
                n = sprout(x, z, n, 0, taken, 0.75f + 0.35f * (float) rnd.nextDouble()) ? n + 1 : n;
            }
        }
    }

    /** Up through a bush, which keeps the sheep off and is in the way already. */
    private void thickets(List<float[]> bushes, List<Vector2f> taken) {
        List<float[]> all = new ArrayList<>(bushes);
        Collections.shuffle(all, new Random(seed ^ 0xB05C));
        int n = 0;
        for (float[] b : all) {
            Vector2f at = new Vector2f(b[0], b[1]);
            boolean fitting = n < MOST_IN_BUSHES && b[2] > 0.9f && at.distance(Valley.BENCH) > 8 && at.distance(Valley.GATE) > 9
                    && valley.zones().all().stream().allMatch(a -> a.distance(at.x, at.y) > 5);
            if (fitting && sprout(b[0], b[1], n, 1, taken, 0.62f + 0.2f * (b[2] - 0.9f))) {
                n++;
            }
        }
    }

    /** @return false if there is no room for a tree here. Whether it shows yet is another matter */
    private boolean sprout(float x, float z, int n, int offset, List<Vector2f> taken, float scale) {
        Vector2f at = new Vector2f(x, z);
        if (taken.stream().anyMatch(o -> o.distance(at) < 6)) {
            return false;
        }
        taken.add(at);
        int came = 2 + (2 * n + offset) * BETWEEN_SAPLINGS + luck(n, 7 + offset, 2);
        if (season >= came) {
            int since = (int) (season - came);
            trees.add(new Tree(x, z, luck(n, 13 + offset, 6), scale, grown(since), luck(n, 17 + offset, 628) / 100f, Stage.ALIVE, since, false));
        }
        return true;
    }

    // --- wall and hedge ------------------------------------------------------------------------------

    /** How many courses the top of the field wall has sunk by here, so far. Some stretches hold, others slump. */
    public float sunk(float x, float z) {
        int salt = (int) (seed ^ seed >>> 32) & 0xFFFF;
        return WALL_SINKS * gone(WALL_HALF_LIFE) * smooth(0.40f, 0.68f, fbm(x * 0.21f, z * 0.21f, 2, 7000 + salt));
    }

    /** From 0 for the hedge as it was towards 1 for one nobody has laid for a very long time. */
    float overgrown() {
        return gone(12);
    }

    // --- what people mend ------------------------------------------------------------------------------

    /** The gate that hangs there now. */
    Gate gate() {
        long hung = 1;
        long next = hung(0);
        int makes = 0;
        for (long n = Math.max(0, (season - FIRST_GATE) / GATE_LASTS - 1); hung(n) <= season; n++) {
            hung = hung(n);
            next = hung(n + 1);
            makes = 1 + (int) ((n + luck(0, 19, 2)) % 3);
        }
        return new Gate(makes, (int) (season - hung), next - season <= 2);
    }

    private long hung(long n) {
        return FIRST_GATE + n * GATE_LASTS + luck(n, 23, 4);
    }

    /** The bench, with whatever has been put right since. */
    Bench bench() {
        int age = (int) Math.min(200, season - 1);
        int[] planks = {age, age, age, age, age};
        int[] legs = {age, age, age, age};
        List<Integer> patches = new ArrayList<>();
        for (long n = Math.max(0, (season - FIRST_MEND) / BETWEEN_MENDS - 40); ; n++) {
            long when = FIRST_MEND + n * BETWEEN_MENDS + luck(n, 29, 3);
            if (when > season) {
                return new Bench(age, planks, legs, patches);
            }
            int since = (int) (season - when);
            switch ((int) (n % 3)) {
                case 0 -> planks[luck(n, 31, planks.length)] = since;
                case 1 -> {
                    if (patches.size() < 3) {
                        patches.add(since);
                    }
                }
                default -> legs[luck(n, 37, legs.length)] = since;
            }
        }
    }

    // --- the map -----------------------------------------------------------------------------------------

    /** From 0 for the sheet as it was towards 1 for one that has been out in every weather. */
    public float yellowed() {
        return gone(16);
    }

    /** Folds it has gained since, one every few seasons until there is no room for more. */
    public int creases() {
        return (int) Math.min(7, Math.max(0, season - 1) / 3);
    }

    public long seed() {
        return seed;
    }
}
