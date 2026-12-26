package game.save;

import java.util.ArrayList;
import java.util.List;

/** What the save file holds, field for field. Every field must be present for a file to count as whole. */
public final class SaveGame {
    /** 2 added the purse and what was sold. */
    static final int VERSION = 2;

    int version = VERSION;
    long seed;
    long season;
    int purse;
    Player player = new Player();
    List<Find> finds = new ArrayList<>();
    List<Hole> holes = new ArrayList<>();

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
    }

    static final class Hole {
        float x;
        float z;
        float radius;
        float spoilAngle;
        int shape;
        boolean refilled;
    }

    public long seed() {
        return seed;
    }

    public long season() {
        return season;
    }
}
