package game.trench;

import com.jme3.math.Vector2f;
import game.artefact.ArtefactCatalog;
import game.artefact.BurialField;
import game.artefact.BuriedArtefact;
import game.artefact.FindLog;
import game.artefact.FindSpot;
import game.artefact.Specimen;
import game.artefact.Vessel;
import game.land.Deposit;
import game.land.LandPlan;
import game.land.Part;
import game.world.Anomaly;
import game.world.SurveyZones;
import game.world.TrenchSite;
import game.world.TrenchSites;
import game.world.TrenchWorks;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

/**
 * Every trench in this land: what one costs, who has claim to what lies in it, and what comes out. What lies
 * there is not decided here: a trench only opens a window on the {@link LandPlan} and the season's burials.
 */
public final class Trenches {
    // --- prices, in pounds: a careful player earns this from about ten ordinary finds ------
    public static final int PRICE = 150;

    /** Buried things this far outside the edge still belong to the trench: a hole there would break into it. */
    private static final float CLAIM = 0.55f;

    /**
     * Something waiting in a trench.
     *
     * @param laid   its place in the plan of the land, or null for one of the season's own burials
     * @param at     where it shows, in the trench's own coordinates
     * @param buried the season's burial, or null
     */
    public record Loose(Deposit laid, Specimen specimen, Vector2f at, int depthCm, BuriedArtefact buried) {
    }

    /** All the pieces of one pot that have come up so far, clean and fitted together. */
    public record Pot(Vessel vessel, Layer layer, List<FindLog.Entry> sherds) {
        public List<Specimen> specimens() {
            return sherds.stream().map(FindLog.Entry::specimen).toList();
        }
    }

    private final LandPlan plan;
    private final SurveyZones zones;
    private final TrenchSites sites;
    private final ArtefactCatalog catalog;
    private final FindLog finds;
    private final List<Trench> all = new ArrayList<>();
    /** Ids of everything lifted out of the plan so far, so that nothing comes up twice, whichever trench it was in. */
    private final Set<String> taken = new TreeSet<>();
    private final List<Consumer<Trench>> pegged = new ArrayList<>();
    private final List<Consumer<Trench>> filled = new ArrayList<>();
    private Runnable changed = () -> { };
    private BurialField burials;
    private long season;

