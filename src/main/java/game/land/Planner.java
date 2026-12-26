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
import game.world.SurveyZones;
import game.world.TrenchSite;
import game.world.TrenchSites;
import game.world.TrenchWorks;
import game.world.Valley;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.stream.IntStream;

/**
 * Lays out a {@link LandPlan}. The kind of place decides the plan: a buried building has walls that meet and
 * rooms with floors, a farmstead a ditch with a roundhouse in it. The valley's own earthworks follow what
 * anyone can see on the surface. Each place rolls its own dice, so tuning one leaves the others alone.
 */
final class Planner {
    // --- tuning: chances that a place has something, 0 to 1 ----------------------------------
    private static final float FLOORED = 0.6f;
    private static final float MOSAIC_IN_BUILDING = 0.6f;
    private static final float HEARTH_IN_ROOM = 0.45f;
    private static final float HEARTH_IN_ROUNDHOUSE = 0.8f;
    private static final float FARM_BUILDING = 0.6f;
    private static final float FARM_KILN = 0.5f;
    private static final float BARROW_FIRE = 0.35f;
    private static final float LANE_PAVED = 0.75f;
    private static final float LANE_KILN = 0.5f;
    /** One small thing per layer in every square this many metres across. */
    private static final float FIND_GRID = 2.7f;
    /** Room for one broken pot per layer in every square this many metres across, and the chance of it from the top down. */
    private static final float POT_GRID = 4.2f;
    private static final float[] POTTERY_CHANCE = {0.20f, 0.40f, 0.50f};
    private static final int FEWEST_SHERDS = 3;
    private static final int MOST_SHERDS = 5;
    /** How far the pieces of one pot have travelled from each other, as a radius in metres. */
    private static final float STREWN = 1.2f;

    // --- tuning: how deep things lie, in centimetres. The plainer something shows, the shallower it is -------------
    /** Where people walked in Roman times. Roads lie on it, and ditches were cut down from it. */
    private static final int OLD_GROUND = 68;
    /** What the later soil has yet to cover: from here to here for each, before its own dice. */
    private static final int[] TURF_CORE = {10, 14};
    private static final int[] LIFTS_THE_TURF = {10, 19};
    private static final int[] FACED = {18, 26};
    private static final int[] GATE_TOWER = {24, 32};
    private static final int[] PALE_IN_THE_GRASS = {24, 32};
    private static final int[] ONLY_A_FEW_STONES = {28, 38};
    private static final int[] INNER_WALL = {34, 46};
    private static final int[] BARN = {40, 52};
    private static final int[] OLDER_WALL = {44, 56};

    // --- tuning: where small things end up -------------------------------------------------------------------------
    /** Share of what the plough turns up that is older than the plough, and how much of that is Roman. */
    private static final float DRAGGED_UP = 0.17f;
    private static final float DRAGGED_FROM_ROME = 0.55f;
    /** Chance that a small thing gathers where people were busy, if that is within reach, and in the well-stirred topsoil. */
    private static final float GATHERS = 0.65f;
    private static final float GATHERS_STIRRED = 0.25f;
    private static final float WITHIN_REACH = 2.6f;

    /** Half the thickness of a wall. */
    private static final float WALL = Feature.WALL.halfZ;
    private static final float WEST = -84;
    private static final float NORTH = -84;
    private static final float ACROSS = 168;

    private final Valley valley;
    private final SurveyZones zones;
    private final ArtefactCatalog catalog;
    private final long seed;
    private final List<Part> parts = new ArrayList<>();
    /** Where the place now being planned lies, and its dice. */
    private String place;
    private TrenchSite frame;
    private SplittableRandom rnd;

