package game.land;

import com.jme3.math.FastMath;
import com.jme3.math.Vector2f;
import game.artefact.ArtefactCatalog;
import game.artefact.ArtefactDefinition;
import game.artefact.ConditionGrade;
import game.artefact.Era;
import game.artefact.Feature;
import game.artefact.Specimen;
import game.artefact.Vessel;
import game.trench.Layer;
import game.world.Anomaly;
import game.world.TrenchSite;
import game.world.TrenchSites;
import game.world.TrenchWorks;
import game.world.Valley;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.function.Consumer;
import java.util.stream.IntStream;

/**
 * What people left behind them without meaning to. For three places in every land one of a few stories is true, and
 * this buries what it would have left: more than anyone needs, and always one thing that seems to belong to another
 * story. It comes after everything {@link Planner} has settled, and finds room between it, so nothing else moves.
 *
 * <p>What each trace says to somebody who finds it is in {@code game.mystery.Tales}, under the same names.
 */
final class Traces {
    /** A little over the depth people walked at, and under almost everything else. */
    private static final int ON_THE_GROUND = 64;
    private static final int TUCKED_LOW = 78;
    /** How far something may lie from where the story would have it, to keep clear of whatever is there already. */
    private static final float GIVE = 1.6f;
    private static final Set<Feature> SOLID = EnumSet.of(Feature.WALL, Feature.FACING, Feature.RAMPART, Feature.HEARTH, Feature.KILN);

    private final Valley valley;
    private final ArtefactCatalog catalog;
    private final long seed;
    private final List<Part> parts;
    private final List<Deposit> deposits;
    private final Map<String, LandPlan.Story> told = new LinkedHashMap<>();
    /** The place now being thought about, and its own axes. */
    private String place;
    private TrenchSite frame;
    private SplittableRandom rnd;
    private final Map<String, Integer> count = new HashMap<>();

    /** Adds to both lists, and takes nothing away. */
    Traces(Valley valley, ArtefactCatalog catalog, long seed, List<Part> parts, List<Deposit> deposits) {
        this.valley = valley;
        this.catalog = catalog;
        this.seed = seed;
        this.parts = parts;
        this.deposits = deposits;
        Vector2f origin = valley.fromFort(0, 0);
        Vector2f east = valley.fromFort(1, 0);
        TrenchSite fort = new TrenchSite("", origin.x, origin.y, FastMath.atan2(origin.y - east.y, east.x - origin.x));
        Vector2f block = fort.toWorld(-7, -3);
        barracks(new TrenchSite("", block.x, block.y, fort.yaw()));
        gate(fort);
        Anomaly.Hidden h = lost();
        TrenchSite axes = new TrenchSite("", h.centre().x, h.centre().y, h.yaw());
        switch (h.kind()) {
            case BUILDING -> house(axes, h.halfX(), h.halfZ());
            case ENCLOSURE -> farmstead(axes, h.halfX());
            case LANE -> lane(axes, h.halfX(), h.halfZ());
            case BARROW -> mound(axes);
        }
    }

    /** What is true of each place, by {@link TrenchSites#key}. */
    Map<String, LandPlan.Story> told() {
        return told;
    }

    /** The one hidden place with a story: somewhere people lived, if there is such a place. */
    private Anomaly.Hidden lost() {
        List<Anomaly.Hidden> all = valley.zones().hidden();
        return all.stream().filter(h -> h.kind() == Anomaly.Kind.ENCLOSURE || h.kind() == Anomaly.Kind.BUILDING).findFirst()
                .or(() -> all.stream().filter(h -> h.kind() == Anomaly.Kind.LANE).findFirst()).orElse(all.get(0));
    }

    private void tell(String place, TrenchSite frame, String riddle, List<String> answers, Consumer<String> bury) {
        this.place = place;
        this.frame = frame;
        rnd = new SplittableRandom(new SplittableRandom(seed ^ ((place + LandPlan.STORY).hashCode() * 131L + 0x2F) * 0xA24BAED4963EE407L).nextLong());
        count.clear();
        String truth = answers.get(rnd.nextInt(answers.size()));
        told.put(place, new LandPlan.Story(riddle, truth));
        bury.accept(truth);
    }

