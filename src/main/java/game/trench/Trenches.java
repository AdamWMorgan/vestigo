package game.trench;

import com.jme3.math.Vector2f;
import game.artefact.ArtefactCatalog;
import game.artefact.ArtefactDefinition;
import game.artefact.BurialField;
import game.artefact.BuriedArtefact;
import game.artefact.ConditionGrade;
import game.artefact.Feature;
import game.artefact.FindLog;
import game.artefact.FindSpot;
import game.artefact.Specimen;
import game.artefact.Vessel;
import game.world.Anomaly;
import game.world.SurveyZones;
import game.world.TrenchSite;
import game.world.TrenchSites;
import game.world.TrenchWorks;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.SplittableRandom;
import java.util.function.Consumer;
import java.util.stream.IntStream;

/** Every trench in this land: what one costs, who has claim to what lies in it, and what comes out. */
public final class Trenches {
    // --- prices, in pounds: a careful player earns this from about ten ordinary finds ------
    public static final int PRICE = 150;

    /** Finds in each layer, fewest and most. */
    private static final int FEWEST = 1;
    private static final int MOST = 2;
    /** Chance of a broken pot in each layer from the top down, and how many of its pieces lie there. */
    private static final float[] POTTERY_CHANCE = {0.20f, 0.40f, 0.50f};
    private static final int FEWEST_SHERDS = 3;
    private static final int MOST_SHERDS = 5;
    /** What may lie at the bottom, by the kind of place. In order: nothing, then each {@link Feature}. */
    private static final Map<String, int[]> LIKELY = Map.of(
            //                          none mosaic hearth kiln wall
            "Buried building", new int[] {15, 35, 18, 0, 32},
            "Lost farmstead", new int[] {30, 0, 40, 18, 12},
            "Levelled barrow", new int[] {70, 0, 30, 0, 0},
            "Forgotten lane", new int[] {55, 0, 10, 25, 10},
            "Gate road", new int[] {45, 0, 10, 0, 45},
            "Barrack footings", new int[] {20, 0, 35, 0, 45},
            "Earthwork ditch", new int[] {65, 0, 10, 25, 0},
            "Old field wall", new int[] {55, 0, 5, 20, 20});
    /** Buried things this far outside the edge still belong to the trench: a hole there would break into it. */
    private static final float CLAIM = 0.55f;

    /**
     * Something waiting in a trench.
     *
     * @param key    names it within its trench; null for a buried thing the trench happened to cover
     * @param at     where it shows, in the trench's own coordinates
     * @param buried the buried thing itself, or null
     */
    public record Loose(String key, Specimen specimen, Vector2f at, int depthCm, BuriedArtefact buried) {
    }

    /**
     * Something at the bottom of a trench that will stay there.
     *
     * @param at   its middle, in the trench's own coordinates
     * @param turn its long side against the trench's
     */
    public record Fixture(Feature feature, Vector2f at, float turn) {
    }

    /** All the pieces of one pot that a layer held, clean and fitted together. */
    public record Pot(Vessel vessel, Layer layer, List<FindLog.Entry> sherds) {
        public List<Specimen> specimens() {
            return sherds.stream().map(FindLog.Entry::specimen).toList();
        }
    }

    private final long seed;
    private final SurveyZones zones;
    private final TrenchSites sites;
    private final ArtefactCatalog catalog;
    private final FindLog finds;
    private final List<Trench> all = new ArrayList<>();
    private final List<Consumer<Trench>> pegged = new ArrayList<>();
    private final List<Consumer<Trench>> filled = new ArrayList<>();
    private Runnable changed = () -> { };
    private BurialField burials;
    private long season;

    public Trenches(long seed, SurveyZones zones, TrenchSites sites, ArtefactCatalog catalog, FindLog finds) {
        this.seed = seed;
        this.zones = zones;
        this.sites = sites;
        this.catalog = catalog;
        this.finds = finds;
    }

    /**
     * What the season has buried, which includes whatever lies under a trench. Something new under one that
     * is still open comes out with the soil there; one that has been filled in leaves it to the detector.
     */
    public void begin(long season, BurialField burials) {
        this.season = season;
        this.burials = burials;
    }

