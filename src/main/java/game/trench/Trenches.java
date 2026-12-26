package game.trench;

import com.jme3.math.Vector2f;
import game.artefact.ArtefactCatalog;
import game.artefact.BuriedArtefact;
import game.artefact.Feature;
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
    // --- prices, in pounds: 4 x 3 m comes to 150, which a careful player earns from about ten ordinary finds ------
    public static final int FEE = 30;
    public static final int PER_SQUARE_METRE = 10;
    /** What the smallest one comes to. */
    public static final int CHEAPEST = FEE + Math.round(PER_SQUARE_METRE * TrenchSites.SMALLEST * TrenchSites.SMALLEST);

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
    private List<BuriedArtefact> burials = List.of();
    private long season;

    public Trenches(LandPlan plan, SurveyZones zones, TrenchSites sites, ArtefactCatalog catalog, FindLog finds) {
        this.plan = plan;
        this.zones = zones;
        this.sites = sites;
        this.catalog = catalog;
        this.finds = finds;
    }

    /**
     * What there is to find this season, which includes whatever lies under a trench. Something new under one that
     * is still open comes out with the soil there; one that has been filled in leaves it to the detector.
     */
    public void begin(long season, List<BuriedArtefact> burials) {
        this.season = season;
        this.burials = burials;
    }

    /** Fills in every trench that has been dug to the bottom. The others wait, however long it takes. */
    public void backfill() {
        all.stream().filter(t -> t.isFinished() && !t.isBackfilled()).toList().forEach(this::close);
    }

    /** Fills a trench in for good. Whatever nobody dug in it stays where it is. */
    public void fill(Trench trench) {
        close(trench);
        changed.run();
    }

    private void close(Trench trench) {
        trench.filled = season;
        filled.forEach(l -> l.accept(trench));
    }

    /** Takes back a trench whose turf was never lifted, and returns what was paid for it. */
    public void takeUp(Trench trench) {
        if (trench.isBegun() || !all.remove(trench)) {
            return;
        }
        finds.refund(trench.paid());
        filled.forEach(l -> l.accept(trench));
        changed.run();
    }

    /** Told of every trench as it appears, newly paid for or restored from an earlier visit. */
    public void onPegged(Consumer<Trench> listener) {
        pegged.add(listener);
    }

    /** Told of every trench that is filled in, just now or in an earlier visit, and of pegs taken up again. */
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

    /** What a trench of this size costs. */
    public static int price(TrenchSite site) {
        return FEE + Math.round(PER_SQUARE_METRE * site.area());
    }

    /** What stands in the way of a trench here, or null. */
    public TrenchSites.Trouble trouble(TrenchSite site) {
        return sites.trouble(site, all.stream().filter(t -> !t.isBackfilled()).map(Trench::site).toList());
    }

    /** The trench standing open at this spot, or null. */
    public Trench at(float x, float z) {
        return all.stream().filter(t -> !t.isBackfilled() && t.site().distance(x, z) <= 0).findFirst().orElse(null);
    }

    /** Whether any of this ground has been dug and filled in before. */
    public boolean isFamiliar(TrenchSite site) {
        return all.stream().anyMatch(t -> t.isBackfilled() && t.site().gap(site) < 0);
    }

    /** The sites of the trenches that go by these names. */
    public List<TrenchSite> sites(List<String> names) {
        return all.stream().map(Trench::site).filter(s -> names.contains(s.name())).toList();
    }

    /** Pays for a trench and pegs it out, as one change. @return the trench, or null, and nothing spent, if that cannot be done */
    public Trench open(TrenchSite drawn) {
        if (trouble(drawn) != null || !finds.spend(price(drawn))) {
            return null;
        }
        int n = 1;
        while (!sites(List.of("Trench " + n)).isEmpty()) {
            n++;
        }
        Trench trench = new Trench(drawn.named("Trench " + n), price(drawn));
        add(trench);
        changed.run();
        return trench;
    }

    private void add(Trench trench) {
        all.add(trench);
        (trench.isBackfilled() ? filled : pegged).forEach(l -> l.accept(trench));
    }

    /**
     * Lets go of whatever a story would have had in ground that was opened before anybody told it: had it been
     * there, it would have been seen. Told of every trench before any of them is put back.
     */
    public void disturb(TrenchSite site, int layers) {
        for (Part part : plan.in(site)) {
            FindLog.Discovery known = discovered(part);
            if (part.id().contains(LandPlan.STORY) && layers > 0 && part.depthCm() < TrenchWorks.bottom(layers - 1)
                    && (known == null || !known.trenches().contains(site.name()))) {
                plan.forget(part);
            }
        }
    }

    /** Puts back a trench from an earlier visit, without announcing it as a change. */
    public void restore(TrenchSite site, int paid, boolean begun, int layers, long filled) {
        Trench trench = new Trench(site, paid);
        trench.begun = begun;
        trench.layers = layers;
        trench.filled = filled;
        add(trench);
        catchUp(trench);
    }

    /** Writes up whatever already stands clear in a trench that was dug before the land's plan had it, or had it this near the turf. */
    private void catchUp(Trench trench) {
        List<FindLog.Entry> entries = finds.entries();
        int after = entries.size();
        long when = season;
        for (int i = 0; i < entries.size(); i++) { // among the other finds from there, if there were any
            if (entries.get(i).trench().equals(trench.site().name())) {
                after = i + 1;
                when = entries.get(i).season();
            }
        }
        for (Part part : cuts(trench)) {
            if (trench.layers > 0 && part.depthCm() < TrenchWorks.bottom(trench.layers - 1) && !isUncovered(trench, part)) {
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
            if (!taken.contains(d.id()) && !isDugOver(d)) {
                loose.add(new Loose(d, d.specimen(), inside(trench.site(), d.x(), d.z()), d.depthCm(), null));
            }
        }
        for (BuriedArtefact b : burials) {
            // What a detector can hear lies where the plough left it, however old it is, and a keepsake in the small hole
            // somebody dug for it. If the soil it lay in went before this season, it lies in plain sight.
            int depth = Math.round(100 * b.depth);
            for (Part p : plan.parts()) {
                if (p.feature() == Feature.WALL && p.covers(b.x, b.z)) {
                    depth = Math.max(1, Math.min(depth, p.depthCm() - 1)); // on top of a wall, never in it
                }
            }
            if (!b.isRecovered() && Layer.at(depth).ordinal() <= trench.layers && trench.site().distance(b.x, b.z) < CLAIM) {
                loose.add(new Loose(null, b.specimen, inside(trench.site(), b.x, b.z), depth, b));
            }
        }
        return loose;
    }

    /** Whether some trench has already had the soil out where this should lie: if it was ever there, it is gone. */
    private boolean isDugOver(Deposit d) {
        return all.stream().anyMatch(t -> t.layers > d.layer().ordinal() && t.site().distance(d.x(), d.z()) < 0);
    }

    /** In the trench's own coordinates, and just far enough from the edge to be seen whole. */
    private static Vector2f inside(TrenchSite site, float x, float z) {
        Vector2f p = site.toLocal(x, z);
        p.x = Math.max(-site.halfX() + 0.15f, Math.min(site.halfX() - 0.15f, p.x));
        p.y = Math.max(-site.halfZ() + 0.15f, Math.min(site.halfZ() - 0.15f, p.y));
        return p;
    }

    /** Lifts a find into the satchel, as muddy as any other. */
    public void take(Trench trench, Loose find) {
        String layer = Layer.at(find.depthCm).name();
        if (find.buried != null) { // still one of the season's own burials, and saved as such
            find.buried.markRecovered();
            finds.add(new FindLog.Entry(find.specimen, find.buried.spot, find.buried.x, find.buried.z, find.depthCm, true, "", layer, "",
                    season, find.buried.keepsake));
            return;
        }
        if (taken.add(find.laid.id())) {
            finds.add(new FindLog.Entry(find.specimen, spot(find.laid.x(), find.laid.z()), find.laid.x(), find.laid.z(), find.depthCm, true,
                    trench.site().name(), find.laid.layer().name(), find.laid.id(), season, BuriedArtefact.LOST));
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

    /** What this trench cuts through, perhaps nothing. Never say so before it is uncovered. */
    public List<Part> cuts(Trench trench) {
        return plan.in(trench.site());
    }

    /** The journal's record of this part of the plan, or null while nobody has seen any of it. */
    private FindLog.Discovery discovered(Part part) {
        return finds.discoveries().stream().filter(d -> d.part().equals(part.id())).findFirst().orElse(null);
    }

    /** Whether any trench has shown some of this before. */
    public boolean isKnown(Part part) {
        return discovered(part) != null;
    }

    public boolean isUncovered(Trench trench, Part part) {
        FindLog.Discovery known = discovered(part);
        return known != null && known.trenches().contains(trench.site().name());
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
        names.add(site.name());
        float seen = part.share(sites(names));
        if (known != null) {
            finds.widen(known, new FindLog.Discovery(known.part(), known.feature(), names, seen, known.spot(), known.x(), known.z(),
                    known.yaw(), known.depthCm(), known.after(), known.season()));
            return;
        }
        Vector2f middle = middle(part, site);
        FindSpot spot = part.place().startsWith("Hidden") || part.id().startsWith(LandPlan.KEPT) ? spot(middle.x, middle.y)
                : part.place().equals("Old field wall") ? FindSpot.OLD_WALL : FindSpot.EARTHWORK;
        finds.restore(new FindLog.Discovery(part.id(), part.feature(), names, seen, spot, middle.x, middle.y,
                part.heading(middle.x, middle.y), part.depthCm(), after, when));
    }

    /** The middle of what shows of it in this trench. */
    private static Vector2f middle(Part part, TrenchSite site) {
        Vector2f sum = new Vector2f();
        int n = 0;
        for (float a = -site.halfX(); a <= site.halfX(); a += 0.1f) {
            for (float b = -site.halfZ(); b <= site.halfZ(); b += 0.1f) {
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
     * Pots that have come together. The pieces from one trench join in once its layer is finished and every one
     * of them is clean; what was sold since still counts. More of a pot may lie beyond the edge, and when
     * another trench finds it, the same pot gains those pieces too.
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
        for (List<FindLog.Entry> found : sherds.values()) {
            List<FindLog.Entry> pieces = found.stream().filter(e -> found.stream().filter(o -> o.trench().equals(e.trench()))
                    .allMatch(o -> o.isCleaned() && isLayerFinished(o))).toList();
            if (pieces.size() > 1) {
                FindLog.Entry first = pieces.get(0);
                pots.add(new Pot(catalog.vessel(first.definition().vessel()), Layer.valueOf(first.layer()), pieces));
            }
        }
        return pots;
    }

    /** How many pieces have found their place in a pot. It goes up whenever something new fits. */
    public int fitted() {
        return pots().stream().mapToInt(p -> p.sherds().size()).sum();
    }

    private boolean isLayerFinished(FindLog.Entry find) {
        return all.stream().noneMatch(t -> t.site().name().equals(find.trench()) && !t.isBackfilled()
                && t.layers <= Layer.valueOf(find.layer()).ordinal());
    }

    private FindSpot spot(float x, float z) {
        Anomaly place = zones.anomalyAt(x, z);
        return place == null || place instanceof Anomaly.Hidden ? FindSpot.MEADOW
                : place.name().equals("Old field wall") ? FindSpot.OLD_WALL : FindSpot.EARTHWORK;
    }
}