    // --- the end room of the barracks: x east and z south of its middle, with a door in the south wall ------------------

    private void barracks(TrenchSite axes) {
        tell("Barrack footings", axes, "barracks", List.of("marched", "slipped", "household"), truth -> {
            switch (truth) {
                case "marched" -> {
                    line("row", "hobnail", 10, -8.2f, 3.35f, -6.3f, 3.35f);
                    heap("pulled", "roman_nail", 5, -8.2f, 1.2f, 0.3f, ON_THE_GROUND);
                    heap("straps", "armour_hinge", 2, -5.7f, 2.9f, 0.35f, ON_THE_GROUND);
                    heap("purse", "claudian_as", 3, -5.2f, 0.4f, 0.4f, ON_THE_GROUND);
                    broken("jar", "cooking_jar", 4, -4.6f, -2.6f, 0.45f);
                    one("ring", "bronze_ring", -4.3f, 1.4f);
                }
                case "slipped" -> {
                    heap("hoard", "claudian_as", 4, -8.42f, -3.55f, 0.18f, TUCKED_LOW);
                    line("trail", "hobnail", 6, -7.7f, -3.3f, -4.6f, -3.3f);
                    heap("armour", "armour_hinge", 3, -8.35f, -0.6f, 0.22f, ON_THE_GROUND);
                    one("brooch", "trumpet_brooch", -4.0f, -3.2f);
                    heap("purse", "claudian_as", 3, -5.2f, 0.4f, 0.4f, ON_THE_GROUND);
                    broken("jar", "cooking_jar", 4, -4.6f, -2.2f, 0.45f);
                }
                default -> {
                    broken("bowl", "samian_bowl", 5, -6.0f, 0.5f, 0.4f);
                    one("spoon", "cochlear", -5.3f, 0.2f);
                    one("ring", "bronze_ring", -4.3f, 1.4f);
                    one("late", "radiate", -7.4f, 2.9f);
                    one("late", "follis", -6.9f, 2.6f);
                    one("late", "radiate", -7.7f, 2.2f);
                    one("key", "ring_key", -6.2f, 3.4f);
                    broken("jar", "cooking_jar", 4, -4.6f, -2.6f, 0.45f);
                    heap("purse", "claudian_as", 3, -8.1f, -1.6f, 0.4f, ON_THE_GROUND);
                }
            }
        });
    }

    // --- the fort gate: the road runs in at x = 1, between towers that stand from z = 15 to 18, and south is outside ------

    private void gate(TrenchSite fort) {
        tell("Gate road", fort, "gate", List.of("watch", "stall", "closed"), truth -> {
            switch (truth) {
                case "watch" -> {
                    heap("stamp", "hobnail", 8, 2.9f, 13.9f, 0.4f, ON_THE_GROUND);
                    broken("hot", "cooking_jar", 4, -0.9f, 13.8f, 0.4f);
                    one("cloak", "trumpet_brooch", -0.8f, 12.9f);
                    heap("coppers", "claudian_as", 3, 3.0f, 12.7f, 0.25f, ON_THE_GROUND);
                    one("strap", "armour_hinge", 2.2f, 13.0f);
                    one("spoon", "cochlear", 3.0f, 19.4f);
                }
                case "stall" -> {
                    line("change", "claudian_as", 5, 2.9f, 19.0f, 3.1f, 21.6f);
                    heap("rings", "bronze_ring", 3, 3.0f, 20.3f, 0.25f, ON_THE_GROUND);
                    broken("crate", "samian_bowl", 5, -1.0f, 19.8f, 0.45f);
                    one("spoon", "cochlear", 3.0f, 19.4f);
                    one("key", "ring_key", -0.9f, 21.0f);
                    one("strap", "armour_hinge", 2.2f, 13.0f);
                }
                default -> {
                    blockGate();
                    line("barred", "roman_nail", 5, -0.4f, 15.6f, 2.4f, 15.6f);
                    line("stood", "hobnail", 7, -0.4f, 14.4f, 2.4f, 14.4f);
                    one("spear", "spearhead", 1.7f, 13.4f);
                    heap("last", "follis", 2, 0.1f, 13.2f, 0.3f, ON_THE_GROUND);
                    one("strap", "armour_hinge", 2.6f, 12.6f);
                    heap("coppers", "claudian_as", 3, 3.0f, 12.0f, 0.25f, ON_THE_GROUND);
                }
            }
        });
    }