    /** Fills in every trench that has been dug to the bottom. The others wait, however long it takes. */
    public void backfill() {
        for (Trench t : all) {
            if (t.isFinished() && !t.backfilled) {
                t.backfilled = true;
                filled.forEach(l -> l.accept(t));
            }
        }
    }

    /** Told of every trench as it appears, newly paid for or restored from an earlier visit. */
    public void onPegged(Consumer<Trench> listener) {
        pegged.add(listener);
    }

    /** Told of every trench that is filled in, just now or in an earlier visit. */
    public void onFilled(Consumer<Trench> listener) {
        filled.add(listener);
    }

    /** Told after a trench is paid for, its turf lifted or a layer finished. Finds announce themselves. */
    public void onChange(Runnable listener) {
        changed = listener;
    }

    public List<Trench> all() {
        return Collections.unmodifiableList(all);
    }

    // --- paying ------------------------------------------------------------------------

    /** The spot a trench here would take, or null where the ground allows none. */
    public TrenchSite siteOf(Anomaly place) {
        Trench dug = in(place);
        return dug != null ? dug.site() : sites.of(place);
    }

    /** The one trench cut into this anomaly, or null. */
    public Trench in(Anomaly place) {
        String key = TrenchSites.key(zones, place);
        return all.stream().filter(t -> t.site().anomaly().equals(key)).findFirst().orElse(null);
    }

    /** Pays for a trench and pegs it out, as one change. @return false, and nothing spent, if that cannot be done */
    public boolean open(Anomaly place) {
        TrenchSite site = siteOf(place);
        if (site == null || in(place) != null || !finds.spend(PRICE)) {
            return false;
        }
        add(new Trench(site, PRICE));
        changed.run();
        return true;
    }

    private void add(Trench trench) {
        all.add(trench);
        (trench.isBackfilled() ? filled : pegged).forEach(l -> l.accept(trench));
    }

    /** Puts back a trench from an earlier visit, without announcing it as a change. */
    public void restore(TrenchSite site, int paid, boolean begun, int layers, Collection<String> taken, boolean backfilled) {
        Trench trench = new Trench(site, paid);
        trench.begun = begun;
        trench.layers = layers;
        trench.backfilled = backfilled;
        trench.taken.addAll(taken);
        add(trench);
        if (trench.isFinished()) { // dug before there was anything at the bottom to see
            Fixture fixture = fixture(trench);
            if (fixture != null && discovered(trench) == null) {
                finds.restore(discovery(trench, fixture));
            }
        }
    }

    // --- digging -----------------------------------------------------------------------

    /** True where the ground belongs to a trench, and the detector and spade have no more business. */
    public boolean claims(float x, float z) {
        for (Trench t : all) {
            if (!t.isBackfilled() && t.site().distance(x, z) < CLAIM) {
                return true;
            }
        }
        return false;
    }

    public void begin(Trench trench) {
        trench.begun = true;
        changed.run();
    }

    public void finishLayer(Trench trench) {
        trench.layers++;
        changed.run();
    }

    /** Everything still to come out of the layer being dug. */
    public List<Loose> waiting(Trench trench) {
        List<Loose> loose = new ArrayList<>();
        if (trench.isFinished()) {
            return loose;
        }
        for (Loose l : own(trench.site(), trench.layers)) {
            if (!trench.taken.contains(l.key)) {
                loose.add(l);
            }
        }
        for (Loose l : sherds(trench.site(), trench.layers)) {
            if (!trench.taken.contains(l.key)) {
                loose.add(l);
            }
        }
        for (BuriedArtefact b : burials.all()) {
            // Things the plough dragged about lie with their own age here; nothing is left behind in a layer already gone.
            int layer = Math.max(Layer.of(b.definition.era()).ordinal(), trench.layers);
            if (!b.isRecovered() && layer == trench.layers && trench.site().distance(b.x, b.z) < CLAIM) {
                Vector2f p = trench.site().toLocal(b.x, b.z);
                p.x = Math.max(-TrenchSite.HALF_X + 0.15f, Math.min(TrenchSite.HALF_X - 0.15f, p.x));
                p.y = Math.max(-TrenchSite.HALF_Z + 0.15f, Math.min(TrenchSite.HALF_Z - 0.15f, p.y));
                loose.add(new Loose(null, b.specimen, p, depth(layer, 0.5f), b));
            }
        }
        return loose;
    }

