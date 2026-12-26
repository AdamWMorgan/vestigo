package game.ui;

import com.jme3.math.FastMath;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import game.artefact.BuriedArtefact;
import game.artefact.Feature;
import game.artefact.FindLog;
import game.artefact.MaterialClass;
import game.land.Deposit;
import game.land.LandPlan;
import game.land.Part;
import game.mystery.Casebook;
import game.people.People;
import game.trench.Trench;
import game.trench.Trenches;
import game.world.Anomaly;
import game.world.TrenchSite;
import game.world.TrenchSites;
import game.world.Valley;
import game.world.Years;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static game.world.Noise.fbm;
import static game.world.Noise.hash;
import static game.world.Noise.lerp;
import static game.world.Noise.smooth;

/**
 * Draws the estate map: the meadow in ink on old parchment, or the same ground as a survey aircraft
 * would see it. North is up. What lies under the turf is only ever inked in from cleaned finds.
 */
final class EstateMap {
    static final int W = 1290;
    static final int H = 900;
    static final int SIDE_X = 1034;
    static final int SIDE_W = 220;
    static final RoundRectangle2D SURVEY_BUTTON = new RoundRectangle2D.Float(SIDE_X, 762, SIDE_W, 50, 16, 16);

    /** Asking for a trench and agreeing to pay sit apart, so a double click never spends anything. */
    static final Rectangle2D ASK_BUTTON = new Rectangle2D.Float(SIDE_X, 700, SIDE_W, 46);
    static final Rectangle2D PAY_BUTTON = new Rectangle2D.Float(SIDE_X, 640, SIDE_W, 46);

    /**
     * What the player has picked out or drawn on the survey.
     *
     * @param site     where a trench would go or already is
     * @param trouble  why it cannot go there, or null
     * @param place    what finds have shown it to be, or null while nobody can say
     * @param trench   the trench already there, or null
     * @param familiar some of this ground has been dug before
     * @param asking   waiting to hear whether to pay
     */
    record Enquiry(TrenchSite site, TrenchSites.Trouble trouble, String place, Trench trench, boolean familiar, int price, int purse,
                   boolean asking) {
        boolean canOpen() {
            return trouble == null && trench == null && purse >= price;
        }
    }

    private static final Color TURF = new Color(0x5F9440);
    private static final float WEST = -92;
    private static final float NORTH = -90;
    private static final float ACROSS = 184;
    private static final float DOWN = 156;
    /** Design units per metre. */
    private static final float U = 5.3f;
    private static final float LEFT = 34;
    private static final float TOP = 32;
    private static final Rectangle2D SHEET = new Rectangle2D.Float(LEFT, TOP, ACROSS * U, DOWN * U);

    /** A find this close to an anomaly, in metres, says something about it. */
    private static final float NEARBY = 3;
    /** That many telling finds and the place has a name. */
    private static final int NAMED_AT = 3;

    /** Metres between survey readings. */
    private static final float PULSE = 0.25f;
    /** Metres over which the edge of something fades out: a stone wall just under the turf, and anything far below it. */
    private static final float CRISP = 0.12f;
    private static final float SOFT = 0.85f;

    private static final float CLOSEST = 6;

    private static final Color WATER = new Color(0x7F9AA0);
    private static final Color SEPIA = new Color(0x6A3A20);
    /** Floors and ditches first, so that walls and hearths are drawn over them. */
    private static final Comparator<Part> BOTTOM_UP = Comparator.comparing(p -> List.of(Feature.RUBBLE, Feature.RAMPART, Feature.DITCH, Feature.ROAD,
            Feature.FLOOR, Feature.FACING, Feature.WALL).indexOf(p.feature()) & 0xFF);
    /** Colours nothing else on the map has, for test runs. */
    private static final Map<Feature, Color> TESTING = Map.of(Feature.WALL, new Color(0xD01F1F), Feature.FLOOR, new Color(0xF2C230),
            Feature.ROAD, new Color(0x8D8D8D), Feature.DITCH, new Color(0x2F62C9), Feature.MOSAIC, new Color(0xC53BC0),
            Feature.HEARTH, new Color(0xFF7A00), Feature.KILN, new Color(0x7A2BE0), Feature.RAMPART, new Color(0xA9C27A),
            Feature.FACING, new Color(0x7A1010), Feature.RUBBLE, new Color(0xE3C9B4));
    private static final Color[] DOTS = {new Color(0x2E8B3A), new Color(0x17AFAF), new Color(0x101010)};

    private final Valley valley;
    private Years years;
    private CompletableFuture<BufferedImage> parchment;
    private final LandPlan plan;
    /** How much larger than the whole sheet things are drawn, and which corner of the land that shows. */
    private float zoom = 1;
    private float west = WEST;
    private float north = NORTH;
    /** Flown once, in the background: a quarter of a million height readings take a moment. */
    private final CompletableFuture<BufferedImage> survey;

    /** Make one only when any save has been restored, so that the survey sees what was found before. */
    EstateMap(Valley valley, LandPlan plan, Years years) {
        this.valley = valley;
        age(years);
        this.plan = plan;
        List<Part> parts = List.copyOf(plan.parts());
        this.survey = CompletableFuture.supplyAsync(() -> fly(parts));
    }

    /** The sheet as it is by this season, and the trees and wall as they stand now. */
    void age(Years years) {
        if (years != this.years) {
            this.years = years;
            parchment = CompletableFuture.supplyAsync(() -> parchment(years));
        }
    }

    /** Where things lie on the whole sheet, before anyone looks closer. */
    private static float mapX(float x) {
        return LEFT + (x - WEST) * U;
    }

    private static float mapY(float z) {
        return TOP + (z - NORTH) * U;
    }

    /** Where things lie on the sheet as it is shown now. */
    float sheetX(float x) {
        return LEFT + (x - west) * U * zoom;
    }

    float sheetY(float z) {
        return TOP + (z - north) * U * zoom;
    }

    static boolean onSheet(float x, float y) {
        return SHEET.contains(x, y);
    }

    /** Design units to a metre, as shown now. */
    float metre() {
        return U * zoom;
    }

    /** Looks closer, or from further off, without moving the spot under this point of the sheet. @return false if nothing changed */
    boolean zoom(float x, float y, float factor) {
        float next = Math.clamp(zoom * factor, 1, CLOSEST);
        if (next == zoom || !SHEET.contains(x, y)) {
            return false;
        }
        float wx = west + (x - LEFT) / (U * zoom);
        float wz = north + (y - TOP) / (U * zoom);
        zoom = next;
        look(wx - (x - LEFT) / (U * zoom), wz - (y - TOP) / (U * zoom));
        return true;
    }

    /** Slides the land along under the cursor, by so many design units. */
    void slide(float dx, float dy) {
        look(west - dx / (U * zoom), north - dy / (U * zoom));
    }

