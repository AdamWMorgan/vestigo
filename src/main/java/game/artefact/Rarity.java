package game.artefact;

public enum Rarity {
    COMMON("Common", 1, 10),
    UNCOMMON("Uncommon", 2, 6),
    RARE("Rare", 3, 2),
    TREASURE("Treasure", 4, 0); // outside the ordinary draw: BurialField gives each one a slim chance of its own

    public final String label;
    public final int stars;
    final int weight;

    Rarity(String label, int stars, int weight) {
        this.label = label;
        this.stars = stars;
        this.weight = weight;
    }
}
