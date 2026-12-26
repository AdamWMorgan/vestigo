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
        private final int depthCm;
        private final boolean tidy;
        private boolean cleaned;

        /** @param tidy marks a neat, well-pinpointed recovery */
        public Entry(Specimen specimen, FindSpot spot, int depthCm, boolean tidy) {
            this.specimen = specimen;
            this.definition = specimen.definition();
            this.spot = spot;
            this.depthCm = depthCm;
            this.tidy = tidy;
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

        public int depthCm() {
            return depthCm;
        }

        public boolean tidy() {
            return tidy;
        }

        public boolean isCleaned() {
            return cleaned;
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

    private final List<Entry> entries = new ArrayList<>();
    private final List<Consumer<Entry>> listeners = new ArrayList<>();
    private final int total;

    public FindLog(int total) {
        this.total = total;
    }

    public void onFind(Consumer<Entry> listener) {
        listeners.add(listener);
    }

    public void add(Entry entry) {
        entries.add(entry);
        listeners.forEach(l -> l.accept(entry));
    }

    /** The soil is off: name, era, condition, value and story are known from here on. */
    public void clean(Entry entry) {
        entry.cleaned = true;
    }

    public List<Entry> entries() {
        return Collections.unmodifiableList(entries);
    }

    /** Still waiting for the bench, oldest first. */
    public List<Entry> uncleaned() {
        return entries.stream().filter(e -> !e.cleaned).toList();
    }

    public int total() {
        return total;
    }

    /** Only what has been cleaned can be valued. */
    public int value() {
        return entries.stream().filter(Entry::isCleaned).mapToInt(e -> e.specimen().value()).sum();
    }
}
