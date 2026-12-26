package game.artefact;

/**
 * A pot that went into the ground in pieces. The pieces are finds like any other, called
 * {@code samian_bowl.0} and so on; see {@link ArtefactCatalog#sherd}.
 *
 * @param id     stable identifier, and the mesh key of the whole pot
 * @param height real height in centimetres
 */
public record Vessel(String id, String name, Era era, Surface surface, int height, String note) {
    /** Every pot breaks into this many: the base, then the body, then the rim. */
    public static final int PIECES = 8;

    public String sherdKey(int piece) {
        return id + "_sherd_" + piece;
    }
}
