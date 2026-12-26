package game.trench;

import com.jme3.math.Vector2f;
import game.artefact.ArtefactCatalog;
import game.artefact.ArtefactDefinition;
import game.artefact.BurialField;
import game.artefact.BuriedArtefact;
import game.artefact.FindLog;
import game.artefact.FindSpot;
import game.artefact.Specimen;
import game.world.Anomaly;
import game.world.SurveyZones;
import game.world.TrenchSite;
import game.world.TrenchSites;
import game.world.TrenchWorks;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.SplittableRandom;
import java.util.function.Consumer;

/** Every trench in this land: what one costs, who has claim to what lies in it, and what comes out. */
public final class Trenches {
    // --- prices, in pounds: a careful player earns this from about ten ordinary finds ------
    public static final int PRICE = 150;

    /** Finds in each layer, fewest and most. */
    private static final int FEWEST = 1;
    private static final int MOST = 2;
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

    private final long seed;
    private final SurveyZones zones;
    private final TrenchSites sites;
    private final ArtefactCatalog catalog;
    private final BurialField burials;
    private final FindLog finds;
    private final List<Trench> all = new ArrayList<>();
    private final List<Consumer<Trench>> pegged = new ArrayList<>();
    private Runnable changed = () -> { };

    public Trenches(long seed, SurveyZones zones, TrenchSites sites, ArtefactCatalog catalog, BurialField burials, FindLog finds) {
        this.seed = seed;
        this.zones = zones;
        this.sites = sites;
        this.catalog = catalog;
        this.burials = burials;
        this.finds = finds;
    }

    /** Told of every trench as it appears, newly paid for or restored from an earlier visit. */
    public void onPegged(Consumer<Trench> listener) {
        pegged.add(listener);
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
        pegged.forEach(l -> l.accept(trench));
    }

    /** Puts back a trench from an earlier visit, without announcing it as a change. */
    public void restore(TrenchSite site, int paid, boolean begun, int layers, Collection<String> taken) {
        Trench trench = new Trench(site, paid);
        trench.begun = begun;
        trench.layers = layers;
        trench.taken.addAll(taken);
        add(trench);
    }

    // --- digging -----------------------------------------------------------------------

    /** True where the ground belongs to a trench, and the detector and spade have no more business. */
    public boolean claims(float x, float z) {
        for (Trench t : all) {
            if (t.site().distance(x, z) < CLAIM) {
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

    private static int depth(int layer, float into) {
        return Math.round(100 * (layer + into) * TrenchWorks.LAYER_DEPTH) + 3;
    }

    /** Lifts a find into the satchel, as muddy as any other. */
    public void take(Trench trench, Loose find) {
        if (find.buried != null) { // still one of the season's own burials, and saved as such
            find.buried.markRecovered();
            finds.add(new FindLog.Entry(find.specimen, find.buried.spot, find.buried.x, find.buried.z, find.depthCm, true));
            return;
        }
        if (trench.taken.add(find.key)) {
            Vector2f p = trench.site().toWorld(find.at.x, find.at.y);
            finds.add(new FindLog.Entry(find.specimen, spot(trench.site().anomaly()), p.x, p.y, find.depthCm, true,
                    trench.site().anomaly()));
        }
    }

    private static FindSpot spot(String anomaly) {
        return anomaly.startsWith("Hidden") ? FindSpot.MEADOW : anomaly.equals("Old field wall") ? FindSpot.OLD_WALL : FindSpot.EARTHWORK;
    }
}