    /** A wall across the road that nobody had planned on: on the cobbles, clear of anything already lying that deep. */
    private void blockGate() {
        int top = 42 + rnd.nextInt(5);
        for (int i = 0; i < 45; i++) {
            float z = 17.2f + 0.05f * (i % 2 == 0 ? i / 2 : -(i + 1) / 2);
            Part wall = new Part(place + LandPlan.STORY + "blocking", place, Feature.WALL, Era.ROMAN, top, TrenchWorks.CLAY,
                    List.of(frame.toWorld(-0.62f, z), frame.toWorld(2.62f, z)), Feature.WALL.halfZ);
            if (deposits.stream().noneMatch(d -> d.depthCm() > top - 4 && wall.distance(d.x(), d.z()) < 0.05f)) {
                parts.add(wall);
                return;
            }
        }
    }

    // --- places nobody remembers ----------------------------------------------------------------------------------------

    /** A row of rooms along x, open to the south. The west one is the end room. */
    private void house(TrenchSite axes, float hx, float hz) {
        String key = key();
        Part corridor = part(key, "wall.corridor");
        float front = corridor == null ? hz : axes.toLocal(corridor.frame().x(), corridor.frame().z()).y;
        float first = across(axes, part(key, "wall.cross1"), 0);
        float second = across(axes, part(key, "wall.cross2"), hx);
        float mid = (front - hz) / 2;
        float back = -hz + 0.65f;
        float end = (first - hx) / 2;
        float next = (first + second) / 2;
        float door = -hx + 7.7f;
        tell(key, axes, "house", List.of("inn", "keeper", "sold"), truth -> {
            switch (truth) {
                case "inn" -> {
                    one("reigns", "claudian_as", door - 1.2f, front - 0.75f);
                    one("reigns", "radiate", door - 0.3f, front - 0.6f);
                    one("reigns", "follis", door + 0.6f, front - 0.8f);
                    one("reigns", "sestertius", door - 2.0f, front - 0.7f);
                    heap("spoons", "cochlear", 3, next, mid + 0.6f, 0.5f, ON_THE_GROUND);
                    broken("bowl", "samian_bowl", 5, next + 0.6f, mid - 0.4f, 0.45f);
                    heap("boots", "hobnail", 7, door, hz + 0.75f, 0.45f, ON_THE_GROUND);
                    one("peg", "trumpet_brooch", next - 0.5f, back);
                    one("mend", "samian_rivet", end, mid);
                }
                case "keeper" -> {
                    one("mend", "samian_rivet", end, mid);
                    broken("jar", "cooking_jar", 5, end + 0.5f, mid + 0.6f, 0.4f);
                    one("late", "radiate", end - 0.5f, mid + 0.4f);
                    one("late", "follis", end - 0.7f, mid + 0.7f);
                    one("late", "follis", end - 0.3f, mid + 0.9f);
                    one("key", "ring_key", end + 0.7f, mid - 0.4f);
                    line("patch", "roman_nail", 4, end - 0.8f, back, end + 0.8f, back);
                    heap("boots", "hobnail", 6, door, hz + 0.75f, 0.45f, ON_THE_GROUND);
                }
                default -> {
                    heap("heap", "roman_nail", 7, next, mid, 0.3f, ON_THE_GROUND);
                    broken("outside", "cooking_jar", 4, door + 1.4f, hz + 0.75f, 0.35f);
                    heap("boots", "hobnail", 6, door, hz + 0.75f, 0.45f, ON_THE_GROUND);
                    onTop("ontop", "follis", key + "/wall.south", door - 2.2f - 0.4f);
                    line("patch", "roman_nail", 4, end - 0.8f, back, end + 0.8f, back);
                    one("peg", "trumpet_brooch", next - 0.5f, back);
                }
            }
        });
    }

