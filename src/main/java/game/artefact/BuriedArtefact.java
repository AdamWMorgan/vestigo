package game.artefact;

/** An artefact still in (or freshly out of) the ground. */
public final class BuriedArtefact {
    public final Specimen specimen;
    public final ArtefactDefinition definition;
    public final FindSpot spot;
    public final float x;
    public final float z;
    /** Metres below the turf. */
    public final float depth;
    /** Which of the keepsakes it is, or {@link #LOST} if nobody meant to leave it. */
    public final int keepsake;
    /** For anything that is not a keepsake. */
    public static final int LOST = -1;
    private boolean recovered;

    BuriedArtefact(Specimen specimen, FindSpot spot, float x, float z, float depth) {
        this(specimen, spot, x, z, depth, LOST);
    }

    public BuriedArtefact(Specimen specimen, FindSpot spot, float x, float z, float depth, int keepsake) {
        this.specimen = specimen;
        this.definition = specimen.definition();
        this.spot = spot;
        this.x = x;
        this.z = z;
        this.depth = depth;
        this.keepsake = keepsake;
    }

    public boolean isRecovered() {
        return recovered;
    }

    public void markRecovered() {
        recovered = true;
    }
}