    Planner(Valley valley, SurveyZones zones, ArtefactCatalog catalog, long seed) {
        this.valley = valley;
        this.zones = zones;
        this.catalog = catalog;
        this.seed = seed;
        for (Anomaly a : zones.all()) {
            place = TrenchSites.key(zones, a);
            rnd = dice(place);
            if (a instanceof Anomaly.Hidden h) {
                frame = new TrenchSite(place, h.centre().x, h.centre().y, h.yaw());
                switch (h.kind()) {
                    case BUILDING -> villa(h.halfX(), h.halfZ());
                    case ENCLOSURE -> farmstead(h.halfX(), h.halfZ());
                    case BARROW -> barrow(h.halfX());
                    case LANE -> lane(h.halfX(), h.halfZ());
                }
                continue;
            }
            Vector2f origin = valley.fromFort(0, 0);
            Vector2f east = valley.fromFort(1, 0);
            frame = new TrenchSite(place, origin.x, origin.y, FastMath.atan2(origin.y - east.y, east.x - origin.x));
            switch (a.name()) {
                case "Gate road" -> gateRoad();
                case "Barrack footings" -> barracks();
                case "Earthwork ditch" -> fortDitch();
                case "Old field wall" -> fieldWall();
                default -> throw new IllegalStateException("Nobody has planned " + a.name());
            }
        }
        hall();
    }

    List<Part> parts() {
        return parts;
    }

    // --- places nobody remembers ---------------------------------------------------------------

    /** A row of rooms, with a corridor along the front if there is space for one. Walls stand under the pale lines in the turf. */
    private void villa(float hx, float hz) {
        float front = hz;
        if (hz > 3.9f) {
            front = hz - between(2.1f, 2.5f);
            wall("wall.corridor", -hx + WALL, front, hx - WALL, front);
            if (chance(FLOORED)) {
                floor("floor.corridor", -hx, front, hx, hz);
            }
        }
        int rooms = Math.max(2, Math.min(4, Math.round(2 * hx / between(3.4f, 5.2f))));
        float[] edges = new float[rooms + 1];
        for (int i = 0; i <= rooms; i++) {
            edges[i] = -hx + 2 * hx * i / rooms + (i == 0 || i == rooms ? 0 : between(-0.45f, 0.45f));
        }
        shell(hx, hz);
        int best = 0;
        for (int i = 0; i < rooms; i++) {
            if (i > 0) {
                wall("wall.cross" + i, edges[i], -hz + WALL, edges[i], front - WALL);
            }
            best = edges[i + 1] - edges[i] > edges[best + 1] - edges[best] ? i : best;
        }
        boolean grand = chance(MOSAIC_IN_BUILDING);
        for (int i = 0; i < rooms; i++) {
            float x = (edges[i] + edges[i + 1]) / 2;
            float z = (front - hz) / 2;
            if (grand && i == best) {
                floor("floor.room" + i, edges[i], -hz, edges[i + 1], front);
                boolean turned = edges[i + 1] - edges[i] < 2 * (Feature.MOSAIC.halfX + WALL + 0.1f);
                fixture("mosaic", Feature.MOSAIC, x, z, turned ? FastMath.HALF_PI : 0);
                continue;
            }
            if (chance(FLOORED)) {
                floor("floor.room" + i, edges[i], -hz, edges[i + 1], front);
            }
            if (chance(HEARTH_IN_ROOM)) { // against the back wall, open to the room
                fixture("hearth.room" + i, Feature.HEARTH, x + between(-0.5f, 0.5f), -hz + WALL + Feature.HEARTH.halfZ + 0.12f, 0);
            }
        }
    }

