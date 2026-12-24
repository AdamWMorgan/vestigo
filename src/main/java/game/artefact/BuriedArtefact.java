package game.artefact;

/** An artefact still in (or freshly out of) the ground. */
public final class BuriedArtefact {
    public final ArtefactDefinition definition;
    public final FindSpot spot;
    public final float x;
    public final float z;
    /** Metres below the turf. */
    public final float depth;
    private boolean recovered;

    BuriedArtefact(ArtefactDefinition definition, FindSpot spot, float x, float z, float depth) {
        this.definition = definition;
        this.spot = spot;
        this.x = x;
        this.z = z;
        this.depth = depth;
    }

    public boolean isRecovered() {
        return recovered;
    }

    public void markRecovered() {
        recovered = true;
    }
}
