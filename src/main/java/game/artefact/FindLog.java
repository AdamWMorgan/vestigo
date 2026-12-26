package game.artefact;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/**
 * Everything recovered so far, in order of discovery. Finds arrive caked in soil; what they
 * really are stays under wraps until {@link #clean} is called at the bench.
 */
public final class FindLog {
    /** One find in the satchel or, once cleaned, one full journal entry. */
    public static final class Entry {
        private final Specimen specimen;
        private final ArtefactDefinition definition;
        private final FindSpot spot;
        private final float x;
        private final float z;
        private final int depthCm;
        private final boolean tidy;
        private final String trench;
        private final String layer;
        private final String source;
        private final long season;
        private final int keepsake;
        private boolean cleaned;
        private boolean sold;
        private int soldFor;
        private boolean returned;
        private boolean left;

        /**
         * @param x    where it came out of the ground
         * @param z    where it came out of the ground
         * @param tidy marks a neat, well-pinpointed recovery
         */
        public Entry(Specimen specimen, FindSpot spot, float x, float z, int depthCm, boolean tidy, long season) {
            this(specimen, spot, x, z, depthCm, tidy, "", "", "", season, BuriedArtefact.LOST);
        }

        /**
         * @param trench the anomaly whose trench held it, or empty for anything the season itself had buried
         * @param layer  name of the trench layer it lay in, or empty if it was dug up on its own
         * @param source id of its place in the plan of the land, or empty for anything else
         * @param season   the season it came to light
         * @param keepsake which of the keepsakes it is, or {@link BuriedArtefact#LOST}
         */
        public Entry(Specimen specimen, FindSpot spot, float x, float z, int depthCm, boolean tidy, String trench, String layer, String source,
                     long season, int keepsake) {
            this.specimen = specimen;
            this.definition = specimen.definition();
            this.spot = spot;
            this.x = x;
            this.z = z;
            this.depthCm = depthCm;
            this.tidy = tidy;
            this.trench = trench;
            this.layer = layer;
            this.source = source;
            this.season = season;
            this.keepsake = keepsake;
        }

        public Specimen specimen() {
            return specimen;
        }

        public ArtefactDefinition definition() {
            return definition;
        }

        public FindSpot spot() {
            return spot;
        }

        public float x() {
            return x;
        }

        public float z() {
            return z;
        }

        public String trench() {
            return trench;
        }

        public String layer() {
            return layer;
        }

        public String source() {
            return source;
        }

        public long season() {
            return season;
        }

        /** Which of the keepsakes it is, or {@link BuriedArtefact#LOST}. */
        public int keepsake() {
            return keepsake;
        }

        /** Somebody buried it on purpose, so it says nothing about the place, and it has no price. */
        public boolean isKeepsake() {
            return keepsake != BuriedArtefact.LOST;
        }

        public int depthCm() {
            return depthCm;
        }

        public boolean tidy() {
            return tidy;
        }

        public boolean isCleaned() {
            return cleaned;
        }

        public boolean isSold() {
            return sold;
        }

        /** What it fetched, whatever such things may be worth later. */
        public int soldFor() {
            return soldFor;
        }

        /** Laid back in the ground where it was found, for good. */
        public boolean isReturned() {
            return returned;
        }

        /** Buried again by somebody who was leaving, to be found by somebody else. */
        public boolean isLeft() {
            return left;
        }

        /** Recognised and still in the satchel, so it can be laid back or left behind. */
        public boolean isInHand() {
            return cleaned && !sold && !returned && !left;
        }

        public boolean isForSale() {
            return isInHand() && !isKeepsake();
        }

        /** The true name once cleaned, a hopeful guess before. */
        public String title() {
            return cleaned ? definition.name() : definition.provisionalName();
        }

        /** e.g. "Soil-encrusted bronze disc". */
        public String firstImpression() {
            return "Soil-encrusted " + definition.material().guess + " " + definition.shape();
        }

        /** Weighed in the palm, mud and all. */
        public String roughWeight() {
            int g = definition.grams();
            if (g < 5) {
                return "a few grams";
            }
            int step = g < 60 ? 5 : 50;
            return "about " + Math.max(step, Math.round(g * 1.15f / step) * step) + " g";
        }
    }

    /**
     * Something uncovered in a trench and left where it lies. It is known at once, and never for sale.
     *
     * @param part     id of its place in the plan of the land
     * @param trenches the anomalies whose trenches show some of it
     * @param seen     how much of the whole of it they show, 0 to 1. Kept for the record, never told
     * @param x        where it was first seen, like z
     * @param yaw      which way it runs there
     * @param after    how many finds had been made before it, which gives it its place in the journal
     * @param season   the season it came to light
     */
    public record Discovery(String part, Feature feature, List<String> trenches, float seen, FindSpot spot, float x, float z, float yaw,
                            int depthCm, int after, long season) {
        public Discovery {
            trenches = List.copyOf(trenches);
        }
    }