    /** A ditch with one way in, a roundhouse, and whatever else the family could afford. */
    private void farmstead(float hx, float hz) {
        ditch("ditch", outline(hz, hx, 1.5f, 0, Anomaly.Hidden.WAY_IN, true), 0.55f);
        float side = rnd.nextInt(2) * 2 - 1;
        float r = Math.min(between(2.9f, 3.5f), hz - 1.2f);
        float x = -hx + r + between(1.1f, 1.8f);
        float z = side * Math.max(0, hz - r - 1.2f) * between(0.3f, 1);
        ditch("roundhouse", ring(x, z, r, 0.5f), 0.20f);
        if (chance(HEARTH_IN_ROUNDHOUSE)) {
            fixture("roundhouse.hearth", Feature.HEARTH, x, z, between(0, FastMath.PI));
        }
        float left = x + r + 1; // everything else goes east of the house
        if (chance(FARM_BUILDING) && hx - 1.4f - left > 3.6f) {
            float w = Math.min(hx - 1.3f - left, between(4, 6)) / 2;
            float d = between(1.4f, 1.8f);
            float cx = hx - 1.3f - w;
            float cz = -side * (hz - d - 1.4f);
            box("barn", cx, cz, w, d);
            if (chance(FLOORED)) {
                floor("barn.floor", cx - w, cz - d, cx + w, cz + d);
            }
        }
        if (chance(FARM_KILN)) {
            fixture("kiln", Feature.KILN, hx - between(2.6f, 3.2f), side * (hz - 2.1f), between(-0.4f, 0.4f));
        }
    }

    /** The ditch its mound was dug from, sometimes with an older one inside it. */
    private void barrow(float r) {
        ditch("ditch", ring(0, 0, r, 0), 0.6f);
        if (r > 6 && chance(0.4f)) {
            ditch("ditch.inner", ring(0, 0, r * between(0.45f, 0.55f), 0), 0.35f);
        }
        if (chance(BARROW_FIRE)) {
            fixture("hearth", Feature.HEARTH, between(-0.5f, 0.5f), between(-0.5f, 0.5f), between(0, FastMath.PI));
        }
    }

    /** Two side ditches to keep it dry, and stones between them where somebody took the trouble. */
    private void lane(float hx, float hz) {
        for (int side = -1; side <= 1; side += 2) {
            ditch(side < 0 ? "ditch.north" : "ditch.south", List.of(at(-hx + 0.8f, side * hz), at(hx - 0.8f, side * hz)), 0.42f);
        }
        if (chance(LANE_PAVED)) {
            band("road", Feature.ROAD, -hx + 0.8f, 0, hx - 0.8f, 0, hz - 0.75f);
        }
        if (chance(LANE_KILN)) {
            float side = rnd.nextInt(2) * 2 - 1;
            fixture("kiln", Feature.KILN, between(-hx + 2, hx - 2), side * (hz + 0.42f + Feature.KILN.halfZ + 0.1f), 0);
        }
    }

    // --- what everyone can see ------------------------------------------------------------------

    /** The cobbles run in from the ditch, between the feet of two gate towers. */
    private void gateRoad() {
        band("road", Feature.ROAD, 1, 2, 1, Valley.FORT_HALF_Z + 5.5f, 1.6f);
        for (int side = -1; side <= 1; side += 2) {
            float x = 1 + side * (1.6f + WALL + 0.08f);
            wall(side < 0 ? "tower.west" : "tower.east", x, Valley.FORT_HALF_Z - 2.2f, x, Valley.FORT_HALF_Z + 1.4f);
        }
    }

    /** The block whose footings still lift the turf, split across the middle. */
    private void barracks() {
        float hx = 9;
        float hz = 4.2f;
        frame = new TrenchSite(place, at(-7, -3).x, at(-7, -3).y, frame.yaw());
        shell(hx, hz);
        wall("wall.cross1", 0, -hz + WALL, 0, hz - WALL);
        for (int i = 0; i < 2; i++) {
            float from = i == 0 ? -hx : 0;
            if (chance(FLOORED)) {
                floor("floor.room" + i, from, -hz, from + hx, hz);
            }
            for (int h = 0; h < 2; h++) { // eight men to a fire
                if (chance(HEARTH_IN_ROOM)) {
                    fixture("hearth.room" + i + "." + h, Feature.HEARTH, from + hx * (h == 0 ? 0.28f : 0.72f), -hz + WALL + Feature.HEARTH.halfZ + 0.12f, 0);
                }
            }
        }
    }

