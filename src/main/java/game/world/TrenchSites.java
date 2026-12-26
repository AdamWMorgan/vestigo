package game.world;

import com.jme3.math.FastMath;
import com.jme3.math.Vector2f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Knows where the ground allows a trench, and says why when it does not. Never whether one is worth digging. */
public final class TrenchSites {
    /** Sizes in metres: how small a trench may be, how long, and how wide. */
    public static final float SMALLEST = 1;
    public static final float LONGEST = 5;
    public static final float WIDEST = 4;
    /** Turf that must stay standing between two open trenches: just enough to walk along. */
    private static final float BAULK = 0.5f;
    /** Most the turf may rise across a trench, in metres: a little for any, and more for each metre from corner to corner. */
    private static final float RISE = 0.25f;
    private static final float RISE_PER_METRE = 0.14f;
    /** Trenches no further apart than this lie side by side. */
    private static final float NEIGHBOURS = 3;
    /** The way through the old field wall stays open. */
    private static final Vector2f WALL_GAP = new Vector2f(-17.75f, -47.75f);

    /** Why a trench cannot go somewhere. */
    public enum Trouble {
        OPEN("Too near an open trench", "That would break into a trench that is still open. Leave half a metre of turf between them, or fill that one in first."),
        STREAM("Too close to the stream", "The stream would be in it by morning. A little further from the bank, perhaps."),
        BENCH("Too close to the bench", "That is where the bench stands, and you need somewhere to clean things."),
        GATE("Blocks the gate", "Nobody could get through the gate. The farmer would have something to say about that."),
        FENCE("Too close to the fence", "The farmer said you could dig this side of the fence, but not under it."),
        EDGE("Off the edge of the farm", "That is somebody else\u2019s field, and nobody has asked them."),
        TREE("Too close to a tree", "There is a tree here, and its roots were here first."),
        WALL("Too close to the wall", "The old wall has stood this long. Best not to dig under its feet."),
        GAP("Blocks the way through", "That is the only way through the old wall. Leave room to walk."),
        CLUTTER("Something is in the way", "There is a bush, a stump or an old stone here. A step to one side would do."),
        STEEP("Too steep", "The ground is too steep here, and the sides would slip. Try it smaller, or turn it along the slope.");

        /** A few words, for beside the cursor. */
        public final String brief;
        public final String why;

        Trouble(String brief, String why) {
            this.brief = brief;
            this.why = why;
        }
    }

    private final Valley valley;
    private final Heightfield ground;
    private final Obstacles obstacles;
    private final Supplier<Years> years;

    /** @param years asked each time, since trees come and go */
    TrenchSites(Valley valley, Heightfield ground, Obstacles obstacles, Supplier<Years> years) {
        this.valley = valley;
        this.ground = ground;
        this.obstacles = obstacles;
        this.years = years;
    }

    /** What an anomaly is called behind the scenes. Names alone will not do: a valley can have two lost farmsteads. */
    public static String key(SurveyZones zones, Anomaly a) {
        int n = zones.hidden().indexOf(a);
        return n < 0 ? a.name() : "Hidden " + (n + 1);
    }

    /** Sorts trenches into groups that lie side by side, and so belong in one drawing. */
    public static List<List<TrenchSite>> sideBySide(List<TrenchSite> trenches) {
        List<List<TrenchSite>> groups = new ArrayList<>();
        List<TrenchSite> left = new ArrayList<>(trenches);
        while (!left.isEmpty()) {
            List<TrenchSite> group = new ArrayList<>(List.of(left.remove(0)));
            for (int i = 0; i < group.size(); i++) {
                TrenchSite from = group.get(i);
                List<TrenchSite> next = left.stream().filter(t -> t.gap(from) < NEIGHBOURS).toList();
                left.removeAll(next);
                group.addAll(next);
            }
            groups.add(group);
        }
        return groups;
    }

    /** What stands in the way of a trench here, or null if nothing does. @param open the trenches that are open already */
    public Trouble trouble(TrenchSite site, List<TrenchSite> open) {
        for (TrenchSite other : open) {
            if (site.gap(other) < BAULK) {
                return Trouble.OPEN;
            }
        }
        if (site.distance(Valley.BENCH.x, Valley.BENCH.y) < 3) {
            return Trouble.BENCH;
        }
        if (site.distance(Valley.GATE.x, Valley.GATE.y) < 3.5f) {
            return Trouble.GATE;
        }
        if (site.distance(WALL_GAP.x, WALL_GAP.y) < 2.5f) {
            return Trouble.GAP;
        }
        for (Years.Tree tree : years.get().trees()) {
            if (site.distance(tree.x(), tree.z()) < tree.roots()) {
                return Trouble.TREE;
            }
        }
        float low = Float.MAX_VALUE;
        float high = -Float.MAX_VALUE;
        int nx = (int) Math.ceil(site.halfX() * 2 / 0.35f);
        int nz = (int) Math.ceil(site.halfZ() * 2 / 0.35f);
        for (int i = 0; i <= nx; i++) {
            for (int j = 0; j <= nz; j++) {
                Vector2f p = site.toWorld((2f * i / nx - 1) * site.halfX(), (2f * j / nz - 1) * site.halfZ());
                if (Math.abs(p.x) > 80 || p.y < -78) {
                    return Trouble.EDGE;
                }
                if (p.y > valley.southLimit(p.x) - 1.5f) {
                    return Trouble.FENCE;
                }
                if (valley.streamDistance(p.x, p.y) < valley.streamHalfWidth(p.y) + 1.6f) {
                    return Trouble.STREAM;
                }
                if (obstacles.blocks(p.x, p.y, 0.56f)) { // enough to walk between a trench and a wall
                    return valley.wallDistance(p.x, p.y) < 1.2f ? Trouble.WALL : Trouble.CLUTTER;
                }
                float y = ground.height(p.x, p.y) - valley.earthwork(p.x, p.y); // the old bank will hold: it is what they are digging
                low = Math.min(low, y);
                high = Math.max(high, y);
            }
        }
        float corners = 2 * FastMath.sqrt(site.halfX() * site.halfX() + site.halfZ() * site.halfZ());
        return high - low > RISE + RISE_PER_METRE * corners ? Trouble.STEEP : null;
    }
}
