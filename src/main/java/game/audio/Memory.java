package game.audio;

/** One faint sound out of a rare find's past, heard as the last of the soil comes off. */
public enum Memory {
    /** Boots in step, a long way off. */
    MARCH,
    /** Coins counted onto a wooden table. */
    COUNTING,
    /** The river, and one small splash. */
    SPLASH,
    /** Water dripping in a big stone room. */
    DRIPS,
    /** One distant horn. */
    HORN;

    /** What this find remembers, or null for the many that keep it to themselves. */
    public static Memory of(String find) {
        return switch (find) {
            case "spearhead" -> MARCH;
            case "denarius" -> COUNTING;
            case "aureus" -> SPLASH;
            case "intaglio_ring" -> DRIPS;
            case "eagle_mount" -> HORN;
            default -> null;
        };
    }
}