    /** Under the broken column and the loose blocks east of the barracks. Hardly a line of it shows. */
    private void hall() {
        place = "Old hall";
        rnd = dice(place);
        Vector2f middle = valley.fromFort(16, -1.5f);
        Vector2f south = valley.fromFort(16, -0.5f);
        frame = new TrenchSite(place, middle.x, middle.y, FastMath.atan2(middle.y - south.y, south.x - middle.x)); // its front looks west
        float hx = 10.5f;
        float hz = 5;
        shell(hx, hz);
        float cross = between(-2, 4);
        wall("wall.cross1", cross, -hz + WALL, cross, hz - WALL);
        floor("floor.room0", -hx, -hz, cross, hz);
        if (chance(FLOORED)) {
            floor("floor.room1", cross, -hz, hx, hz);
        }
    }

    /**
     * All the way round but for the causeway at the gate, with ovens dug into its outer lip, away from the thatch.
     * What came out of it went into the bank behind: turf and clay, with a stone front that meets the gate towers.
     */
    private void fortDitch() {
        float out = 4.1f;
        ditch("ditch", outline(Valley.FORT_HALF_X + out, Valley.FORT_HALF_Z + out, 6 + out, 1, 2.9f, false), 1);
        List<Vector2f> lip = outline(Valley.FORT_HALF_X + 5.8f, Valley.FORT_HALF_Z + 5.8f, 11.8f, 1, 6, false);
        int ovens = 3 + rnd.nextInt(4);
        for (int i = 0; i < ovens; i++) {
            along("oven" + i, lip, (i + between(0.15f, 0.85f)) / ovens, 0, chance(0.6f) ? Feature.KILN : Feature.HEARTH);
        }
        float back = -0.45f;
        parts.add(part("rampart", Feature.RAMPART, outline(Valley.FORT_HALF_X + back, Valley.FORT_HALF_Z + back, 6 + back, 1, 2.44f, false), 1.65f));
        float front = 1.55f;
        parts.add(part("facing", Feature.FACING, outline(Valley.FORT_HALF_X + front, Valley.FORT_HALF_Z + front, 6 + front, 1, 2.44f, false),
                Feature.FACING.halfZ));
    }

    /** A footing under every stretch that stands, a ditch along its south side and scraps of an older wall to the north. */
    private void fieldWall() {
        for (int run = 0; run < Valley.WALL.length; run++) {
            Vector2f[] line = Valley.WALL[run];
            List<Vector2f> dug = new ArrayList<>();
            for (int i = 0; i < line.length; i++) {
                dug.add(line[i].add(new Vector2f(0, 1.95f)));
                if (i + 1 < line.length) {
                    parts.add(part("wall." + run + i, Feature.WALL, List.of(line[i], line[i + 1]), WALL));
                    float from = between(0.05f, 0.45f);
                    Vector2f north = new Vector2f(0, -1.95f);
                    Vector2f a = new Vector2f().interpolateLocal(line[i], line[i + 1], from).addLocal(north);
                    Vector2f b = new Vector2f().interpolateLocal(line[i], line[i + 1], from + between(0.3f, 0.5f)).addLocal(north);
                    parts.add(part("older." + run + i, Feature.WALL, List.of(a, b), WALL));
                }
            }
            ditch("ditch." + run, dug, 0.45f);
            parts.add(part("rubble." + run, Feature.RUBBLE, List.of(line), 1.9f));
            for (int i = 0; i < 2; i++) {
                if (chance(0.5f)) { // shelter from the wind
                    along("fire." + run + i, Arrays.asList(line), 0.5f * i + between(0.1f, 0.4f), 3.5f, chance(0.6f) ? Feature.HEARTH : Feature.KILN);
                }
            }
        }
    }

    // --- drawing tools: x and z in the frame of the place ------------------------------------------