    /** A round house with its door to the east, inside a ditch with its way in to the east as well. */
    private void farmstead(TrenchSite axes, float hx) {
        String key = key();
        List<Vector2f> ring = part(key, "roundhouse").line().stream().map(p -> axes.toLocal(p.x, p.y)).toList();
        float west = ring.stream().map(p -> p.x).min(Float::compare).orElseThrow();
        float cz = (float) ring.stream().mapToDouble(p -> p.y).average().orElseThrow();
        float r = (ring.stream().map(p -> p.y).max(Float::compare).orElseThrow() - ring.stream().map(p -> p.y).min(Float::compare).orElseThrow()) / 2;
        float cx = west + r;
        float door = cx + 0.9f * r;
        float way = hx - 0.3f;
        // Somewhere along the ditch well away from the way in: its line runs round from the south side of the gap.
        Vector2f dug = nearest(axes, part(key, "ditch"), cx + 0.5f, cz > 0 ? 9 : -9);
        tell(key, axes, "farm", List.of("joined", "moved", "stayed"), truth -> {
            switch (truth) {
                case "joined" -> {
                    heap("kit", "armour_hinge", 2, cx - 0.7f * r, cz - 0.3f, 0.3f, ON_THE_GROUND);
                    heap("boots", "hobnail", 7, door, cz, 0.45f, ON_THE_GROUND);
                    heap("pay", "claudian_as", 4, cx - 0.2f * r, cz + 0.55f * r, 0.4f, ON_THE_GROUND);
                    one("smart", "trumpet_brooch", door - 0.6f, cz - 0.7f);
                    one("spoon", "cochlear", cx + 0.1f, cz - 0.6f * r);
                    one("mend", "samian_rivet", cx - 0.4f * r, cz + 0.4f * r);
                }
                case "moved" -> {
                    heap("pulled", "roman_nail", 3, cx - 0.62f * r, cz - 0.62f * r, 0.35f, ON_THE_GROUND);
                    heap("pulled", "roman_nail", 3, cx - 0.62f * r, cz + 0.62f * r, 0.35f, ON_THE_GROUND);
                    broken("thrown", "cooking_jar", 5, dug.x, dug.y, 0.4f);
                    one("key", "ring_key", dug.x - 0.9f, dug.y);
                    heap("way", "hobnail", 6, way, 0, 0.6f, ON_THE_GROUND);
                    one("dropped", "bronze_ring", way - 1.0f, 0.4f);
                    one("spoon", "cochlear", cx + 0.1f, cz - 0.6f * r);
                }
                default -> {
                    one("mend", "samian_rivet", cx - 0.4f * r, cz + 0.4f * r);
                    one("reigns", "claudian_as", cx + 0.4f * r, cz + 0.4f * r);
                    one("reigns", "sestertius", cx + 0.3f * r, cz + 0.55f * r);
                    one("reigns", "follis", cx + 0.5f * r, cz + 0.2f * r);
                    broken("trodden", "cooking_jar", 5, cx - 0.1f * r, cz - 0.45f * r, 0.4f);
                    one("ring", "bronze_ring", cx + 0.35f * r, cz - 0.3f * r);
                    broken("gateway", "samian_bowl", 4, way, 0, 0.5f);
                    one("smart", "trumpet_brooch", door - 0.6f, cz - 0.7f);
                }
            }
        });
    }

    private void lane(TrenchSite axes, float hx, float hz) {
        String key = key();
        float edge = hz - 0.55f;
        tell(key, axes, "lane", List.of("drove", "potter"), truth -> {
            if (truth.equals("drove")) {
                line("tread", "hobnail", 8, -3.4f, 0.2f, 3.4f, -0.2f);
                one("strap", "armour_hinge", 1.6f, edge);
                one("cloak", "trumpet_brooch", -1.6f, -edge);
                one("dinner", "cochlear", -2.6f, edge);
                heap("coins", "claudian_as", 3, 0.3f, edge, 0.4f, ON_THE_GROUND);
                broken("jars", "cooking_jar", 3, 3.0f, edge, 0.4f);
            } else {
                broken("load", "samian_bowl", 5, 0.4f, edge, 0.5f);
                broken("jars", "cooking_jar", 5, 1.7f, edge, 0.5f);
                heap("cart", "roman_nail", 4, 1.0f, edge - 0.5f, 0.35f, ON_THE_GROUND);
                one("ring", "bronze_ring", -0.5f, edge);
                heap("coins", "claudian_as", 3, -1.5f, edge, 0.4f, ON_THE_GROUND);
                one("strap", "armour_hinge", -2.6f, -edge);
            }
        });
    }

