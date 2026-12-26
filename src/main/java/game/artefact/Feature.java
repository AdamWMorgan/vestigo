package game.artefact;

/** Something too big, and too much part of its place, to come out of the ground. */
public enum Feature {
    MOSAIC("Mosaic Panel", "a mosaic floor", "mosaic", 1.10f, 0.85f, 0.05f,
            "Thousands of little cubes of stone and tile, each pressed by hand into wet mortar. "
                    + "Whoever walked on this had money, and liked it to show."),
    HEARTH("Tiled Hearth", "a hearth", "hearth", 0.68f, 0.58f, 0.11f,
            "Tiles set on edge and baked red and black by years of fires. Perhaps somebody sat up late here, "
                    + "after the others had gone to bed, and swept the ashes to one side."),
    KILN("Keyhole Kiln", "a kiln", "kiln", 0.98f, 0.62f, 0.15f,
            "Shaped like a keyhole. The fire burned at the narrow end and drew its heat through to the "
                    + "round chamber, where pots, tiles or damp grain were stacked."),
    WALL("Wall Footing", "the foot of a wall", "wall_footing", 1.85f, 0.36f, 0.16f,
            "Two neat faces of squared stone with rubble and mortar packed between. The wall above was carted off "
                    + "long ago, perhaps for a barn or a church, by people who saw no sense in wasting good stone."),
    FLOOR("Flagged Floor", "a stone floor", "floor", 0.50f, 0.50f, 0.045f,
            "Big flat stones, fitted close and worn smooth down the middle of the room. You can tell where "
                    + "the furniture stood, because nobody walked there."),
    ROAD("Cobbled Road", "a cobbled road", "road", 0.50f, 0.50f, 0.07f,
            "River cobbles rammed into gravel and cambered to shed the rain. Carts have polished two shallow "
                    + "ruts into it, just as far apart as you would expect."),
    DITCH("Silted Ditch", "an old ditch", "", 0, 0, 0,
            "A dark stripe across the yellow clay. It silted up a little every winter, with leaves, mud and "
                    + "whatever fell in, until only the soil remembered it.");

    public final String label;
    /** e.g. "a hearth", for the middle of a sentence. */
    public final String phrase;
    /** Looked up by {@link AssetRegistry}. Empty for a ditch, which is only soil of another colour. */
    public final String meshKey;
    /**
     * Half the length and width of its model in metres, and how far it stands above the clay. Walls, floors
     * and roads can be any size: the model is laid end to end, or side by side, to fill them.
     */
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