    private Vector2f at(float x, float z) {
        return frame.toWorld(x, z);
    }

    private Part part(String name, Feature feature, List<Vector2f> line, float half) {
        SplittableRandom own = dice(place + "/" + name + "/depth"); // so that no depth moves anything else
        int foot = TrenchWorks.CLAY - Math.round(100 * feature.rise);
        int top = switch (feature) {
            case RAMPART -> from(TURF_CORE, own);
            case FACING -> from(FACED, own);
            case RUBBLE -> 5;
            case WALL -> from(wallTop(name), own);
            case ROAD -> place.equals("Gate road") ? OLD_GROUND - 10 : OLD_GROUND - own.nextInt(5); // loose cobbles still work up from the first
            // A ditch silts up to where the turf over it lies now: the deeper the dip, the nearer it comes.
            case DITCH -> place.equals("Earthwork ditch") ? OLD_GROUND - 40 : place.startsWith("Hidden") ? OLD_GROUND - 8 + own.nextInt(6) : OLD_GROUND;
            case FLOOR, MOSAIC, HEARTH, KILN -> foot;
        };
        int base = feature == Feature.RUBBLE ? TrenchWorks.bottom(0) : feature == Feature.RAMPART ? OLD_GROUND : TrenchWorks.CLAY;
        return new Part(place + "/" + name, place, feature, Era.ROMAN, top, base, List.copyOf(line), half);
    }

    private int[] wallTop(String name) {
        return switch (place) {
            case "Barrack footings" -> LIFTS_THE_TURF;
            case "Gate road" -> GATE_TOWER;
            case "Old hall" -> ONLY_A_FEW_STONES;
            case "Old field wall" -> name.startsWith("older") ? OLDER_WALL : new int[] {5, 8}; // the foot of the one still standing
            default -> name.startsWith("barn") ? BARN : name.contains("cross") || name.contains("corridor") ? INNER_WALL : PALE_IN_THE_GRASS;
        };
    }

    private static int from(int[] range, SplittableRandom dice) {
        return range[0] + dice.nextInt(range[1] - range[0] + 1);
    }

    private void band(String name, Feature feature, float ax, float az, float bx, float bz, float half) {
        parts.add(part(name, feature, List.of(at(ax, az), at(bx, bz)), half));
    }

    private void wall(String name, float ax, float az, float bx, float bz) {
        band(name, Feature.WALL, ax, az, bx, bz, WALL);
    }

    /** Four walls: the long pair run right through the corners and the short pair stand between them. */
    private void shell(float hx, float hz) {
        box("wall", 0, 0, hx, hz);
    }

    private void box(String name, float cx, float cz, float hx, float hz) {
        wall(name + ".north", cx - hx - WALL, cz - hz, cx + hx + WALL, cz - hz);
        wall(name + ".south", cx - hx - WALL, cz + hz, cx + hx + WALL, cz + hz);
        wall(name + ".west", cx - hx, cz - hz + WALL, cx - hx, cz + hz - WALL);
        wall(name + ".east", cx + hx, cz - hz + WALL, cx + hx, cz + hz - WALL);
    }

    /** Fills the space between walls whose middles run along these edges. */
    private void floor(String name, float x0, float z0, float x1, float z1) {
        band(name, Feature.FLOOR, x0 + WALL, (z0 + z1) / 2, x1 - WALL, (z0 + z1) / 2, (z1 - z0) / 2 - WALL);
    }

    private void fixture(String name, Feature feature, float x, float z, float turn) {
        float dx = FastMath.cos(turn) * feature.halfX;
        float dz = -FastMath.sin(turn) * feature.halfX;
        band(name, feature, x - dx, z - dz, x + dx, z + dz, feature.halfZ);
    }

    private void ditch(String name, List<Vector2f> line, float half) {
        parts.add(part(name, Feature.DITCH, line, half));
    }

