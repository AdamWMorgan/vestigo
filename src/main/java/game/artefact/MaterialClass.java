package game.artefact;

/** What a find is made of: drives its detector voice and its journal colour. */
public enum MaterialClass {
    IRON("Iron", "iron", Voice.LOW, 0xA65F3C),
    LEAD("Lead", "lead", Voice.MID, 0x8C8F98),
    BRONZE("Copper alloy", "bronze", Voice.MID, 0xC28A3E),
    SILVER("Silver", "silver", Voice.HIGH, 0xC9D2DA),
    GOLD("Gold", "gold", Voice.HIGH, 0xF0C24A),
    /** No voice: a detector passes straight over it, so it is never among the buried finds of a season. */
    POTTERY("Pottery", "pottery", null, 0xB4613F);

    /** Audio discrimination band. */
    public enum Voice {
        LOW, MID, HIGH
    }

    public final String label;
    /** What a detectorist would call it before anyone has had a proper look. */
    public final String guess;
    /** Null for what a detector cannot hear. */
    public final Voice voice;
    /** sRGB accent used across the interface. */
    public final int accent;

    MaterialClass(String label, String guess, Voice voice, int accent) {
        this.label = label;
        this.guess = guess;
        this.voice = voice;
        this.accent = accent;
    }
}
