package game.player;

import game.artefact.FindLog;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * What the detector is fitted with. Everything about upgrades that is worth tuning is here: prices, names and
 * effects. They only change what the detector hears and reads. Digging never looks at them, so nothing in the
 * ground is out of reach of the detector you start with.
 */
public final class Kit {
    /** One thing to fit, and what it costs in pounds. */
    public record Step(String name, String note, int price) {
    }

    /**
     * The two parts that can be improved, a step at a time. For the price of a 4 x 3 m trench (£150, about ten ordinary
     * finds) you can have any one first step, but not both.
     */
    public enum Part {
        COIL(new Step("Wide coil", "Hears finds a little further off as you sweep. You still dig from just as close.", 140),
                new Step("Widest coil", "With a second brass ring, it hears further still. You dig from just as close.", 240)),
        POINTER(new Step("Fine pinpointer", "Pinpointing tightens closer in, and depth reads to 2 cm instead of 5 as you sweep.", 110),
                new Step("Finest pinpointer", "Tighter still, with sights on the coil. Depth reads to the centimetre as you sweep.", 190));

        private final List<Step> steps;

        Part(Step... steps) {
            this.steps = List.of(steps);
        }

        /** How many steps there are to buy. */
        public int steps() {
            return steps.size();
        }
    }

    // --- effects: the detector you start with, then each step ------------------------------
    private static final float[] SWEEP_REACH = {1.45f, 1.65f, 1.85f}; // metres
    private static final float[] COIL_RADIUS = {0.17f, 0.195f, 0.22f}; // metres
    /** How steeply the signal falls away from the centre while pinpointing. */
    private static final float[] FOCUS = {1.25f, 1.9f, 2.6f};
    /** While sweeping, depth is read to the nearest so many cm. */
    private static final int[] DEPTH_STEP = {5, 2, 1};

    private final FindLog finds;
    private final Map<Part, Integer> fitted = new EnumMap<>(Part.class);
    private final List<Runnable> listeners = new ArrayList<>();

    public Kit(FindLog finds) {
        this.finds = finds;
    }

    public void onChange(Runnable listener) {
        listeners.add(listener);
    }

    /** Steps fitted so far: 0 is how it came. */
    public int fitted(Part part) {
        return fitted.getOrDefault(part, 0);
    }

    /** The next step on offer, or null once there is nothing finer. */
    public Step next(Part part) {
        return fitted(part) < part.steps() ? part.steps.get(fitted(part)) : null;
    }

    /** The last step fitted, or null while the part is as it came. */
    public Step current(Part part) {
        return fitted(part) == 0 ? null : part.steps.get(fitted(part) - 1);
    }

    /** Pays for the next step and fits it, as one change. @return false, and nothing spent, if that cannot be done */
    public boolean buy(Part part) {
        Step step = next(part);
        if (step == null || !finds.spend(step.price())) {
            return false;
        }
        fitted.put(part, fitted(part) + 1);
        listeners.forEach(Runnable::run);
        return true;
    }

    /** Puts back what was fitted on an earlier visit, without announcing it as a change. */
    public void restore(Part part, int steps) {
        fitted.put(part, steps);
    }

    float sweepReach() {
        return SWEEP_REACH[fitted(Part.COIL)];
    }

    /** What the coil hears as it comes, and so how near a find must be before a spade can reach it. */
    static float plainSweepReach() {
        return SWEEP_REACH[0];
    }

    float coilRadius() {
        return COIL_RADIUS[fitted(Part.COIL)];
    }

    float focus() {
        return FOCUS[fitted(Part.POINTER)];
    }

    static float plainFocus() {
        return FOCUS[0];
    }

    int depthStep() {
        return DEPTH_STEP[fitted(Part.POINTER)];
    }
}