    /** Something built beside a line in the world, facing along it. @param off how far to one side, south for a line running east */
    private void along(String name, List<Vector2f> line, float t, float off, Feature feature) {
        float left = t * Part.length(line);
        for (int i = 0; i + 1 < line.size(); i++) {
            Vector2f a = line.get(i);
            Vector2f b = line.get(i + 1);
            float length = a.distance(b);
            if (left <= length || i + 2 == line.size()) {
                TrenchSite axes = new TrenchSite(place, a.x, a.y, FastMath.atan2(a.y - b.y, b.x - a.x));
                parts.add(part(name, feature, List.of(axes.toWorld(left - feature.halfX, off), axes.toWorld(left + feature.halfX, off)), feature.halfZ));
                return;
            }
            left -= length;
        }
    }

    /** @param gap half the angle left open on the east side, in radians */
    private List<Vector2f> ring(float cx, float cz, float r, float gap) {
        List<Vector2f> line = new ArrayList<>();
        int steps = 40;
        for (int i = 0; i <= steps; i++) {
            float a = gap + (FastMath.TWO_PI - 2 * gap) * i / steps;
            line.add(at(cx + r * FastMath.cos(a), cz + r * FastMath.sin(a)));
        }
        return line;
    }

    /**
     * Once round a rounded box, but for a gap in its south side.
     *
     * @param swap gives the box a quarter turn, which puts the gap in the east side
     */
    private List<Vector2f> outline(float hx, float hz, float r, float gapAt, float gapHalf, boolean swap) {
        List<Vector2f> line = new ArrayList<>();
        line.add(new Vector2f(gapAt + gapHalf, hz));
        for (int corner = 0; corner < 4; corner++) {
            float cx = (corner < 2 ? 1 : -1) * (hx - r);
            float cz = (corner == 0 || corner == 3 ? 1 : -1) * (hz - r);
            for (int i = 0; i <= 6; i++) {
                float a = FastMath.HALF_PI * (1 - corner - i / 6f);
                line.add(new Vector2f(cx + r * FastMath.cos(a), cz + r * FastMath.sin(a)));
            }
        }
        line.add(new Vector2f(gapAt - gapHalf, hz));
        return line.stream().map(p -> swap ? at(p.y, p.x) : at(p.x, p.y)).toList();
    }

    // --- what was dropped -------------------------------------------------------------------------

    /** Small things and broken pots wherever people lived or passed, spread evenly but never in rows. */
    List<Deposit> deposits(List<Part> built) {
        List<Part> solid = built.stream().filter(p -> EnumSet.of(Feature.WALL, Feature.MOSAIC, Feature.HEARTH, Feature.KILN).contains(p.feature())).toList();
        List<Deposit> all = new ArrayList<>();
        for (Layer layer : Layer.values()) {
            int cells = (int) (ACROSS / FIND_GRID);
            for (int i = 0; i < cells; i++) {
                for (int j = 0; j < cells; j++) {
                    small(layer, i, j, solid, all);
                }
            }
            cells = (int) (ACROSS / POT_GRID);
            for (int i = 0; i < cells; i++) {
                for (int j = 0; j < cells; j++) {
                    pot(layer, i, j, solid, all);
                }
            }
        }
        all.replaceAll(d -> settle(d, built.stream().filter(p -> p.distance(d.x(), d.z()) < WITHIN_REACH).toList()));
        return all;
    }

