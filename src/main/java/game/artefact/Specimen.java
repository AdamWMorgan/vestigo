package game.artefact;

import java.util.SplittableRandom;

/**
 * One particular object, as opposed to the kind of thing it is.
 *
 * @param grain tells apart objects of one kind and condition: no two corrode in the same places
 */
public record Specimen(ArtefactDefinition definition, ConditionGrade condition, int grain) {

    /** The {@code index}th object of a season or a layer: the same seed always gives the same condition. */
    public static Specimen of(ArtefactDefinition definition, long seed, int index) {
        SplittableRandom rnd = new SplittableRandom(seed ^ (index + 1) * 0x9E3779B97F4A7C15L);
        return new Specimen(definition, ConditionGrade.draw(definition.surface(), rnd), rnd.nextInt());
    }

    /** The same object after more years in the ground: that many grades worse, as far as its metal can go. */
    public Specimen aged(int grades) {
        ConditionGrade[] all = ConditionGrade.values();
        int grade = condition.ordinal();
        for (int i = 0; i < grades && grade + 1 < all.length && definition.surface().odds[grade + 1] > 0; i++) {
            grade++;
        }
        return new Specimen(definition, all[grade], grain);
    }

    public int value() {
        return condition.value(definition.valuePounds());
    }
}