    public Trenches(LandPlan plan, SurveyZones zones, TrenchSites sites, ArtefactCatalog catalog, FindLog finds) {
        this.plan = plan;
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

    /** The sites of the trenches that go by these names. */
    public List<TrenchSite> sites(List<String> names) {
        return all.stream().map(Trench::site).filter(s -> names.contains(s.anomaly())).toList();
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
    public void restore(TrenchSite site, int paid, boolean begun, int layers, boolean backfilled) {
        Trench trench = new Trench(site, paid);
        trench.begun = begun;
        trench.layers = layers;
        trench.backfilled = backfilled;
        add(trench);
        if (trench.isFinished()) {
            catchUp(trench);
        }
    }

    /** Writes up whatever lies in a trench that was dug to the bottom before the land had a plan. */
    private void catchUp(Trench trench) {
        List<FindLog.Entry> entries = finds.entries();
        int after = entries.size();
        long when = season;
        for (int i = 0; i < entries.size(); i++) { // among the other finds from there, if there were any
            if (entries.get(i).trench().equals(trench.site().anomaly())) {
                after = i + 1;
                when = entries.get(i).season();
            }
        }
        for (Part part : cuts(trench)) {
            if (!isUncovered(trench, part)) {
                write(trench, part, after, when);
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
        for (Deposit d : plan.in(trench.site(), Layer.values()[trench.layers])) {
            if (!taken.contains(d.id())) {
                loose.add(new Loose(d, d.specimen(), inside(trench.site(), d.x(), d.z()), d.depthCm(), null));
            }
        }
        for (BuriedArtefact b : burials.all()) {
            // Things the plough dragged about lie with their own age here; nothing is left behind in a layer already gone.
            int layer = Math.max(Layer.of(b.definition.era()).ordinal(), trench.layers);
            if (!b.isRecovered() && layer == trench.layers && trench.site().distance(b.x, b.z) < CLAIM) {
                int depth = Math.round(100 * (layer + 0.5f) * TrenchWorks.LAYER_DEPTH) + 3;
                loose.add(new Loose(null, b.specimen, inside(trench.site(), b.x, b.z), depth, b));
            }
        }
        return loose;
    }

    /** In the trench's own coordinates, and just far enough from the edge to be seen whole. */
    private static Vector2f inside(TrenchSite site, float x, float z) {
        Vector2f p = site.toLocal(x, z);
        p.x = Math.max(-TrenchSite.HALF_X + 0.15f, Math.min(TrenchSite.HALF_X - 0.15f, p.x));
        p.y = Math.max(-TrenchSite.HALF_Z + 0.15f, Math.min(TrenchSite.HALF_Z - 0.15f, p.y));
        return p;
    }

    /** Lifts a find into the satchel, as muddy as any other. */
    public void take(Trench trench, Loose find) {
        String layer = Layer.values()[trench.layers].name();
        if (find.buried != null) { // still one of the season's own burials, and saved as such
            find.buried.markRecovered();
            finds.add(new FindLog.Entry(find.specimen, find.buried.spot, find.buried.x, find.buried.z, find.depthCm, true, "", layer, "",
                    season));
            return;
        }
        if (taken.add(find.laid.id())) {
            finds.add(new FindLog.Entry(find.specimen, spot(trench.site().anomaly()), find.laid.x(), find.laid.z(), find.depthCm, true,
                    trench.site().anomaly(), layer, find.laid.id(), season));
        }
    }

    /** Puts back what earlier visits lifted out of the plan. */
    public void restoreTaken(Collection<String> ids) {
        taken.addAll(ids);
    }

    /** Everything lifted out of the plan so far, by {@link Deposit#id}. */
    public List<String> taken() {
        return List.copyOf(taken);
    }

    // --- what stays in the ground --------------------------------------------------------

    /** What this trench cuts through at the bottom, perhaps nothing. Never say so before it is uncovered. */
    public List<Part> cuts(Trench trench) {
        return plan.in(trench.site());
    }

    /** The journal's record of this part of the plan, or null while nobody has seen any of it. */
    private FindLog.Discovery discovered(Part part) {
        return finds.discoveries().stream().filter(d -> d.part().equals(part.id())).findFirst().orElse(null);
    }

    public boolean isUncovered(Trench trench, Part part) {
        FindLog.Discovery known = discovered(part);
        return known != null && known.trenches().contains(trench.site().anomaly());
    }

    /** Writes up what the trowel has just laid bare. @return false if there is nothing new to write up */
    public boolean uncover(Trench trench, Part part) {
        if (isUncovered(trench, part)) {
            return false;
        }
        write(trench, part, finds.entries().size(), season);
        finds.announceDiscovery();
        return true;
    }

    /** A page of its own the first time. If another trench has met it already, that same page shows more of it. */
    private void write(Trench trench, Part part, int after, long when) {
        TrenchSite site = trench.site();
        FindLog.Discovery known = discovered(part);
        List<String> names = new ArrayList<>(known == null ? List.of() : known.trenches());
        names.add(site.anomaly());
        float seen = part.share(sites(names));
        if (known != null) {
            finds.widen(known, new FindLog.Discovery(known.part(), known.feature(), names, seen, known.spot(), known.x(), known.z(),
                    known.yaw(), known.depthCm(), known.after(), known.season()));
            return;
        }
        Vector2f middle = middle(part, site);
        finds.restore(new FindLog.Discovery(part.id(), part.feature(), names, seen, spot(site.anomaly()), middle.x, middle.y,
                part.heading(middle.x, middle.y), part.depthCm(), after, when));
    }

    /** The middle of what shows of it in this trench. */
    private static Vector2f middle(Part part, TrenchSite site) {
        Vector2f sum = new Vector2f();
        int n = 0;
        for (float a = -TrenchSite.HALF_X; a <= TrenchSite.HALF_X; a += 0.1f) {
            for (float b = -TrenchSite.HALF_Z; b <= TrenchSite.HALF_Z; b += 0.1f) {
                Vector2f p = site.toWorld(a, b);
                if (part.covers(p.x, p.y)) {
                    sum.addLocal(p);
                    n++;
                }
            }
        }
        return n == 0 ? new Vector2f(site.x(), site.z()) : sum.divideLocal(n);
    }

    // --- pots ------------------------------------------------------------------------------

    /**
     * Pots whose every piece found so far has been cleaned, once the layers they lay in are finished. What was
     * sold since still counts. More of a pot may lie beyond the edge of the trench.
     */
    public List<Pot> pots() {
        Map<String, List<FindLog.Entry>> sherds = new LinkedHashMap<>();
        for (FindLog.Entry e : finds.entries()) {
            if (!e.definition().vessel().isEmpty()) {
                // Before the land had a plan, whatever one layer of a trench held was one pot.
                String pot = e.source().isEmpty() ? e.trench() + "/" + e.layer() : e.source().replaceFirst("#.*", "");
                sherds.computeIfAbsent(pot, k -> new ArrayList<>()).add(e);
            }
        }
        List<Pot> pots = new ArrayList<>();
        for (List<FindLog.Entry> pieces : sherds.values()) {
            if (pieces.size() > 1 && pieces.stream().allMatch(e -> e.isCleaned() && isLayerFinished(e))) {
                FindLog.Entry first = pieces.get(0);
                pots.add(new Pot(catalog.vessel(first.definition().vessel()), Layer.valueOf(first.layer()), pieces));
            }
        }
        return pots;
    }

    private boolean isLayerFinished(FindLog.Entry find) {
        return all.stream().noneMatch(t -> t.site().anomaly().equals(find.trench()) && t.layers <= Layer.valueOf(find.layer()).ordinal());
    }

    private static FindSpot spot(String anomaly) {
        return anomaly.startsWith("Hidden") ? FindSpot.MEADOW : anomaly.equals("Old field wall") ? FindSpot.OLD_WALL : FindSpot.EARTHWORK;
    }
}