    /**
     * Lets something dropped come to rest: by a fire, in a ditch, along a road or at the gate, but never inside a
     * wall or under a floor nobody has broken. Its id stays, whatever becomes of it.
     */
    private Deposit settle(Deposit d, List<Part> near) {
        SplittableRandom dice = dice(d.id() + "/settled");
        boolean sherd = !d.group().isEmpty(); // the pieces of one pot stay together
        boolean stirred = d.layer() == Layer.TOPSOIL;
        Specimen specimen = d.specimen();
        double older = dice.nextDouble();
        Era era = dice.nextDouble() < DRAGGED_FROM_ROME ? Era.ROMAN : Era.MEDIEVAL;
        long draw = dice.nextLong();
        if (stirred && !sherd && older < DRAGGED_UP) {
            specimen = Specimen.of(catalog.draw(Set.of(era), new Random(draw)), specimen.grain(), 0);
        }
        Vector2f dropped = new Vector2f(d.x(), d.z());
        List<Part> busy = near.stream().filter(p -> isBusy(p, dropped)).toList();
        boolean gathers = dice.nextDouble() < (stirred ? GATHERS_STIRRED : GATHERS) && !sherd && !busy.isEmpty();
        Vector2f rest = null;
        for (int i = 0; i < 60 && rest == null; i++) { // spiralling out, so that it goes no further than it must
            float turn = 2.4f * i + (float) (d.x() * 7.1 + d.z() * 3.7);
            float out = WITHIN_REACH * FastMath.sqrt(i / 60f);
            Vector2f p = new Vector2f(d.x() + out * FastMath.cos(turn), d.z() + out * FastMath.sin(turn));
            Anomaly a = zones.anomalyAt(p.x, p.y);
            if (a != null && d.id().startsWith(TrenchSites.key(zones, a) + "/") && near.stream().noneMatch(s -> isInTheWay(s, p))
                    && (!gathers || busy.stream().anyMatch(b -> isBusy(b, p) && isBeside(b, p)))) {
                rest = p;
            }
            if (rest == null && i == 59 && gathers) { // nowhere to gather after all
                gathers = false;
                i = -1;
            }
        }
        Vector2f at = rest == null ? dropped : rest;
        int depth = d.depthCm();
        if (!stirred && near.stream().anyMatch(p -> p.feature() == Feature.DITCH && p.covers(at.x, at.y))) { // the first in lies lowest
            depth = d.layer() == Layer.ROMAN ? 68 + dice.nextInt(12) : 38 + dice.nextInt(16);
        }
        for (Part p : near) {
            if ((p.feature() == Feature.FLOOR || p.feature() == Feature.ROAD || p.feature() == Feature.MOSAIC) && p.distance(at.x, at.y) < 0.05f) {
                depth = Math.min(depth, p.depthCm() - 1 - dice.nextInt(p.feature() == Feature.ROAD ? 2 : 8)); // dropped on it, not under it
            }
        }
        return new Deposit(d.id(), d.group(), specimen, d.layer(), at.x, at.y, Math.max(depth, d.layer() == Layer.ROMAN ? TrenchWorks.bottom(1) : depth));
    }

    /** Where people sat, dumped things, walked, or stood about waiting. */
    private static boolean isBusy(Part p, Vector2f at) {
        return switch (p.feature()) {
            case HEARTH, KILN, DITCH, ROAD -> true;
            case WALL -> p.place().equals("Gate road");
            default -> false;
        } && p.distance(at.x, at.y) < WITHIN_REACH;
    }

    private static boolean isBeside(Part busy, Vector2f at) {
        float d = busy.distance(at.x, at.y);
        return switch (busy.feature()) {
            case DITCH -> d < 0.05f;
            case ROAD -> Math.abs(d) < 0.35f;
            default -> d < 0.8f;
        };
    }

    private static boolean isInTheWay(Part p, Vector2f at) {
        return switch (p.feature()) {
            case WALL, FACING, RAMPART, HEARTH, KILN -> p.distance(at.x, at.y) < 0.10f;
            default -> false;
        };
    }

