package game.artefact;

import java.util.SplittableRandom;

/** How kindly the ground has treated one particular find: decides its finish and its price. */
public enum ConditionGrade {
    PRISTINE("Pristine", 1.6f, 12, 0.06f, 0, -0.15f, 0),
    WORN("Worn", 1, 14, 0.42f, 0.24f, 0.22f, 0.3f),
    CORRODED("Corroded", 0.55f, 17, 0.75f, 0.52f, 0.5f, 0.7f),
    HEAVILY_ENCRUSTED("Heavily encrusted", 0.3f, 21, 1, 0.80f, 0.75f, 1);

    public final String label;
    private final float worth;
    /** Lumps of soil still clinging when it leaves the ground. */
    final int clods;
    /** Loss of the original colour, share of the surface grown over, loss of shine, depth of pitting. */
    final float wear;
    final float cover;
    final float dull;
    final float pitting;

    ConditionGrade(String label, float worth, int clods, float wear, float cover, float dull, float pitting) {
        this.label = label;
        this.worth = worth;
        this.clods = clods;
        this.wear = wear;
        this.cover = cover;
        this.dull = dull;
        this.pitting = pitting;
    }

    /** Asking price for an object worth {@code pounds} in ordinary worn condition. */
    public int value(int pounds) {
        if (pounds == 0) {
            return 0;
        }
        float exact = pounds * worth;
        int step = exact >= 1000 ? 50 : exact >= 100 ? 5 : 1;
        return Math.max(1, Math.round(exact / step) * step);
    }

    static ConditionGrade draw(Surface surface, SplittableRandom rnd) {
        int total = 0;
        for (int odds : surface.odds) {
            total += odds;
        }
        int pick = rnd.nextInt(total);
        int grade = 0;
        while ((pick -= surface.odds[grade]) >= 0) {
            grade++;
        }
        return values()[grade];
    }
}
