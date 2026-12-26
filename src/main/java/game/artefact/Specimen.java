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

    public int value() {
        return condition.value(definition.valuePounds());
    }
}