    void wholeSheet() {
        zoom = 1;
        look(WEST, NORTH);
    }

    private void look(float toWest, float toNorth) {
        west = Math.clamp(toWest, WEST, WEST + ACROSS * (1 - 1 / zoom));
        north = Math.clamp(toNorth, NORTH, NORTH + DOWN * (1 - 1 / zoom));
    }

    /** Lines grow thicker close up, but not as fast as what they surround. */
    private BasicStroke pen(float width) {
        return pen(width, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_MITER);
    }

    private BasicStroke pen(float width, int cap, int join) {
        return new BasicStroke(width / FastMath.pow(zoom, 0.75f), cap, join);
    }

    private BasicStroke pen(float width, int cap, int join, float limit, float[] dash, float phase) {
        float k = FastMath.pow(zoom, 0.75f);
        float[] shorter = dash.clone();
        for (int i = 0; i < dash.length; i++) {
            shorter[i] /= k;
        }
        return new BasicStroke(width / k, cap, join, limit, shorter, phase);
    }

    /** A little drawing of something uncovered, in sheet coordinates. */
    record Mark(Feature feature, float x, float y) {
    }

    /** One for each kind of thing in each group of trenches, in rows beside them and clear of the pins standing in it. */
    List<Mark> marks(List<Trench> trenches, List<FindLog.Discovery> discoveries) {
        List<Mark> marks = new ArrayList<>();
        for (List<TrenchSite> group : TrenchSites.sideBySide(trenches.stream().map(Trench::site).toList())) {
            float x = 0;
            float z = 0;
            for (TrenchSite t : group) { // to the right of the whole group, level with the one furthest that way
                float right = t.x() + t.halfX() * FastMath.abs(FastMath.cos(t.yaw())) + t.halfZ() * FastMath.abs(FastMath.sin(t.yaw()));
                if (t == group.get(0) || right > x) {
                    x = right;
                    z = t.z();
                }
            }
            int n = 0;
            for (Feature f : Feature.values()) {
                if (discoveries.stream().anyMatch(d -> d.feature() == f && group.stream().anyMatch(t -> d.trenches().contains(t.name())))) {
                    marks.add(new Mark(f, sheetX(x) + 17 + n % 3 * 26, sheetY(z) + 12 + n / 3 * 26));
                    n++;
                }
            }
        }
        return marks;
    }

    /** How sure we are of a place, from 0 (never heard of it) to 1 (it has a name). */
    static float certainty(Anomaly place, List<FindLog.Entry> entries) {
        long telling = entries.stream().filter(e -> e.isCleaned() && tells(e, place)).count();
        return Math.min(1, telling / (float) NAMED_AT);
    }

    static boolean tells(FindLog.Entry find, Anomaly place) {
        return !find.isKeepsake() && place.distance(find.x(), find.z()) <= NEARBY;
    }

    /** The spot on the land under a point on the sheet, or null off the edge of it. */
    Vector2f land(float x, float y) {
        return SHEET.contains(x, y) ? new Vector2f(west + (x - LEFT) / (U * zoom), north + (y - TOP) / (U * zoom)) : null;
    }

    /**
     * @param people  everyone who has had the detector: each marks the map with their own pen
     * @param enquiry what is picked out on the survey, or null
     * @param cases    the places somebody has wondered about
     * @param buried   what to give away while testing; empty in a real game
     * @param planned  whether to give away the whole plan of the land as well
     */
    void paint(Graphics2D g, boolean surveyed, People people, Enquiry enquiry, List<Trench> trenches, List<FindLog.Discovery> discoveries, List<FindLog.Entry> entries,
               List<Casebook.Case> cases, List<BuriedArtefact> buried, boolean planned, boolean testing, Vector3f feet, float yaw) {
        Style.card(g, W, H, 1);
        Shape clip = g.getClip();
        g.clip(SHEET);
        AffineTransform flat = g.getTransform();
        g.translate(LEFT, TOP);
        g.scale(zoom, zoom);
        g.translate(-LEFT - (west - WEST) * U, -TOP - (north - NORTH) * U);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(parchment.join(), (int) LEFT, (int) TOP, (int) (ACROSS * U) + 1, (int) (DOWN * U) + 1, null);
        if (surveyed) {
            g.drawImage(survey.join(), (int) LEFT, (int) TOP, (int) (ACROSS * U) + 1, (int) (DOWN * U) + 1, null);
        }
        stream(g, surveyed);
        tracks(g, surveyed);
        if (!surveyed) {
            trees(g);
        }
        wall(g);
        fence(g);
        for (Anomaly place : valley.zones().all()) {
            float sure = certainty(place, entries);
            if (sure > 0) {
                ink(g, place, sure);
            }
        }
        if (planned) {
            giveAway(g);
        }
        for (Trench t : trenches) {
            if (surveyed && t.isBackfilled()) {
                scar(g, t);
            } else {
                trench(g, t);
            }
        }
        uncovered(g, trenches, discoveries);
        bench(g);
        g.setTransform(flat); // from here on, everything keeps its size however close we look
        marks(trenches, discoveries).forEach(m -> FeatureSketch.mark(g, m.feature, m.x, m.y));
        if (enquiry != null && enquiry.trench != null) {
            pickedOut(g, enquiry.site);
        }
        Font small = Style.font(Font.ITALIC, 17);
        lettered(g, "Ford", sheetX(valley.streamX(Valley.FORD_Z)) + 34, sheetY(Valley.FORD_Z) - 14, small, Style.FADED);
        lettered(g, "Gate", sheetX(Valley.GATE.x) + 24 + 10 * zoom, sheetY(Valley.GATE.y) + 17, small, Style.FADED);
        lettered(g, "Bench", sheetX(Valley.BENCH.x) - 6, sheetY(Valley.BENCH.y) - 5 - 12 * zoom, small, Style.FADED);
        for (BuriedArtefact b : buried) {
            arrow(g, sheetX(b.x), sheetY(b.z), b.definition.material());
        }
        for (FindLog.Entry e : entries) {
            if (e.isCleaned()) {
                pin(g, sheetX(e.x()), sheetY(e.z()), e.isReturned() || e.isLeft() ? TURF : new Color(e.definition().material().accent), e.isSold(),
                        Hand.of(people.all(), people.during(e.season())).mark());
            }
        }
        for (Anomaly place : valley.zones().all()) {
            String key = TrenchSites.key(valley.zones(), place);
            Casebook.Case thought = cases.stream().filter(c -> c.place().equals(key) && c.answer() != null).findFirst().orElse(null);
            if (certainty(place, entries) >= 1 || thought != null) {
                name(g, place, certainty(place, entries) >= 1, thought == null ? "" : thought.answer().onMap(),
                        thought == null ? null : Hand.of(people.all(), thought.by()));
            }
        }
        you(g, sheetX(feet.x), sheetY(feet.z), yaw);
        g.setClip(clip);
        g.setStroke(new BasicStroke(1.4f));
        g.setColor(Style.alpha(Style.INK, 0.55f));
        g.draw(SHEET);
        g.setStroke(new BasicStroke(0.8f));
        g.draw(new Rectangle2D.Float(LEFT + 5, TOP + 5, ACROSS * U - 10, DOWN * U - 10));
        margin(g, surveyed, enquiry, entries, testing, Hand.of(people.all(), people.all().size() - 1).mark());
    }