    /** One or two ordinary things of the right age, the same every time for one seed. */
    private List<Loose> own(TrenchSite site, int layer) {
        long dice = new SplittableRandom(seed ^ (site.anomaly().hashCode() * 31L + layer + 1) * 0xD6E8FEB86659FD93L).nextLong();
        Random rnd = new Random(dice);
        int count = FEWEST + rnd.nextInt(MOST - FEWEST + 1);
        List<Loose> loose = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            ArtefactDefinition d = catalog.draw(Layer.values()[layer].eras, rnd);
            // Each in its own half of the trench.
            float along = ((i + 0.2f + 0.6f * rnd.nextFloat()) / count * 2 - 1) * (TrenchSite.HALF_X - 0.2f);
            float across = (rnd.nextFloat() * 2 - 1) * (TrenchSite.HALF_Z - 0.3f);
            loose.add(new Loose((layer + 1) + "." + (i + 1), Specimen.of(d, dice, i), new Vector2f(along, across),
                    depth(layer, 0.2f + 0.6f * rnd.nextFloat()), null));
        }
        return loose;
    }

    /** The pieces of one broken pot, strewn over the whole layer, or nothing. Fixed by the seed like the rest. */
    private List<Loose> sherds(TrenchSite site, int layer) {
        SplittableRandom rnd = dice(site, 0x51 + layer);
        List<Loose> loose = new ArrayList<>();
        List<Vessel> pots = catalog.vessels().stream().filter(v -> Layer.values()[layer].eras.contains(v.era())).toList();
        if (rnd.nextDouble() >= POTTERY_CHANCE[layer] || pots.isEmpty()) {
            return loose;
        }
        Vessel vessel = pots.get(rnd.nextInt(pots.size()));
        List<Integer> pieces = new ArrayList<>(IntStream.range(0, Vessel.PIECES).boxed().toList());
        Collections.shuffle(pieces, new Random(rnd.nextLong()));
        int count = FEWEST_SHERDS + rnd.nextInt(MOST_SHERDS - FEWEST_SHERDS + 1);
        long grain = rnd.nextLong();
        ConditionGrade condition = Specimen.of(catalog.sherd(vessel, 0), grain, 0).condition(); // one pot, one history
        for (int i = 0; i < count; i++) {
            Vector2f at = null;
            float clearest = -1;
            for (int attempt = 0; attempt < 14; attempt++) { // the ploughs and worms have spread them out
                Vector2f p = new Vector2f(between(rnd, TrenchSite.HALF_X - 0.2f), between(rnd, TrenchSite.HALF_Z - 0.2f));
                float gap = 9;
                for (Loose l : loose) {
                    gap = Math.min(gap, l.at.distance(p));
                }
                if (gap > clearest) {
                    clearest = gap;
                    at = p;
                }
            }
            ArtefactDefinition d = catalog.sherd(vessel, pieces.get(i));
            loose.add(new Loose((layer + 1) + ".p" + (i + 1), new Specimen(d, condition, Specimen.of(d, grain, i + 1).grain()), at,
                    depth(layer, 0.2f + 0.6f * (float) rnd.nextDouble()), null));
        }
        return loose;
    }

    private SplittableRandom dice(TrenchSite site, int which) {
        return new SplittableRandom(new SplittableRandom(seed ^ (site.anomaly().hashCode() * 131L + which) * 0xA24BAED4963EE407L).nextLong());
    }

    private static float between(SplittableRandom rnd, float reach) {
        return (float) (rnd.nextDouble() * 2 - 1) * reach;
    }

    // --- what stays in the ground --------------------------------------------------------

    /** What lies at the bottom of this trench, or null for nothing but clay. Never say so before it is uncovered. */
    public Fixture fixture(Trench trench) {
        TrenchSite site = trench.site();
        FindLog.Discovery known = discovered(trench);
        if (known != null) { // as it was found, whatever the odds may be now
            return new Fixture(known.feature(), site.toLocal(known.x(), known.z()), known.yaw() - site.yaw());
        }
        SplittableRandom rnd = dice(site, 0x77);
        int[] odds = zones.all().stream().filter(a -> TrenchSites.key(zones, a).equals(site.anomaly())).findFirst()
                .map(a -> LIKELY.get(a.name())).orElse(null);
        if (odds == null) {
            return null;
        }
        int pick = rnd.nextInt(IntStream.of(odds).sum());
        int which = 0;
        while ((pick -= odds[which]) >= 0) {
            which++;
        }
        if (which == 0) {
            return null;
        }
        Feature feature = Feature.values()[which - 1];
        float turn = between(rnd, feature == Feature.WALL ? 0.03f : 0.14f);
        float slack = 0.10f + Math.abs(turn) * feature.halfX;
        return new Fixture(feature, new Vector2f(between(rnd, Math.max(0, TrenchSite.HALF_X - feature.halfX - slack)),
                between(rnd, Math.max(0, TrenchSite.HALF_Z - feature.halfZ - slack))), turn);
    }

    /** The journal's record of what lies in this trench, or null while it is still covered. */
    public FindLog.Discovery discovered(Trench trench) {
        return finds.discoveries().stream().filter(d -> d.trench().equals(trench.site().anomaly())).findFirst().orElse(null);
    }

    /** Writes up what the trowel has just laid bare. @return false if there is nothing new to write up */
    public boolean uncover(Trench trench) {
        Fixture fixture = fixture(trench);
        if (fixture == null || discovered(trench) != null) {
            return false;
        }
        finds.discover(discovery(trench, fixture));
        return true;
    }

    private FindLog.Discovery discovery(Trench trench, Fixture fixture) {
        TrenchSite site = trench.site();
        Vector2f p = site.toWorld(fixture.at.x, fixture.at.y);
        int depth = depth(Layer.values().length, 0) - Math.round(100 * fixture.feature.rise);
        return new FindLog.Discovery(fixture.feature, site.anomaly(), spot(site.anomaly()), p.x, p.y, site.yaw() + fixture.turn, depth,
                finds.entries().size(), season);
    }

    // --- pots ------------------------------------------------------------------------------

    /** Pots whose every piece from a finished layer has been cleaned. What was sold since still counts. */
    public List<Pot> pots() {
        List<Pot> pots = new ArrayList<>();
        for (Trench t : all) {
            for (int i = 0; i < t.layers; i++) {
                Layer layer = Layer.values()[i];
                List<FindLog.Entry> sherds = finds.entries().stream().filter(e -> e.trench().equals(t.site().anomaly())
                        && e.layer().equals(layer.name()) && !e.definition().vessel().isEmpty()).toList();
                if (sherds.size() > 1 && sherds.stream().allMatch(FindLog.Entry::isCleaned)) {
                    pots.add(new Pot(catalog.vessel(sherds.get(0).definition().vessel()), layer, sherds));
                }
            }
        }
        return pots;
    }

    private static int depth(int layer, float into) {
        return Math.round(100 * (layer + into) * TrenchWorks.LAYER_DEPTH) + 3;
    }

    /** Lifts a find into the satchel, as muddy as any other. */
    public void take(Trench trench, Loose find) {
        String layer = Layer.values()[trench.layers].name();
        if (find.buried != null) { // still one of the season's own burials, and saved as such
            find.buried.markRecovered();
            finds.add(new FindLog.Entry(find.specimen, find.buried.spot, find.buried.x, find.buried.z, find.depthCm, true, "", layer,
                    season));
            return;
        }
        if (trench.taken.add(find.key)) {
            Vector2f p = trench.site().toWorld(find.at.x, find.at.y);
            finds.add(new FindLog.Entry(find.specimen, spot(trench.site().anomaly()), p.x, p.y, find.depthCm, true,
                    trench.site().anomaly(), layer, season));
        }
    }

    private static FindSpot spot(String anomaly) {
        return anomaly.startsWith("Hidden") ? FindSpot.MEADOW : anomaly.equals("Old field wall") ? FindSpot.OLD_WALL : FindSpot.EARTHWORK;
    }
}