    private final List<Entry> entries = new ArrayList<>();
    private final List<Discovery> discoveries = new ArrayList<>();
    private final List<Runnable> discoveryListeners = new ArrayList<>();
    private final List<Consumer<Entry>> listeners = new ArrayList<>();
    private final List<Consumer<Entry>> cleanListeners = new ArrayList<>();
    private final List<Runnable> saleListeners = new ArrayList<>();
    private final List<Runnable> returnListeners = new ArrayList<>();
    private int purse;

    public void onFind(Consumer<Entry> listener) {
        listeners.add(listener);
    }

    public void onClean(Consumer<Entry> listener) {
        cleanListeners.add(listener);
    }

    public void onSale(Runnable listener) {
        saleListeners.add(listener);
    }

    public void onReturn(Runnable listener) {
        returnListeners.add(listener);
    }

    public void add(Entry entry) {
        entries.add(entry);
        listeners.forEach(l -> l.accept(entry));
    }

    /** Puts back an entry from an earlier visit, without announcing it. */
    public void restore(Entry entry, boolean cleaned, boolean sold, int soldFor, boolean returned, boolean left) {
        entry.cleaned = cleaned;
        entry.sold = sold;
        entry.soldFor = soldFor;
        entry.returned = returned && cleaned && !sold;
        entry.left = left && cleaned && !sold && !entry.returned;
        entries.add(entry);
    }

    /** Out of the satchel and into the ground. Whoever does this announces it. */
    public void leave(Entry entry) {
        entry.left = true;
    }

    public void onDiscovery(Runnable listener) {
        discoveryListeners.add(listener);
    }

    public void announceDiscovery() {
        discoveryListeners.forEach(Runnable::run);
    }

    /** Writes one up without a word, perhaps from an earlier visit. */
    public void restore(Discovery discovery) {
        discoveries.add(discovery);
    }

    /** More of the same thing has been seen. */
    public void widen(Discovery known, Discovery now) {
        discoveries.set(discoveries.indexOf(known), now);
    }

    public List<Discovery> discoveries() {
        return Collections.unmodifiableList(discoveries);
    }

    public void restorePurse(int pounds) {
        purse = pounds;
    }

    /** The soil is off: name, era, condition, value and story are known from here on. */
    public void clean(Entry entry) {
        entry.cleaned = true;
        cleanListeners.forEach(l -> l.accept(entry));
    }

    /**
     * Turns finds into pocket money. What was learned from them stays: the journal entry, the pin on the
     * map and the sites they gave away. Anything not for sale is left alone.
     */
    public void sell(List<Entry> lot) {
        boolean any = false;
        for (Entry entry : lot) {
            if (entry.isForSale()) {
                entry.sold = true;
                entry.soldFor = entry.specimen().value();
                purse += entry.soldFor;
                any = true;
            }
        }
        if (any) {
            saleListeners.forEach(Runnable::run);
        }
    }

    /**
     * Puts a find back where it came from. Nobody pays, and it never turns up again; the journal entry, the pin
     * and whatever it gave away all stay.
     */
    public void layBack(Entry entry) {
        if (entry.isInHand()) {
            entry.returned = true;
            returnListeners.forEach(Runnable::run);
        }
    }

    /** Takes money out of the purse if there is enough. The spender announces what it bought. */
    public boolean spend(int pounds) {
        if (pounds > purse) {
            return false;
        }
        purse -= pounds;
        return true;
    }

    /** Puts back money for something that was never used. Whoever gives it back announces why. */
    public void refund(int pounds) {
        purse += pounds;
    }

    /** Pounds in hand. */
    public int purse() {
        return purse;
    }

    /** Scrap that has been cleaned and not yet sold. */
    public List<Entry> scrap() {
        return entries.stream().filter(e -> e.isForSale() && e.definition().scrap()).toList();
    }

    public List<Entry> entries() {
        return Collections.unmodifiableList(entries);
    }

    /** Still waiting for the bench, oldest first. */
    public List<Entry> uncleaned() {
        return entries.stream().filter(e -> !e.cleaned).toList();
    }

    /** Different things identified so far; pieces of one sort of pot are one thing. How many more there might be is never said. */
    public int kinds() {
        return (int) entries.stream().filter(e -> e.isCleaned() && !e.isKeepsake()).map(Entry::definition)
                .map(d -> d.vessel().isEmpty() ? d.id() : d.vessel()).distinct().count();
    }

    public int eras() {
        return (int) entries.stream().filter(e -> e.isCleaned() && !e.isKeepsake()).map(e -> e.definition().era()).distinct().count();
    }

    /** e.g. "3 kinds, 2 eras", or empty before anything has been recognised. */
    public String progress() {
        int kinds = kinds();
        int eras = eras();
        return kinds == 0 ? "" : kinds + (kinds == 1 ? " kind, " : " kinds, ") + eras + (eras == 1 ? " era" : " eras");
    }

    /** What the finds still in hand would fetch. Only what has been cleaned can be valued. */
    public int unsoldValue() {
        return worth(entries.stream().filter(Entry::isForSale).toList());
    }

    public static int worth(List<Entry> lot) {
        return lot.stream().mapToInt(e -> e.specimen().value()).sum();
    }
}