    private void small(Layer layer, int i, int j, List<Part> solid, List<Deposit> all) {
        String cell = layer.name() + "/" + i + "." + j;
        SplittableRandom dice = dice(cell);
        Vector2f p = new Vector2f(WEST + (i + 0.05f + 0.9f * (float) dice.nextDouble()) * FIND_GRID,
                NORTH + (j + 0.05f + 0.9f * (float) dice.nextDouble()) * FIND_GRID);
        Anomaly a = zones.anomalyAt(p.x, p.y);
        if (a == null || layer == Layer.ROMAN && underStone(p, solid)) {
            return;
        }
        long grain = dice.nextLong();
        ArtefactDefinition d = catalog.draw(layer.eras, new Random(dice.nextLong()));
        all.add(new Deposit(TrenchSites.key(zones, a) + "/" + cell, "", Specimen.of(d, grain, 0), layer, p.x, p.y, depth(layer, dice)));
    }

    private void pot(Layer layer, int i, int j, List<Part> solid, List<Deposit> all) {
        String cell = layer.name() + "/pot" + i + "." + j;
        SplittableRandom dice = dice(cell);
        List<Vessel> pots = catalog.vessels().stream().filter(v -> layer.eras.contains(v.era())).toList();
        Vector2f middle = new Vector2f(WEST + (i + (float) dice.nextDouble()) * POT_GRID, NORTH + (j + (float) dice.nextDouble()) * POT_GRID);
        if (dice.nextDouble() >= POTTERY_CHANCE[layer.ordinal()] || pots.isEmpty()) {
            return;
        }
        Anomaly a = zones.anomalyAt(middle.x, middle.y);
        if (a == null) {
            return;
        }
        Vessel vessel = pots.get(dice.nextInt(pots.size()));
        List<Integer> pieces = new ArrayList<>(IntStream.range(0, Vessel.PIECES).boxed().toList());
        Collections.shuffle(pieces, new Random(dice.nextLong()));
        int count = FEWEST_SHERDS + dice.nextInt(MOST_SHERDS - FEWEST_SHERDS + 1);
        long grain = dice.nextLong();
        ConditionGrade condition = Specimen.of(catalog.sherd(vessel, 0), grain, 0).condition(); // one pot, one history
        String group = TrenchSites.key(zones, a) + "/" + cell;
        List<Vector2f> laid = new ArrayList<>();
        for (int k = 0; k < count; k++) {
            Vector2f at = middle;
            float clearest = -1;
            for (int attempt = 0; attempt < 14; attempt++) { // the ploughs and worms have spread them out
                float turn = FastMath.TWO_PI * (float) dice.nextDouble();
                float out = STREWN * FastMath.sqrt((float) dice.nextDouble());
                Vector2f p = middle.add(new Vector2f(out * FastMath.cos(turn), out * FastMath.sin(turn)));
                float gap = (float) laid.stream().mapToDouble(p::distance).min().orElse(9);
                if (gap > clearest && !(layer == Layer.ROMAN && underStone(p, solid))) {
                    clearest = gap;
                    at = p;
                }
            }
            laid.add(at);
            ArtefactDefinition d = catalog.sherd(vessel, pieces.get(k));
            all.add(new Deposit(group + "#" + pieces.get(k), group, new Specimen(d, condition, Specimen.of(d, grain, k + 1).grain()), layer,
                    at.x, at.y, depth(layer, dice)));
        }
    }

    private static boolean underStone(Vector2f p, List<Part> solid) {
        return solid.stream().anyMatch(s -> s.distance(p.x, p.y) < 0.06f);
    }

    private static int depth(Layer layer, SplittableRandom dice) {
        return Math.round(100 * (layer.ordinal() + 0.2f + 0.6f * (float) dice.nextDouble()) * TrenchWorks.LAYER_DEPTH) + 3;
    }

    // --- dice --------------------------------------------------------------------------------------

    private SplittableRandom dice(String what) {
        return new SplittableRandom(new SplittableRandom(seed ^ (what.hashCode() * 131L + 0x2F) * 0xA24BAED4963EE407L).nextLong());
    }

    private float between(float from, float to) {
        return from + (to - from) * (float) rnd.nextDouble();
    }

    private boolean chance(float of) {
        return rnd.nextDouble() < of;
    }
}
