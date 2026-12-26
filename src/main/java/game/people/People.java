package game.people;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Everyone who has had the detector since the notebook was found, one after another. The last of them is the player. */
public final class People {
    // --- how long somebody has, in seasons ------------------------------------------------
    private static final int FEWEST = 7;
    private static final int MOST = 10;
    /** Age can begin to show this many seasons before the last one. */
    private static final int EARLIEST_SIGN = 2;

    private final long seed;
    private final List<Person> all = new ArrayList<>();

    /** @param last make this the first person's last season, for test runs */
    public People(long seed, long season, boolean last) {
        this.seed = seed;
        long came = season <= span(1) ? 1 : season;
        all.add(new Person(Voice.FINDER, came, last ? (int) (season - came + 1) : span(came), List.of(), ""));
    }

    /** Drawn once, when somebody first comes through the gate. */
    private int span(long came) {
        return FEWEST + draw(came, 17).nextInt(MOST - FEWEST + 1);
    }

    private SplittableRandom draw(long came, int salt) {
        return new SplittableRandom(seed * 31 + came * 0x9E3779B97F4A7C15L + salt);
    }

    public Person current() {
        return all.get(all.size() - 1);
    }

    /** Everyone but the player, the first of them first. */
    public List<Person> before() {
        return Collections.unmodifiableList(all.subList(0, all.size() - 1));
    }

    public List<Person> all() {
        return Collections.unmodifiableList(all);
    }

    public boolean isLast(long season) {
        return season >= current().lastSeason();
    }

    /** How plainly age shows in this way, 0 to 1. Works for seasons long gone too. */
    public float showing(Sign sign, long season) {
        Person who = all.get(during(season));
        SplittableRandom rnd = draw(who.came(), 71);
        int first = rnd.nextInt(Sign.values().length); // something always shows in good time
        int before = 0;
        for (Sign s : Sign.values()) {
            int own = rnd.nextInt(EARLIEST_SIGN + 1);
            if (s == sign) {
                before = s.ordinal() == first ? EARLIEST_SIGN : own;
            }
        }
        long since = season - (who.lastSeason() - before);
        return since < 0 ? 0 : Math.min(1, 0.4f + 0.3f * since);
    }

    /** Who had the detector in this season, as a place in {@link #all}. */
    public int during(long season) {
        int who = 0;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).came() <= season) {
                who = i;
            }
        }
        return who;
    }

    /** The player puts the notebook down, and somebody else picks it up. */
    public void handOn(List<String> lines, String last, Voice next, long season) {
        Person old = all.remove(all.size() - 1);
        all.add(new Person(old.voice(), old.came(), old.seasons(), lines, last));
        all.add(new Person(next, season, span(season), List.of(), ""));
    }

    /** Puts everyone back as they were. */
    public void restore(List<Person> saved) {
        all.clear();
        all.addAll(saved);
    }

    /** What a save from before anyone grew old becomes: one life so far, with time still to go. */
    public static int spanFor(long seed, long season) {
        return (int) Math.max(new People(seed, 1, false).current().seasons(), season + 3);
    }
}
