package game.past;

/** Shapes the stand-in models can take. A new age picks from these, with sizes and colours of its own. */
public enum Form {
    /** A length of wall in stone and limewash, whole or with something in it. */
    WALL, WINDOW, DOORWAY,
    /** Posts with daub between them. */
    WATTLE,
    DRYSTONE, MASONRY, HURDLE,
    /** Turves in rows, steep at the front, sloping away behind, with boards to walk on. */
    RAMPART,
    /** A length of pitched roof, ridge along x. */
    TILES, THATCH,
    /** A roof for something round. */
    CONE,
    /** What closes the end of a pitched roof: a triangle across z. */
    GABLE,
    HEARTH, KILN,
    TABLE, CLOAK_PEG, BOWL, CHEST, SPEARS, TIMBER,
    FIGURE,
    /** The very model a trench shows, see {@link game.artefact.Feature}. */
    AS_FOUND
}
