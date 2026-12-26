package game.save;

import java.util.ArrayList;
import java.util.List;

/** What the save file holds, field for field. Every field must be present for a file to count as whole. */
public final class SaveGame {
    /** 2 added the purse and what was sold; 3 added trenches; 4 added what stays in them and the
     *  layer each find lay in; 5 added seasons; 6 added what the detector is fitted with.
     *  Each step up is in {@link SaveSlot}. */
    static final int VERSION = 6;

    int version = VERSION;
    long seed;
    long season;
    int purse;
    Detector detector = new Detector();
    Player player = new Player();
    List<Find> finds = new ArrayList<>();
    List<Hole> holes = new ArrayList<>();
    List<Trench> trenches = new ArrayList<>();
    List<Discovery> discoveries = new ArrayList<>();

    /** Steps bought of each part, 0 being how it came. */
    static final class Detector {
        int coil;
        int pointer;
    }

    static final class Player {
        float x;
        float z;
        float yaw;
        float pitch;
    }

    /** One journal entry. Names rather than positions in a list, so later versions can still make sense of it. */
    static final class Find {
        String id;
        String condition;
        int grain;
        String spot;
        float x;
        float z;
        int depthCm;
        boolean tidy;
        boolean cleaned;
        boolean sold;
        int soldFor;
        /** The anomaly whose trench it came from, or empty if {@code BurialField} put it in the ground. */
        String trench;
        /** The trench layer it lay in, or empty if it was dug up on its own. */
        String layer;
        /** When it came to light. Only finds from the current season can match anything {@code BurialField} buried. */
        long season;
    }

    static final class Hole {
        float x;
        float z;
        float radius;
        float spoilAngle;
        int shape;
        boolean refilled;
    }

    static final class Trench {
        String anomaly;
        float x;
        float z;
        float yaw;
        int paid;
        boolean begun;
        int layers;
        List<String> taken;
        boolean backfilled;
    }

    static final class Discovery {
        String feature;
        String trench;
        String spot;
        float x;
        float z;
        float yaw;
        int depthCm;
        int after;
        long season;
    }

    public long seed() {
        return seed;
    }

    public long season() {
        return season;
    }
}
