package game.save;

import java.util.ArrayList;
import java.util.List;

/** What the save file holds, field for field. Every field must be present for a file to count as whole. */
public final class SaveGame {
    /** 2 added the purse and what was sold; 3 added trenches; 4 added what stays in them and the
     *  layer each find lay in; 5 added seasons; 6 added what the detector is fitted with;
     *  7 tied trenches to the plan of the buried land; 8 let them be any size, anywhere, and filled in at
     *  any time; 9 added the old notebook and finds laid back in the ground; 10 added everyone who has had the
     *  detector, and what they left behind; 11 added what they wondered about, and what they made of it.
     *  Each step up is in {@link SaveSlot}. */
    static final int VERSION = 11;

    int version = VERSION;
    long seed;
    long season;
    int purse;
    Detector detector = new Detector();
    Notebook notebook = new Notebook();
    /** Everyone who has had the detector, the first of them first. The last one is the player. */
    List<Person> people = new ArrayList<>();
    /** Left in the ground on purpose. Not one of them belongs to a season, so {@code BurialField} knows nothing of them. */
    List<Keepsake> keepsakes = new ArrayList<>();
    Player player = new Player();
    List<Find> finds = new ArrayList<>();
    List<Hole> holes = new ArrayList<>();
    List<Trench> trenches = new ArrayList<>();
    List<Discovery> discoveries = new ArrayList<>();
    /** Everything lifted out of the buried land for good, by id, whichever trench it was in. */
    List<String> taken = new ArrayList<>();
    /** A page for each place somebody has begun to wonder about. Which story is true is never written down. */
    List<Mystery> mysteries = new ArrayList<>();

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
        /** How many of the detectorists' own sections have been read. */
        int chapters;
    }

    static final class Person {
        String voice;
        /** Their first season, and how many they get. */
        long came;
        int seasons;
        /** What they wrote about themselves, and then the last thing they wrote. Empty while they are still here. */
        List<String> lines;
        String last;
    }

    static final class Keepsake {
        String id;
        String condition;
        int grain;
        String spot;
        float x;
        float z;
        /** In metres. */
        float depth;
        /** The season it was left, and whose it was: a place in the list of people, or -1 for the first writer. */
        long left;
        int by;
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
        /** Buried again by somebody who was leaving. Neither sold nor returned as well. */
        boolean left;
        /** Its place in the list of keepsakes, or -1 for anything nobody meant to leave. */
        int keepsake;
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

    static final class Mystery {
        /** Which place, and which question, see {@code game.mystery.Tales}. */
        String place;
        String riddle;
        /** In the order they were written. */
        List<Jotting> notes = new ArrayList<>();
        /** What somebody thinks happened, or empty. */
        String answer;
        /** Whose answer that is, a place in the list of people, how many notes there were by then, and whether it replaced another. */
        int by;
        int after;
        boolean again;
    }

    static final class Jotting {
        String clue;
        /** Who wrote it, a place in the list of people. */
        int by;
    }

    public long seed() {
        return seed;
    }

    public long season() {
        return season;
    }
}
