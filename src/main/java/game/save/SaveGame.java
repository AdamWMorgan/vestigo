package game.save;

import java.util.ArrayList;
import java.util.List;

/** What the save file holds, field for field. Every field must be present for a file to count as whole. */
public final class SaveGame {
    /** 2 added the purse and what was sold; 3 added trenches; 4 added what stays in them and the
     *  layer each find lay in; 5 added seasons; 6 added what the detector is fitted with;
     *  7 tied trenches to the plan of the buried land; 8 let them be any size, anywhere, and filled in at
     *  any time; 9 added the old notebook and finds laid back in the ground. Each step up is in {@link SaveSlot}. */
    static final int VERSION = 9;

    int version = VERSION;
    long seed;
    long season;
    int purse;
    Detector detector = new Detector();
    Notebook notebook = new Notebook();
    Player player = new Player();
    List<Find> finds = new ArrayList<>();
    List<Hole> holes = new ArrayList<>();
    List<Trench> trenches = new ArrayList<>();
    List<Discovery> discoveries = new ArrayList<>();
    /** Everything lifted out of the buried land for good, by id, whichever trench it was in. */
    List<String> taken = new ArrayList<>();

    /** Steps bought of each part, 0 being how it came. */
    static final class Detector {
        int coil;
        int pointer;
    }

    /** How many pages have come loose and how many of those have been read, and what loosened them. */
    static final class Notebook {
        boolean noticed;
        int loose;
        int read;
        List<String> moments = new ArrayList<>();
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
        /** Laid back where it was found. Never sold as well. */
        boolean returned;
        /** The name of the trench it came from, or empty if {@code BurialField} put it in the ground. */
        String trench;
        /** The trench layer it lay in, or empty if it was dug up on its own. */
        String layer;
        /** Its id in the plan of the land, or empty. */
        String source;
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
        /** Its own, e.g. "Trench 3". Until version 7 it was that of the anomaly it cut into. */
        String name;
        float x;
        float z;
        float yaw;
        /** In metres. */
        float length;
        float width;
        int paid;
        boolean begun;
        int layers;
        /** The season it was filled in, or 0 while it is open. */
        long filled;
    }

    static final class Discovery {
        /** Its id in the plan of the land. */
        String part;
        String feature;
        /** The names of the trenches that show some of it, and how much of the whole that comes to, 0 to 1. */
        List<String> trenches;
        float seen;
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
