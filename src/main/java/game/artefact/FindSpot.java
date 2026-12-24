package game.artefact;

/** Parts of the valley with their own story, and so their own kinds of loss. */
public enum FindSpot {
    EARTHWORK("within the earthwork"),
    OLD_WALL("beside the old field wall"),
    FORD("by the ford"),
    BOUNDARY("near the modern boundary"),
    MEADOW("out in the open meadow");

    public final String label;

    FindSpot(String label) {
        this.label = label;
    }
}
