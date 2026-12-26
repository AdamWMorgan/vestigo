package game.trench;

import game.world.TrenchSite;


/** One trench the player has paid for, and how far down it has got. Changed only by {@link Trenches}. */
public final class Trench {
    private final TrenchSite site;
    private final int paid;
    boolean begun;
    int layers;
    long filled;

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

    /** The season in which it was filled in, or 0 while it is open. */
    public long filled() {
        return filled;
    }

    /** Filled in and turfed over, dug to the bottom or not. The ground above is a field like any other. */
    public boolean isBackfilled() {
        return filled > 0;
    }
}
