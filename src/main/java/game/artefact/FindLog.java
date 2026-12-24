package game.artefact;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/** Everything recovered so far, in order of discovery. */
public final class FindLog {
    /** One journal entry. {@code tidy} marks a neat, well-pinpointed recovery. */
    public record Entry(ArtefactDefinition definition, FindSpot spot, int depthCm, boolean tidy) {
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

    public List<Entry> entries() {
        return Collections.unmodifiableList(entries);
    }

    public int total() {
        return total;
    }

    public int value() {
        return entries.stream().mapToInt(e -> e.definition().valuePounds()).sum();
    }
}
