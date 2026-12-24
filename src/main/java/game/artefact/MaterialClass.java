package game.artefact;

/** What a find is made of: drives its detector voice, its journal colour and its stand-in finish. */
public enum MaterialClass {
    IRON("Iron", "iron", Voice.LOW, 0xA65F3C, 0x5A3A28, 0.55f, 0.72f),
    LEAD("Lead", "lead", Voice.MID, 0x8C8F98, 0x77787C, 0.60f, 0.62f),
    BRONZE("Copper alloy", "bronze", Voice.MID, 0xC28A3E, 0x9C7436, 0.85f, 0.42f),
    SILVER("Silver", "silver", Voice.HIGH, 0xC9D2DA, 0xD5D6D2, 1.00f, 0.30f),
    GOLD("Gold", "gold", Voice.HIGH, 0xF0C24A, 0xF2BE4E, 1.00f, 0.24f);

    /** Audio discrimination band. */
    public enum Voice {
        LOW, MID, HIGH
    }

    public final String label;
    /** What a detectorist would call it before anyone has had a proper look. */
    public final String guess;
    public final Voice voice;
    /** sRGB accent used across the interface. */
    public final int accent;
    /** sRGB base colour, metalness and roughness of procedural stand-in models. */
    public final int baseColour;
    public final float metallic;
    public final float roughness;

    MaterialClass(String label, String guess, Voice voice, int accent, int baseColour, float metallic, float roughness) {
        this.label = label;
        this.guess = guess;
        this.voice = voice;
        this.accent = accent;
        this.baseColour = baseColour;
        this.metallic = metallic;
        this.roughness = roughness;
    }
}