    // --- paper and survey ----------------------------------------------------------------

    /**
     * Blotched, folded twice each way, and browned towards the edges by other people's thumbs. The years turn it
     * yellower, spot it, and add folds wherever somebody was in a hurry, but it always stays pale enough to read.
     */
    private static BufferedImage parchment(Years years) {
        int w = (int) (ACROSS * 3);
        int h = (int) (DOWN * 3);
        BufferedImage paper = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        float old = years.yellowed();
        int salt = (int) (years.seed() ^ years.seed() >>> 32) & 0xFFFF;
        int folds = years.creases();
        float[][] lines = new float[folds][]; // a point on each new fold, and the way across it
        for (int k = 0; k < folds; k++) {
            float slant = k % 3 == 2 ? 0.55f + 0.5f * hash(k, 1, salt) : 0.16f * (hash(k, 1, salt) - 0.5f); // every third across a corner
            float turn = slant + (k % 2 == 0 ? 0 : FastMath.HALF_PI);
            lines[k] = new float[] {w * (0.12f + 0.76f * hash(k, 2, salt)), h * (0.12f + 0.76f * hash(k, 3, salt)), FastMath.cos(turn), FastMath.sin(turn)};
        }
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float age = 0.75f * fbm(x * 0.011f, y * 0.011f, 4, 611) + 0.10f * hash(x, y, 613);
                float edge = Math.min(Math.min(x, w - x), Math.min(y, h - y)) / 60f + (fbm(x * 0.03f, y * 0.03f, 3, 617) - 0.5f);
                float worn = (0.34f + 0.20f * old) * (1 - smooth(0, 1.1f + 0.7f * old, edge));
                float fold = Math.max(crease(x, w / 3f, y), Math.max(crease(x, w * 2 / 3f, y), crease(y, h / 2f, x)));
                for (float[] l : lines) {
                    float across = (x - l[0]) * l[2] + (y - l[1]) * l[3];
                    if (Math.abs(across) < 14) {
                        float along = (y - l[1]) * l[2] - (x - l[0]) * l[3];
                        fold = Math.max(fold, crease(across, 0, along + l[0]) * smooth(0.18f, 0.42f, fbm(along * 0.012f, l[1], 2, 621)));
                    }
                }
                float spots = old <= 0 ? 0 : 0.20f * old * smooth(0.80f, 0.92f, fbm(x * 0.17f, y * 0.17f, 2, salt + 623));
                float dark = Math.min(1, Math.max(0, age - 0.22f) * 0.42f + worn + fold + spots);
                int r = Math.round(lerp(0xF3 - 6 * old, 0x8A, dark));
                int g = Math.round(lerp(0xE4 - 18 * old, 0x62, dark));
                int b = Math.round(lerp(0xC2 - 46 * old, 0x36, dark));
                paper.setRGB(x, y, r << 16 | g << 8 | b);
            }
        }
        return paper;
    }

    private static float crease(float at, float line, float along) {
        float off = at - line - 1.5f * (fbm(along * 0.02f, line, 2, 619) - 0.5f);
        return 0.17f * FastMath.exp(-off * off / 3) - 0.09f * FastMath.exp(-(off - 3) * (off - 3) / 5);
    }

    /** Light from the north-west over the bare ground, with doubtful patches where the readings disagree. */
    private BufferedImage fly(List<Part> parts) {
        int w = Math.round(ACROSS / PULSE);
        int h = Math.round(DOWN / PULSE);
        int rim = 42;
        double[][] sums = new double[h + 2 * rim + 1][w + 2 * rim + 1]; // everything north-west of each corner
        for (int j = 0; j < h + 2 * rim; j++) {
            for (int i = 0; i < w + 2 * rim; i++) {
                float y = valley.height(WEST + (i - rim + 0.5f) * PULSE, NORTH + (j - rim + 0.5f) * PULSE);
                sums[j + 1][i + 1] = y + sums[j][i + 1] + sums[j + 1][i] - sums[j][i];
            }
        }
        // Height above the surroundings, slightly blurred: the hills drop out and small bumps remain.
        int reach = 3;
        float[][] ground = new float[h + 2 * reach][w + 2 * reach];
        for (int j = 0; j < ground.length; j++) {
            for (int i = 0; i < ground[j].length; i++) {
                ground[j][i] = mean(sums, i + rim - reach, j + rim - reach, 2)
                        - mean(sums, i + rim - reach, j + rim - reach, rim - reach - 1);
            }
        }
        Vector3f light = new Vector3f(-0.55f, 0.62f, -0.55f).normalizeLocal();
        float[][] traces = traces(parts, w, h);
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        float across = 2 * reach * PULSE / 3.2f; // relief exaggerated about three times
        Vector3f normal = new Vector3f();
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                float east = ground[j + reach][i + 2 * reach] - ground[j + reach][i];
                float south = ground[j + 2 * reach][i + reach] - ground[j][i + reach];
                normal.set(-east, across, -south).normalizeLocal();
                float lit = normal.dot(light) - light.y;
                float x = WEST + (i + 0.5f) * PULSE;
                float z = NORTH + (j + 0.5f) * PULSE;
                float grain = 0.05f * (hash(i, j, 641) - 0.5f);
                float shade = 0.20f - lit * 1.25f + 0.40f * traces[j][i] + grain;
                image.setRGB(i, j, shade > 0
                        ? Math.round(255 * Math.min(0.80f, shade)) << 24 | 0x3E3428
                        : Math.round(255 * Math.min(0.65f, -shade)) << 24 | 0xFFF8E4);
            }
        }
        return image;
    }

    /** Average over a square of cells reaching {@code r} each way. */
    private static float mean(double[][] sums, int i, int j, int r) {
        double total = sums[j + r + 1][i + r + 1] - sums[j - r][i + r + 1] - sums[j + r + 1][i - r] + sums[j - r][i - r];
        return (float) (total / ((2 * r + 1) * (2 * r + 1)));
    }

    /** How strongly each kind of thing shows through the turf. */
    private static float strength(Feature f) {
        return switch (f) {
            case WALL, FACING -> 1;
            case MOSAIC, HEARTH, KILN -> 0.95f;
            case DITCH -> 0.9f;
            case ROAD -> 0.7f;
            case FLOOR -> 0.45f;
            case RAMPART, RUBBLE -> 0.3f;
        };
    }

    /** How sharply it does: stone more than soil, and the nearer the turf the sharper. 0 = crisp, 1 = as soft as anything gets. */
    private static float softness(Part p) {
        float deep = smooth(12, 62, p.depthCm());
        return switch (p.feature()) {
            case DITCH, RAMPART, RUBBLE -> 0.45f + 0.55f * deep;
            default -> deep;
        };
    }

    /**
     * What is really down there, and exactly where: 0 to 1. All the doubt is in how blurred it is, how faint, and
     * which stretches of it the readings have missed.
     */
    private static float[][] traces(List<Part> parts, int w, int h) {
        float[][] traces = new float[h][w];
        for (Part p : parts) {
            float soft = softness(p);
            float blur = lerp(CRISP, SOFT, soft);
            float strength = strength(p.feature()) * lerp(1, 0.55f, soft);
            float west = Float.MAX_VALUE;
            float north = Float.MAX_VALUE;
            float east = -Float.MAX_VALUE;
            float south = -Float.MAX_VALUE;
            for (Vector2f at : p.line()) {
                west = Math.min(west, at.x);
                east = Math.max(east, at.x);
                north = Math.min(north, at.y);
                south = Math.max(south, at.y);
            }
            float reach = p.half() + blur;
            int toJ = Math.min(h - 1, (int) ((south + reach - NORTH) / PULSE) + 1);
            int toI = Math.min(w - 1, (int) ((east + reach - WEST) / PULSE) + 1);
            for (int j = Math.max(0, (int) ((north - reach - NORTH) / PULSE) - 1); j <= toJ; j++) {
                for (int i = Math.max(0, (int) ((west - reach - WEST) / PULSE) - 1); i <= toI; i++) {
                    float x = WEST + (i + 0.5f) * PULSE;
                    float z = NORTH + (j + 0.5f) * PULSE;
                    float d = p.distance(x, z);
                    if (d < blur) {
                        float missed = smooth(0.3f, 0.65f, fbm(x * 0.15f, z * 0.15f, 3, 637));
                        float speckled = p.feature() == Feature.RUBBLE ? 0.5f + hash(i / 2, j / 2, 641) : 1;
                        float shows = strength * speckled * (1 - smooth(-blur, blur, d)) * lerp(lerp(0.65f, 0.05f, Math.min(1, 1.6f * soft)), 1, missed);
                        traces[j][i] = Math.max(traces[j][i], shows);
                    }
                }
            }
        }
        return traces;
    }

    // --- what anyone can see ----------------------------------------------------------------

    private void stream(Graphics2D g, boolean surveyed) {
        Path2D water = new Path2D.Float();
        Path2D far = new Path2D.Float();
        for (int side = -1; side <= 1; side += 2) {
            Path2D bank = side < 0 ? water : far;
            for (float z = NORTH - 2; z <= NORTH + DOWN + 2; z += 1.5f) {
                float at = side < 0 ? z : 2 * NORTH + DOWN - z; // back up the other bank
                float slope = valley.streamX(at + 0.5f) - valley.streamX(at - 0.5f);
                float half = valley.streamHalfWidth(at) * FastMath.sqrt(1 + slope * slope);
                line(bank, mapX(valley.streamX(at) + side * half), mapY(at));
            }
        }
        water.append(far, true);
        water.closePath();
        g.setColor(Style.alpha(WATER, surveyed ? 0.35f : 0.55f));
        g.fill(water);
        g.setStroke(pen(1.5f));
        g.setColor(Style.alpha(new Color(0x3F5A60), 0.8f));
        g.draw(water);
        g.setStroke(pen(0.9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(Style.alpha(new Color(0x3F5A60), 0.5f));
        for (int i = 0; i < 40; i++) { // a few strokes of current
            float z = NORTH + (i + hash(i, 1, 643)) * DOWN / 40;
            float off = (hash(i, 2, 643) - 0.5f) * 1.2f * valley.streamHalfWidth(z);
            Path2D ripple = new Path2D.Float();
            for (float s = 0; s < 3.6f; s += 0.6f) {
                line(ripple, mapX(valley.streamX(z + s) + off), mapY(z + s));
            }
            g.draw(ripple);
        }
    }

    private void tracks(Graphics2D g, boolean surveyed) {
        for (Vector2f[] track : Valley.TRACKS) {
            Path2D way = new Path2D.Float();
            line(way, mapX(track[0].x), mapY(track[0].y));
            for (int i = 1; i < track.length - 1; i++) { // rounded through the corners, as feet do
                Vector2f mid = track[i].add(track[i + 1]).multLocal(0.5f);
                way.quadTo(mapX(track[i].x), mapY(track[i].y), mapX(mid.x), mapY(mid.y));
            }
            Vector2f end = track[track.length - 1];
            way.lineTo(mapX(end.x), mapY(end.y));
            g.setColor(Style.alpha(new Color(0xC69A62), surveyed ? 0.25f : 0.55f));
            g.setStroke(new BasicStroke(9, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
            g.draw(way);
            g.setColor(Style.alpha(Style.INK, 0.65f));
            Shape edges = new BasicStroke(10, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND).createStrokedShape(way);
            g.setStroke(pen(1.1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1, new float[] {7, 4}, 0));
            g.draw(edges);
        }
    }

    private void trees(Graphics2D g) {
        for (Years.Tree t : years.trees()) {
            int i = t.kind();
            float cx = mapX(t.x());
            float cy = mapY(t.z());
            float r = 11 * t.scale() * (t.stage() == Years.Stage.ALIVE ? Math.max(0.35f, t.size()) : 1);
            if (t.stage() != Years.Stage.ALIVE) {
                felled(g, t, cx, cy, r);
                continue;
            }
            Path2D crown = new Path2D.Float();
            for (int k = 0; k <= 48; k++) {
                float a = k * FastMath.TWO_PI / 48;
                float q = r * (0.86f + 0.14f * Math.abs(FastMath.sin(a * 3.5f + i)));
                line(crown, cx + q * FastMath.cos(a), cy - r * 0.5f + q * 0.85f * FastMath.sin(a));
            }
            g.setColor(new Color(105, 122, 68, 95));
            g.fill(crown);
            g.setStroke(pen(1.2f));
            g.setColor(Style.alpha(Style.INK, 0.6f));
            g.draw(crown);
            g.draw(new Line2D.Float(cx, cy + r * 0.35f, cx, cy + r * 0.8f));
        }
    }

    /** A bare one, a trunk lying where it fell, or a stump. */
    private void felled(Graphics2D g, Years.Tree t, float cx, float cy, float r) {
        g.setStroke(pen(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(Style.alpha(Style.INK, 0.65f));
        if (t.stage() == Years.Stage.STUMP || t.stage() == Years.Stage.SAWN) {
            g.draw(new Ellipse2D.Float(cx - 3.5f, cy - 3, 7, 6));
            g.draw(new Ellipse2D.Float(cx - 1.4f, cy - 1.2f, 2.8f, 2.4f));
            return;
        }
        boolean down = t.stage() == Years.Stage.LYING;
        float dx = down ? FastMath.cos(t.yaw()) : 0;
        float dy = down ? -FastMath.sin(t.yaw()) : -1;
        float from = down ? 0 : -0.8f;
        g.draw(new Line2D.Float(cx + dx * from * r, cy + dy * from * r, cx + dx * 1.7f * r, cy + dy * 1.7f * r));
        for (int k = 0; k < 4; k++) { // bare branches, two on each side
            float at = 0.7f + 0.35f * (k / 2);
            float side = k % 2 == 0 ? 0.55f : -0.55f;
            g.draw(new Line2D.Float(cx + dx * at * r, cy + dy * at * r,
                    cx + (dx * (at + 0.45f) - dy * side) * r, cy + (dy * (at + 0.45f) + dx * side) * r));
        }
    }

    private void wall(Graphics2D g) {
        g.setStroke(pen(1));
        int n = 0;
        for (Vector2f[] run : Valley.WALL) {
            for (int i = 0; i + 1 < run.length; i++) {
                float length = run[i].distance(run[i + 1]);
                float turn = FastMath.atan2(run[i + 1].y - run[i].y, run[i + 1].x - run[i].x);
                for (float s = 0.6f; s < length; s += 1.35f) {
                    Vector2f p = new Vector2f().interpolateLocal(run[i], run[i + 1], s / length);
                    float size = 6 + 2.4f * hash(n, 3, 647) - 1.9f * years.sunk(p.x, p.y); // smaller marks where it has slumped
                    AffineTransform before = g.getTransform();
                    g.translate(mapX(p.x), mapY(p.y) + (hash(n++, 5, 647) - 0.5f) * 2);
                    g.rotate(turn);
                    float thick = Math.min(5.6f, size);
                    RoundRectangle2D stone = new RoundRectangle2D.Float(-size / 2, -thick / 2, size, thick, 4, 4);
                    g.setColor(new Color(0xB7AC95));
                    g.fill(stone);
                    g.setColor(Style.alpha(Style.INK, 0.75f));
                    g.draw(stone);
                    g.setTransform(before);
                }
            }
        }
    }

    private void fence(Graphics2D g) {
        g.setColor(Style.alpha(Style.INK, 0.8f));
        for (Vector2f[] run : Valley.FENCE) {
            for (int i = 0; i + 1 < run.length; i++) {
                g.setStroke(pen(1.2f));
                g.draw(new Line2D.Float(mapX(run[i].x), mapY(run[i].y), mapX(run[i + 1].x), mapY(run[i + 1].y)));
                float length = run[i].distance(run[i + 1]);
                g.setStroke(pen(1.8f));
                for (float s = 0; s <= length; s += 3.2f) {
                    Vector2f p = new Vector2f().interpolateLocal(run[i], run[i + 1], s / length);
                    g.draw(new Line2D.Float(mapX(p.x), mapY(p.y) - 4, mapX(p.x), mapY(p.y) + 3));
                }
            }
        }
        float x = mapX(Valley.GATE.x);
        float y = mapY(Valley.GATE.y);
        g.draw(new Rectangle2D.Float(x - 10, y - 5, 20, 8));
        g.draw(new Line2D.Float(x - 10, y + 3, x + 10, y - 5));
    }

    private void bench(Graphics2D g) {
        float x = mapX(Valley.BENCH.x);
        float y = mapY(Valley.BENCH.y);
        g.setColor(new Color(0x9A6B3C));
        g.fill(new Rectangle2D.Float(x - 9, y - 4, 18, 5));
        g.setColor(Style.INK);
        g.setStroke(pen(1.4f));
        g.draw(new Rectangle2D.Float(x - 9, y - 4, 18, 5));
        g.draw(new Line2D.Float(x - 7, y + 1, x - 7, y + 8));
        g.draw(new Line2D.Float(x + 7, y + 1, x + 7, y + 8));
        g.setColor(new Color(0xF0B547));
        g.fill(new Ellipse2D.Float(x + 4, y - 12, 7, 7));
        g.setColor(Style.INK);
        g.draw(new Ellipse2D.Float(x + 4, y - 12, 7, 7));
    }

    private static Vector2f onMap(Vector2f land) {
        return new Vector2f(mapX(land.x), mapY(land.y));
    }

    private static Path2D outline(TrenchSite site) {
        return FeatureSketch.outline(site, EstateMap::onMap);
    }

    private static Shape outline(Part part) {
        return FeatureSketch.shape(part, EstateMap::onMap, U);
    }

    private static Color colour(Feature f) {
        return switch (f) {
            case WALL, FACING -> new Color(0xE4DAC2);
            case RUBBLE -> new Color(0xB3A78F);
            case RAMPART -> new Color(0x8F8552);
            case FLOOR -> new Color(0xB9AB8C);
            case ROAD -> new Color(0x9F9A8C);
            case DITCH -> new Color(0x55483A);
            case MOSAIC, HEARTH, KILN -> new Color(0xC0623C);
        };
    }

    /** What the trowel has laid bare, true to shape, and only inside the trenches that show it. */
    private void uncovered(Graphics2D g, List<Trench> trenches, List<FindLog.Discovery> discoveries) {
        Shape clip = g.getClip();
        for (Trench t : trenches) {
            g.setClip(clip);
            g.clip(outline(t.site()));
            discoveries.stream().filter(d -> d.trenches().contains(t.site().name())).map(d -> plan.part(d.part())).sorted(BOTTOM_UP).forEach(p -> {
                Shape shape = outline(p);
                g.setColor(colour(p.feature()));
                g.fill(shape);
                g.setStroke(pen(0.8f));
                g.setColor(Style.alpha(Style.INK, 0.8f));
                g.draw(shape);
            });
        }
        g.setClip(clip);
    }

    /** For testing only: the whole plan of the land in plain colours, with a dot for everything dropped in it. */
    private void giveAway(Graphics2D g) {
        plan.parts().stream().sorted(BOTTOM_UP).forEach(p -> {
            Shape shape = outline(p);
            g.setColor(Style.alpha(TESTING.get(p.feature()), 0.75f));
            g.fill(shape);
        });
        for (Deposit d : plan.deposits()) {
            float r = d.group().isEmpty() ? 1.6f : 1.1f;
            g.setColor(DOTS[d.layer().ordinal()]);
            g.fill(new Ellipse2D.Float(mapX(d.x()) - r, mapY(d.z()) - r, 2 * r, 2 * r));
        }
    }

    /** Where one was dug and filled in, seen from the air: ground a shade softer than the rest, and no edge to speak of. */
    private void scar(Graphics2D g, Trench t) {
        float faint = lerp(0.085f, 0.045f, smooth(0, 10, years.season() - t.filled()));
        TrenchSite s = t.site();
        for (int k = 0; k < 5; k++) { // several sizes laid over each other, or its corners would be too crisp to be true
            float grow = 0.45f - 0.2f * k;
            Path2D cut = outline(new TrenchSite("", s.x(), s.z(), s.yaw(), Math.max(0.1f, s.halfX() + grow), Math.max(0.1f, s.halfZ() + grow)));
            g.setColor(Style.alpha(k % 2 == 0 ? new Color(0x3E3428) : new Color(0x5A4630), faint));
            g.fill(cut);
        }
    }

    /** String and pegs at first, filled in with bare earth once the turf is off, and a ghost of itself once it is back. */
    private void trench(Graphics2D g, Trench t) {
        Path2D cut = outline(t.site());
        if (t.isBackfilled()) {
            g.setStroke(pen(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1, new float[] {4, 4}, 0));
            g.setColor(Style.alpha(Style.INK, 0.6f));
            g.draw(cut);
            return;
        }
        g.setColor(t.isBegun() ? new Color(0x8A5A34) : Style.alpha(Style.CREAM, 0.75f));
        g.fill(cut);
        g.setStroke(pen(1.7f));
        g.setColor(Style.INK);
        g.draw(cut);
    }

    private void pickedOut(Graphics2D g, TrenchSite site) {
        float x = sheetX(site.x());
        float y = sheetY(site.z());
        float r = 13 + metre() * FastMath.sqrt(site.halfX() * site.halfX() + site.halfZ() * site.halfZ());
        for (int pass = 0; pass < 2; pass++) {
            g.setColor(pass == 0 ? Style.alpha(Style.CREAM, 0.85f) : Style.RUST);
            float[] dash = {9, 6};
            g.setStroke(new BasicStroke(pass == 0 ? 5 : 2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1, pass == 0 ? null : dash, 0));
            g.draw(new Ellipse2D.Float(x - r, y - r, 2 * r, 2 * r));
        }
    }

    /** How far past the end of a drawn trench its knob sits, for turning it by. */
    static final float KNOB = 20;

    /**
     * A trench still on paper, on a small sheet of its own that is laid over the map.
     *
     * @param metre   design units to a metre
     * @param refused a few words on what is wrong with it, or empty
     */
    static void proposal(Graphics2D g, int size, TrenchSite site, float metre, String cost, String refused, boolean knob) {
        TrenchSite here = new TrenchSite("", 0, 0, site.yaw(), site.halfX(), site.halfZ());
        float mid = size / 2f;
        Path2D shape = FeatureSketch.outline(here, p -> new Vector2f(mid + p.x * metre, mid + p.y * metre));
        Color ink = refused.isEmpty() ? Style.INK : Style.RUST;
        g.setColor(Style.alpha(refused.isEmpty() ? Style.CREAM : Style.RUST, 0.35f));
        g.fill(shape);
        g.setStroke(new BasicStroke(4.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(Style.alpha(Style.CREAM, 0.9f));
        g.draw(shape);
        g.setStroke(new BasicStroke(2, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1, new float[] {7, 5}, 0));
        g.setColor(ink);
        g.draw(shape);
        if (knob) {
            Vector2f end = here.toWorld(site.halfX() * metre, 0);
            Vector2f grip = here.toWorld(site.halfX() * metre + KNOB, 0);
            g.setStroke(new BasicStroke(1.6f));
            g.draw(new Line2D.Float(mid + end.x, mid + end.y, mid + grip.x, mid + grip.y));
            Ellipse2D ball = new Ellipse2D.Float(mid + grip.x - 6, mid + grip.y - 6, 12, 12);
            g.setColor(Style.BRASS);
            g.fill(ball);
            g.setColor(ink);
            g.draw(ball);
        }
        Font figures = Style.font(Font.BOLD, 19);
        Font words = Style.font(Font.ITALIC, 17);
        String line = size(site) + "   " + cost;
        float w = Math.max(Style.width(g, line, figures), Style.width(g, refused, words)) + 30;
        float h = refused.isEmpty() ? 34 : 56;
        float low = (float) shape.getBounds2D().getMaxY() + (knob ? KNOB + 14 : 14);
        RoundRectangle2D label = new RoundRectangle2D.Float(mid - w / 2, low, w, h, 14, 14);
        g.setColor(Style.alpha(Style.CREAM, 0.95f));
        g.fill(label);
        g.setStroke(new BasicStroke(1.2f));
        g.setColor(Style.alpha(Style.INK, 0.5f));
        g.draw(label);
        Style.centred(g, line, mid, low + 24, figures, Style.INK);
        if (!refused.isEmpty()) {
            Style.centred(g, refused, mid, low + 46, words, Style.RUST);
        }
    }

    static String size(TrenchSite site) {
        return String.format("%.1f \u00d7 %.1f m", 2 * site.halfX(), 2 * site.halfZ());
    }

    // --- what the finds say ----------------------------------------------------------------

    /** The outline of a place: a few broken strokes at first, closing up as we grow surer. */
    private void ink(Graphics2D g, Anomaly place, float sure) {
        Path2D outline = new Path2D.Float();
        float daring = sure >= 1 ? 2 : lerp(0.34f, 0.66f, sure);
        contour(place, (ax, az, bx, bz) -> {
            if (fbm(ax * 0.23f, az * 0.23f, 2, 653) < daring) {
                outline.moveTo(mapX(ax) + wobble(ax, az, 659), mapY(az) + wobble(ax, az, 661));
                outline.lineTo(mapX(bx) + wobble(bx, bz, 659), mapY(bz) + wobble(bx, bz, 661));
            }
        });
        g.setColor(Style.alpha(SEPIA, lerp(0.40f, 0.92f, sure)));
        g.setStroke(pen(lerp(1.4f, 2.6f, sure), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(outline);
    }

    /** An unsteady hand. */
    private static float wobble(float x, float z, int seed) {
        return (fbm(x * 0.5f, z * 0.5f, 2, seed) - 0.5f) * 5;
    }

    private interface Segment {
        void from(float ax, float az, float bx, float bz);
    }

    /** Walks the edge of a place in short segments, half a metre at a time (marching squares). */
    private static void contour(Anomaly place, Segment each) {
        float step = 0.5f;
        int w = (int) (ACROSS / step);
        int h = (int) (DOWN / step);
        float[] above = new float[w + 1];
        float[] below = new float[w + 1];
        for (int j = 0; j <= h; j++) {
            float z = NORTH + j * step;
            for (int i = 0; i <= w; i++) {
                below[i] = place.distance(WEST + i * step, z);
            }
            for (int i = 0; j > 0 && i < w; i++) {
                float[] at = new float[8];
                int n = 0;
                float x = WEST + i * step;
                n = cross(at, n, above[i], above[i + 1], x, z - step, step, 0);
                n = cross(at, n, above[i + 1], below[i + 1], x + step, z - step, 0, step);
                n = cross(at, n, below[i], below[i + 1], x, z, step, 0);
                n = cross(at, n, above[i], below[i], x, z - step, 0, step);
                for (int k = 0; k + 3 < n; k += 4) {
                    each.from(at[k], at[k + 1], at[k + 2], at[k + 3]);
                }
            }
            float[] swap = above;
            above = below;
            below = swap;
        }
    }

    private static int cross(float[] at, int n, float a, float b, float x, float z, float dx, float dz) {
        if (a <= 0 == b <= 0) {
            return n;
        }
        float t = a / (a - b);
        at[n] = x + dx * t;
        at[n + 1] = z + dz * t;
        return n + 2;
    }

    /**
     * @param known   whether it has earned its name
     * @param thought what somebody believes happened there, written small in their own hand, or empty
     */
    private void name(Graphics2D g, Anomaly place, boolean known, String thought, Hand hand) {
        float[] box = {Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        contour(place, (ax, az, bx, bz) -> {
            box[0] = Math.min(box[0], ax);
            box[1] = Math.min(box[1], az);
            box[2] = Math.max(box[2], ax);
            box[3] = Math.max(box[3], az);
        });
        boolean tall = box[3] - box[1] > box[2] - box[0]; // lettering sits above most things, but below a long thin one
        float x = sheetX((box[0] + box[2]) / 2);
        float y = tall ? sheetY(box[3]) + 22 : sheetY(box[1]) - 9;
        float below = known ? 20 : 0;
        if (known) {
            lettered(g, place.name(), x, thought.isEmpty() || tall ? y : y - below, Style.font(Font.ITALIC, 21), SEPIA);
        }
        if (!thought.isEmpty()) {
            Font f = hand.font(18);
            float half = Style.width(g, thought, f) / 2 + 12; // all of it on the sheet, however near the edge the place is
            float at = half * 2 > SHEET.getWidth() ? x : (float) Math.clamp(x, SHEET.getMinX() + half, SHEET.getMaxX() - half);
            jotted(g, thought, x < SHEET.getMinX() || x > SHEET.getMaxX() ? x : at, tall ? y + below : y, f, hand.mark());
        }
    }

    /**
     * @param head   the colour of the metal, or of turf for a find laid back
     * @param hollow a find that has been sold: only its place is left
     * @param ink    of whoever found it
     */
    private static void pin(Graphics2D g, float x, float y, Color head, boolean hollow, Color ink) {
        g.setColor(new Color(50, 30, 12, 70));
        g.fill(new Ellipse2D.Float(x - 2, y - 2, 9, 4));
        g.setStroke(new BasicStroke(2.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(ink);
        g.draw(new Line2D.Float(x, y, x, y - 11));
        g.setColor(head);
        g.fill(new Ellipse2D.Float(x - 5.5f, y - 20, 11, 11));
        g.setStroke(new BasicStroke(1.8f));
        g.setColor(ink);
        g.draw(new Ellipse2D.Float(x - 5.5f, y - 20, 11, 11));
        if (hollow) {
            g.setColor(Style.CREAM);
            g.fill(new Ellipse2D.Float(x - 3, y - 17.5f, 6, 6));
            return;
        }
        g.setColor(new Color(255, 250, 235, 170));
        g.fill(new Ellipse2D.Float(x - 3, y - 18, 3.5f, 3.5f));
    }

    private static void arrow(Graphics2D g, float x, float y, MaterialClass metal) {
        Path2D p = new Path2D.Float();
        float[][] points = {{0, 0}, {6.5f, -8}, {2.5f, -8}, {2.5f, -17}, {-2.5f, -17}, {-2.5f, -8}, {-6.5f, -8}};
        for (float[] q : points) {
            line(p, x + q[0], y + q[1]);
        }
        p.closePath();
        g.setStroke(new BasicStroke(2.4f));
        g.setColor(new Color(0x2A2018));
        g.draw(p);
        g.setColor(new Color(metal.accent));
        g.fill(p);
    }

    private static void you(Graphics2D g, float x, float y, float yaw) {
        AffineTransform before = g.getTransform();
        g.translate(x, y);
        g.rotate(-yaw); // yaw 0 looks north, which is up
        Path2D p = new Path2D.Float();
        p.moveTo(0, -14);
        p.lineTo(9, 10);
        p.lineTo(0, 4);
        p.lineTo(-9, 10);
        p.closePath();
        g.setStroke(new BasicStroke(4.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(Style.CREAM);
        g.draw(p);
        g.setColor(Style.RUST);
        g.fill(p);
        g.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(Style.INK);
        g.draw(p);
        g.setTransform(before);
    }

    // --- margin ----------------------------------------------------------------

    private static void margin(Graphics2D g, boolean surveyed, Enquiry enquiry, List<FindLog.Entry> entries, boolean testing, Color ink) {
        float mid = SIDE_X + SIDE_W / 2f;
        Style.centred(g, "Estate Map", mid, 84, Style.font(Font.PLAIN, 40), Style.INK);
        Style.centred(g, "River meadow", mid, 112, Style.font(Font.ITALIC, 20), Style.FADED);
        Style.rule(g, SIDE_X + 20, SIDE_X + SIDE_W - 20, 132);
        rose(g, mid, 222);

        Font f = Style.font(Font.PLAIN, 19);
        float y = 352;
        you(g, SIDE_X + 16, y - 5, 0);
        Style.text(g, "You", SIDE_X + 42, y, f, Style.INK);
        y += 36;
        pin(g, SIDE_X + 16, y + 4, new Color(MaterialClass.BRONZE.accent), false, ink);
        Style.text(g, "A find you cleaned", SIDE_X + 42, y, f, Style.INK);
        if (entries.stream().anyMatch(FindLog.Entry::isSold)) {
            y += 36;
            pin(g, SIDE_X + 16, y + 4, new Color(MaterialClass.BRONZE.accent), true, ink);
            Style.text(g, "One you have sold", SIDE_X + 42, y, f, Style.INK);
        }
        if (entries.stream().anyMatch(FindLog.Entry::isReturned)) {
            y += 36;
            pin(g, SIDE_X + 16, y + 4, TURF, false, ink);
            Style.text(g, "Returned", SIDE_X + 42, y, f, Style.INK);
        }
        if (testing) {
            y += 36;
            arrow(g, SIDE_X + 16, y + 3, MaterialClass.BRONZE);
            Style.text(g, "Buried things (F3)", SIDE_X + 42, y, f, Style.RUST);
        }

        String note = surveyed
                ? "Flown at dusk with a laser. Shadows may be walls, ditches, or nothing but old ploughing. "
                + "Drag out a trench wherever you like. The wheel looks closer, and the right button moves the map."
                : entries.stream().noneMatch(FindLog.Entry::isCleaned)
                ? "Clean a find at the bench and its place will be marked here."
                : "Finds from one corner of a field sometimes have the same story to tell.";
        if (enquiry == null) {
            Style.paragraph(g, note, SIDE_X + 4, 520, SIDE_W - 6, 27, Style.font(Font.ITALIC, 19), Style.FADED);
        } else {
            enquire(g, enquiry);
        }

        g.setColor(Style.alpha(Style.BRASS, surveyed ? 0.55f : 0.24f));
        g.fill(SURVEY_BUTTON);
        g.setStroke(new BasicStroke(1.3f));
        g.setColor(Style.alpha(Style.BRASS, 0.9f));
        g.draw(SURVEY_BUTTON);
        Style.centred(g, surveyed ? "[L] Back to ink" : "[L] Aerial survey", mid, 793, Style.font(Font.PLAIN, 21), Style.INK);
        Style.centred(g, "M or Esc to close", mid, 846, Style.font(Font.ITALIC, 18), Style.FADED);
    }

    private static void enquire(Graphics2D g, Enquiry e) {
        String place = e.place != null ? e.place : e.trench != null ? "Your trench" : "A new trench";
        Font title = Style.snug(g, place, Style.font(Font.BOLD, 21), SIDE_W);
        Style.text(g, Style.fit(g, place, title, SIDE_W), SIDE_X, 516, title, Style.INK);
        Font f = Style.font(Font.PLAIN, 18);
        if (e.trench != null) {
            Style.paragraph(g, e.trench.isFinished() ? "Dug down to the clay. Press R beside it to fill it in, or leave it open to look at until the season ends."
                    : e.trench.isBegun() ? "Your trench is open here. Stand at the edge and press E to carry on, or R to fill it in."
                    : "Your trench is pegged out here. Look for the string, and press E to start digging.", SIDE_X, 546, SIDE_W, 25, f, Style.INK);
        } else if (e.asking) {
            Style.paragraph(g, "Pay " + Style.pounds(e.price) + " for a trench of " + size(e.site) + " here? That leaves " + Style.pounds(e.purse - e.price)
                    + " in your purse.", SIDE_X, 546, SIDE_W, 25, f, Style.INK);
            Style.button(g, SIDE_X, (float) PAY_BUTTON.getY(), SIDE_W, (float) PAY_BUTTON.getHeight(), "Yes, dig here", false, false);
            Style.button(g, SIDE_X, (float) ASK_BUTTON.getY(), SIDE_W, (float) ASK_BUTTON.getHeight(), "Not now", true, false);
        } else {
            Font figures = Style.font(Font.BOLD, 20);
            Style.text(g, size(e.site), SIDE_X, 546, f, Style.INK);
            Style.right(g, Style.pounds(e.price), SIDE_X + SIDE_W, 546, figures, Style.INK);
            Style.text(g, "Your purse", SIDE_X, 573, f, Style.INK);
            Style.right(g, Style.pounds(e.purse), SIDE_X + SIDE_W, 573, figures, Style.INK);
            if (e.trouble != null) {
                Style.paragraph(g, e.trouble.why, SIDE_X, 607, SIDE_W, 24, Style.font(Font.ITALIC, 18), Style.RUST);
            } else if (e.canOpen()) {
                Style.paragraph(g, e.familiar ? "You have dug some of this ground before." : "Drag it to move it. Turn it by the knob, or with Q and E.",
                        SIDE_X, 607, SIDE_W, 24, Style.font(Font.ITALIC, 18), Style.FADED);
                Style.button(g, SIDE_X, (float) ASK_BUTTON.getY(), SIDE_W, (float) ASK_BUTTON.getHeight(), "Open a trench", true, false);
            } else {
                Style.paragraph(g, "Another " + Style.pounds(e.price - e.purse) + " would do it" + (e.purse >= Trenches.CHEAPEST ? ", and so would a smaller trench. " : ". ")
                                + "Or sell a few more finds from your journal. The ground isn\u2019t going anywhere.",
                        SIDE_X, 607, SIDE_W, 24, Style.font(Font.ITALIC, 18), Style.FADED);
            }
        }
    }

    private static void rose(Graphics2D g, float cx, float cy) {
        g.setStroke(new BasicStroke(1.1f));
        g.setColor(Style.alpha(Style.INK, 0.6f));
        g.draw(new Ellipse2D.Float(cx - 36, cy - 36, 72, 72));
        for (int i = 0; i < 4; i++) {
            AffineTransform before = g.getTransform();
            g.rotate(i * Math.PI / 2, cx, cy);
            float reach = i == 0 ? 56 : 44;
            for (int side = -1; side <= 1; side += 2) {
                Path2D half = new Path2D.Float();
                half.moveTo(cx, cy - reach);
                half.lineTo(cx + side * 9, cy - 9);
                half.lineTo(cx, cy);
                half.closePath();
                g.setColor(side < 0 ? Style.INK : Style.CREAM);
                g.fill(half);
                g.setColor(Style.INK);
                g.draw(half);
            }
            g.setTransform(before);
        }
        Style.centred(g, "N", cx, cy - 62, Style.font(Font.BOLD, 20), Style.INK);
    }

    /** Text with a little bare paper around it, so it reads over ink and shading. */
    private static void lettered(Graphics2D g, String s, float cx, float y, Font f, Color c) {
        Shape letters = f.createGlyphVector(g.getFontRenderContext(), s)
                .getOutline(cx - Style.width(g, s, f) / 2, y);
        g.setStroke(new BasicStroke(4.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(243, 229, 197, 200));
        g.draw(letters);
        g.setColor(c);
        g.fill(letters);
    }

    /** The same for handwriting, whose thin strokes need less paper round them and a little more ink. */
    private static void jotted(Graphics2D g, String s, float cx, float y, Font f, Color c) {
        Shape letters = f.createGlyphVector(g.getFontRenderContext(), s).getOutline(cx - Style.width(g, s, f) / 2, y);
        g.setStroke(new BasicStroke(5, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(243, 229, 197, 120));
        g.draw(letters);
        g.setStroke(new BasicStroke(0.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(c);
        g.fill(letters);
        g.draw(letters);
    }

    private static void line(Path2D p, float x, float y) {
        if (p.getCurrentPoint() == null) {
            p.moveTo(x, y);
        } else {
            p.lineTo(x, y);
        }
    }
}