    /** Only ever the top of it, and only what the living did there. */
    private void mound(TrenchSite axes) {
        tell(key(), axes, "mound", List.of("sheep", "wishes"), truth -> {
            if (truth.equals("sheep")) {
                heap("spot", "hobnail", 7, 0.9f, 0.9f, 0.4f, ON_THE_GROUND);
                broken("supper", "cooking_jar", 5, -0.6f, 1.2f, 0.4f);
                one("cloak", "trumpet_brooch", 1.4f, 0.1f);
                one("spoon", "cochlear", -0.2f, 1.7f);
                one("coin", "claudian_as", -1.4f, -0.3f);
                one("ring", "bronze_ring", 0.1f, -1.2f);
            } else {
                one("reigns", "claudian_as", 0.9f, -0.9f);
                one("reigns", "radiate", 1.2f, -0.7f);
                one("reigns", "follis", 0.8f, -0.6f);
                one("reigns", "sestertius", 1.1f, -1.1f);
                one("ring", "bronze_ring", 0.1f, -1.2f);
                broken("bowl", "samian_bowl", 5, -1.0f, -0.8f, 0.35f);
                one("key", "ring_key", 1.5f, -0.2f);
                heap("spot", "hobnail", 7, 0.9f, 0.9f, 0.4f, ON_THE_GROUND);
            }
        });
    }

    private String key() {
        return TrenchSites.key(valley.zones(), lost());
    }

    private Part part(String key, String name) {
        return parts.stream().filter(p -> p.id().equals(key + "/" + name)).findFirst().orElse(null);
    }

    private static float across(TrenchSite axes, Part wall, float otherwise) {
        return wall == null ? otherwise : axes.toLocal(wall.frame().x(), wall.frame().z()).x;
    }

    /** The bend of a ditch nearest to a spot, in the axes of its place. */
    private static Vector2f nearest(TrenchSite axes, Part ditch, float x, float z) {
        Vector2f best = null;
        for (int i = 0; i + 1 < ditch.line().size(); i++) {
            for (int k = 0; k <= 10; k++) {
                Vector2f on = new Vector2f().interpolateLocal(ditch.line().get(i), ditch.line().get(i + 1), k / 10f);
                Vector2f p = axes.toLocal(on.x, on.y);
                if (best == null || p.distance(new Vector2f(x, z)) < best.distance(new Vector2f(x, z))) {
                    best = p;
                }
            }
        }
        return best;
    }

    // --- how things lie -------------------------------------------------------------------------------------------------

    private void one(String trace, String find, float x, float z) {
        lay(trace, find, x, z, ON_THE_GROUND);
    }

    /** Close together, the way things lie where somebody put them down or stood about. */
    private void heap(String trace, String find, int n, float x, float z, float spread, int depth) {
        float turn = between(0, FastMath.TWO_PI);
        for (int i = 0; i < n; i++) {
            float out = spread * FastMath.sqrt((i + 0.4f) / n);
            lay(trace, find, x + out * FastMath.cos(turn + 2.4f * i), z + out * FastMath.sin(turn + 2.4f * i), depth);
        }
    }

    private void line(String trace, String find, int n, float ax, float az, float bx, float bz) {
        for (int i = 0; i < n; i++) {
            float t = i / (n - 1f);
            lay(trace, find, ax + (bx - ax) * t + between(-0.06f, 0.06f), az + (bz - az) * t + between(-0.09f, 0.09f), ON_THE_GROUND);
        }
    }

    private void lay(String trace, String find, float x, float z, int depth) {
        Vector2f at = room(x, z);
        if (at != null) {
            int down = settle(at, depth + rnd.nextInt(depth == TUCKED_LOW ? 3 : 9));
            add(trace + "." + count.merge(trace, 1, Integer::sum), "", Specimen.of(catalog.byId(find), rnd.nextLong(), 0), at, down);
        }
    }

