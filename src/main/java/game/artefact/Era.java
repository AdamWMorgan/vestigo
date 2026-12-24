package game.artefact;

public enum Era {
    ROMAN("Roman", "c. AD 43 – 410"),
    MEDIEVAL("Medieval", "c. 1100 – 1500"),
    POST_MEDIEVAL("Post-medieval", "c. 1600 – 1850"),
    MODERN("Modern", "Victorian to last summer");

    public final String label;
    public final String span;

    Era(String label, String span) {
        this.label = label;
        this.span = span;
    }
}
