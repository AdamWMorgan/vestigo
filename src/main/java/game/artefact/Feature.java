package game.artefact;

/** Something too big, and too much part of its place, to come out of the ground. */
public enum Feature {
    MOSAIC("Mosaic Panel", "a mosaic floor", "mosaic", 1.10f, 0.85f, 0.05f,
            "Thousands of little cubes of stone and tile, each pressed by hand into wet mortar. "
                    + "Whoever walked on this had money, and liked it to show."),
    HEARTH("Tiled Hearth", "a hearth", "hearth", 0.68f, 0.58f, 0.11f,
            "Tiles set on edge and baked red and black by years of fires. Somebody cooked here, "
                    + "sat up late, and swept the ashes to one side."),
    KILN("Keyhole Kiln", "a kiln", "kiln", 0.98f, 0.62f, 0.15f,
            "Shaped like a keyhole. The fire burned at the narrow end and drew its heat through to the "
                    + "round chamber, where pots, tiles or damp grain were stacked."),
    WALL("Wall Footing", "the foot of a wall", "wall_footing", 1.85f, 0.36f, 0.16f,
            "Two neat faces of squared stone with rubble and mortar packed between. The wall above was "
                    + "carted off long ago, but nobody troubles to steal a foundation.");

    public final String label;
    /** e.g. "a hearth", for the middle of a sentence. */
    public final String phrase;
    /** Looked up by {@link AssetRegistry}. */
    public final String meshKey;
    /** Half its length and width in metres, and how far it stands above the clay. */
    public final float halfX;
    public final float halfZ;
    public final float rise;
    public final String note;

    Feature(String label, String phrase, String meshKey, float halfX, float halfZ, float rise, String note) {
        this.label = label;
        this.phrase = phrase;
        this.meshKey = meshKey;
        this.halfX = halfX;
        this.halfZ = halfZ;
        this.rise = rise;
        this.note = note;
    }
}