    /** One pot, or as much of it as nobody picked up. */
    private void broken(String trace, String vessel, int n, float x, float z, float spread) {
        Vessel pot = catalog.vessel(vessel);
        List<Integer> pieces = new ArrayList<>(IntStream.range(0, Vessel.PIECES).boxed().toList());
        Collections.shuffle(pieces, new Random(rnd.nextLong()));
        long grain = rnd.nextLong();
        ConditionGrade condition = Specimen.of(catalog.sherd(pot, 0), grain, 0).condition();
        float turn = between(0, FastMath.TWO_PI);
        for (int i = 0; i < n; i++) {
            float out = spread * FastMath.sqrt((i + 0.4f) / n);
            Vector2f at = room(x + out * FastMath.cos(turn + 2.4f * i), z + out * FastMath.sin(turn + 2.4f * i));
            if (at != null) {
                ArtefactDefinition sherd = catalog.sherd(pot, pieces.get(i));
                add(trace + "#" + pieces.get(i), place + LandPlan.STORY + trace, new Specimen(sherd, condition, Specimen.of(sherd, grain, i + 1).grain()), at,
                        settle(at, ON_THE_GROUND + rnd.nextInt(9)));
            }
        }
    }

    /** On what is left of a wall, where nothing could lie until the rest of it had gone. */
    private void onTop(String trace, String find, String wall, float x) {
        Part under = parts.stream().filter(p -> p.id().equals(wall)).findFirst().orElseThrow();
        float z = frame.toLocal(under.frame().x(), under.frame().z()).y;
        add(trace + ".1", "", Specimen.of(catalog.byId(find), rnd.nextLong(), 0), frame.toWorld(x, z), under.depthCm() - 1);
    }

    private void add(String name, String group, Specimen specimen, Vector2f at, int depthCm) {
        deposits.add(new Deposit(place + LandPlan.STORY + name, group, specimen, Layer.at(depthCm), at.x, at.y, depthCm));
    }

    /** The nearest free spot to this one, on the same side of every wall; or null. */
    private Vector2f room(float x, float z) {
        Vector2f wanted = frame.toWorld(x, z);
        for (int i = 0; i < 160; i++) {
            float out = GIVE * FastMath.sqrt(i / 160f);
            Vector2f p = new Vector2f(wanted.x + out * FastMath.cos(2.4f * i), wanted.y + out * FastMath.sin(2.4f * i));
            Anomaly a = valley.zones().anomalyAt(p.x, p.y);
            if (a != null && TrenchSites.key(valley.zones(), a).equals(place) && parts.stream().noneMatch(s -> SOLID.contains(s.feature()) && s.distance(p.x, p.y) < 0.12f)
                    && deposits.stream().noneMatch(d -> FastMath.sqr(d.x() - p.x) + FastMath.sqr(d.z() - p.y) < 0.14f * 0.14f) && !isWalledOff(wanted, p)) {
                return p;
            }
        }
        return null;
    }

    private boolean isWalledOff(Vector2f from, Vector2f to) {
        for (float t = 0; t < 1; t += 0.05f) {
            Vector2f p = new Vector2f().interpolateLocal(from, to, t);
            if (parts.stream().anyMatch(w -> w.feature() == Feature.WALL && w.covers(p.x, p.y))) {
                return true;
            }
        }
        return false;
    }

    /** On a floor or a road rather than under it, at the bottom of a ditch, and always in the Roman soil. */
    private int settle(Vector2f at, int depth) {
        for (Part p : parts) {
            if (p.feature() == Feature.DITCH && p.covers(at.x, at.y)) {
                depth = Math.max(depth, 70 + rnd.nextInt(8));
            }
        }
        for (Part p : parts) {
            if ((p.feature() == Feature.FLOOR || p.feature() == Feature.ROAD || p.feature() == Feature.MOSAIC) && p.distance(at.x, at.y) < 0.05f) {
                depth = Math.min(depth, p.depthCm() - 1 - rnd.nextInt(2));
            }
        }
        return Math.clamp(depth, TrenchWorks.bottom(1), TrenchWorks.CLAY - 1);
    }

    private float between(float from, float to) {
        return from + (to - from) * (float) rnd.nextDouble();
    }
}
