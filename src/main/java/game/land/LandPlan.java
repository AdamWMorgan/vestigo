package game.land;

import com.jme3.math.Vector2f;
import game.artefact.ArtefactCatalog;
import game.artefact.Feature;
import game.trench.Layer;
import game.world.SurveyZones;
import game.world.TrenchSite;
import game.world.Valley;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Everything that lies buried in this land for good: what was built, and what was dropped around it. The
 * seed alone decides it, so it is the same every season, and trenches, the aerial survey and the map all
 * read it from here. {@link Planner} lays it out. It knows nothing of how any of it looks.
 */
public final class LandPlan {
    /** Prefix for what an earlier version of the game had put at the bottom of a trench. */
    public static final String KEPT = "kept/";
    /** In the ids of whatever belongs to one of the {@link #stories}. */
    public static final String STORY = "/story/";
    /** Square metres that must lie inside a trench before anyone would notice, or this share of a small one. */
    private static final float SLIVER = 0.3f;
    private static final float SLIVER_SHARE = 0.12f;

    private final List<Part> parts;
    private final List<Deposit> deposits;
    private final List<Part> kept = new ArrayList<>();
    private final Map<String, Story> stories;

    /**
     * What once happened at a place. The seed chose it, and nothing in the game ever says which it was.
     *
     * @param riddle which set of stories it comes from, see {@code game.mystery.Tales}
     * @param truth  which of them left its traces here
     */
    public record Story(String riddle, String truth) {
    }

    public LandPlan(Valley valley, ArtefactCatalog catalog, long seed) {
        SurveyZones zones = valley.zones();
        Planner planner = new Planner(valley, zones, catalog, seed);
        parts = new ArrayList<>(planner.parts());
        deposits = planner.deposits(parts);
        stories = new Traces(valley, catalog, seed, parts, deposits).told(); // last, so that it moves nothing
    }

    /** Adds something already found in this land that the plan knows nothing of. Whatever it has in the same spot makes way. */
    public void keep(Part part) {
        parts.add(part);
        kept.add(part);
    }

    /** Lets go of something that would have been seen by now, had it been there when the ground was opened. */
    public void forget(Part part) {
        parts.remove(part);
    }

    /** The places with a question to them, by {@link game.world.TrenchSites#key}. */
    public Map<String, Story> stories() {
        return Collections.unmodifiableMap(stories);
    }

    public List<Part> parts() {
        return Collections.unmodifiableList(parts);
    }

    public List<Deposit> deposits() {
        return Collections.unmodifiableList(deposits);
    }

    /** By id, or null if there is no such thing in this land. */
    public Part part(String id) {
        return parts.stream().filter(p -> p.id().equals(id)).findFirst().orElse(null);
    }

    /** Whatever a trench here cuts through on its way to the clay. */
    public List<Part> in(TrenchSite trench) {
        List<Part> cut = new ArrayList<>(parts.stream().filter(p -> p.area(trench) >= Math.min(SLIVER, SLIVER_SHARE * trench.area())).toList());
        cut.removeIf(p -> !kept.contains(p) && kept.stream().anyMatch(k -> clash(p, k, trench)));
        return cut;
    }

    private static boolean clash(Part a, Part b, TrenchSite trench) {
        if (a.feature() == Feature.RAMPART || a.feature() == Feature.RUBBLE) {
            return false; // anything can lie under those
        }
        for (float s = -trench.halfX(); s <= trench.halfX(); s += 0.2f) {
            for (float t = -trench.halfZ(); t <= trench.halfZ(); t += 0.2f) {
                Vector2f p = trench.toWorld(s, t);
                if (a.covers(p.x, p.y) && b.covers(p.x, p.y)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Whatever was dropped in one layer of a trench here. */
    public List<Deposit> in(TrenchSite trench, Layer layer) {
        return deposits.stream().filter(d -> d.layer() == layer && trench.distance(d.x(), d.z()) < 0).toList();
    }
}
