package game.trench;

import game.world.TrenchSite;

import java.util.LinkedHashSet;
import java.util.Set;

/** One trench the player has paid for, and how far down it has got. Changed only by {@link Trenches}. */
public final class Trench {
    private final TrenchSite site;
    private final int paid;
    final Set<String> taken = new LinkedHashSet<>();
    boolean begun;
    int layers;
    boolean backfilled;

    Trench(TrenchSite site, int paid) {
        this.site = site;
        this.paid = paid;
    }

    public TrenchSite site() {
        return site;
    }

    public int paid() {
        return paid;
    }

    /** The turf is off. */
    public boolean isBegun() {
        return begun;
    }

    /** Layers dug away so far. */
    public int layers() {
        return layers;
    }

    public boolean isFinished() {
        return layers >= Layer.values().length;
    }

    /** Dug out in an earlier season, filled in and grown over. The ground above is a field like any other. */
    public boolean isBackfilled() {
        return backfilled && isFinished();
    }

    /** Which of its own finds have come out, so that none does twice. */
    public Set<String> taken() {
        return Set.copyOf(taken);
    }
}
