package game.notebook;

import game.people.People;
import game.people.Person;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The old notebook that came with the detector. Its pages have been wet and come apart one at a time, always in
 * the same order: every quiet first in the field loosens one more, and so does every new season. Whoever wrote it
 * is never named, and nothing here ever says how many pages there are. After theirs come two leaves for everyone
 * who has handed the detector on since.
 */
public final class Notebook {
    /** Things that loosen a page, the first time each has happened. */
    public enum Moment {
        CLEANED, REFILLED, SOLD, EMPTY_TRENCH, UNCOVERED, REMEMBERED, NAMED, MENDED, RETURNED
    }

    /** Inside the cover. The rest of it has run in the rain. */
    public static final String COVER = "If found, please return to";
    /** Page after page of nothing, once the last one written on has come loose. */
    private static final int BLANKS = 5;
    private static final List<String> PAGES = List.of(
            "Got the machine home. The man in the shop said I'd soon get used to the noise. M. says people have been "
                    + "saying that about me for years. Four hours in the meadow, three nails and a wet knee. Going again "
                    + "tomorrow.",
            "Went to the farm to ask properly. Yes, if I shut the gate and fill my holes in. Then the price of feed, "
                    + "the brother-in-law, and a ewe called Margaret who can open latches. It was dark by the time I got to the "
                    + "meadow. Still. Yes.",
            "Carried the old table down to the path, to keep the mud out of the kitchen. That was M.'s idea. M. came "
                    + "down after to see that I'd put it straight. I had not put it straight.",
            "A boot stud today, nothing to look at. Cleaned it anyway, and sat for a while with it in my hand. I "
                    + "expect somebody was tired on this hill. I don't know why that should be a comfort.",
            "Dug an hour for a signal as clear as a church bell. Ring-pull. Dug five minutes for one I nearly walked "
                    + "past. Also a ring-pull. M. says the past was mostly picnics.",
            "M. brought the flask down and sat on the wall, and said the lambs sounded like a badly run school. Found "
                    + "nothing all day. I'm only writing it down because I'd like to remember it.",
            "Some evenings I switch the machine off and stand still. The light goes thick over the old bank, and I "
                    + "could swear the fence isn't there. Haven't mentioned it to anyone. M. asked what I was smiling at.",
            "A little bronze ring. It fits nobody I know. I had it in my pocket as far as the gate, then went back "
                    + "and put it where I'd found it, and trod the turf down. M. asked if I'd had any luck. I said I thought "
                    + "so.",
            "Rain since Tuesday. Went through the tins with the lamp on. I used to like knowing what everything was "
                    + "worth. Now I mostly wonder if anyone went back to look for it.",
            "Took two mugs down, out of habit. Brought two back. Went as far as the ford and didn't switch on. I'd "
                    + "always thought of it as a quiet meadow.",
            "The farmer came and leaned on the gate and said nothing for some time, which was kind. Then asked if I "
                    + "was finding much. A bit, I said. We looked at the hill. Margaret is out again.",
            "Good clear evening, and a signal I haven't heard before. Not iron. Not quite anything. Too dark to start "
                    + "on it now, and it has waited this long. I'll go down first thing and");

    /**
     * One of the two leaves somebody left.
     *
     * @param who     a place in {@link People#all}
     * @param closing the second one, with only the last thing they wrote on it, if anything
     */
    public record Leaf(int who, Person person, boolean closing) {
    }

    private final People people;
    private final Set<String> moments = new LinkedHashSet<>();
    private final List<Runnable> listeners = new ArrayList<>();
    private boolean noticed;
    private int loose;
    private int read;
    private int chapters;

    public Notebook(People people) {
        this.people = people;
    }

    /** Told whenever there is something new to remember about it. */
    public void onChange(Runnable listener) {
        listeners.add(listener);
    }

    public void happened(Moment moment) {
        note(moment.name());
    }

    /** The first season has none: that is when the notebook is found. */
    public void turned(long season) {
        if (season > 1) {
            note("SEASON_" + season);
        }
    }

    private void note(String moment) {
        if (moments.add(moment)) {
            changed();
        }
    }

    /** Whether another page is ready to come away. */
    public boolean isLoosening() {
        return loose < Math.min(moments.size(), PAGES.size());
    }

    public void loosen() {
        if (isLoosening()) {
            loose++;
            changed();
        }
    }

    /** Whether the last page written on has come away. */
    public boolean isFinished() {
        return loose == PAGES.size();
    }

    /** Whether the player has been told there is a notebook at all. */
    public boolean isNoticed() {
        return noticed;
    }

    public void notice() {
        noticed = true;
        changed();
    }

    /** The furthest leaf that will turn. 0 is the inside of the cover. */
    public int last() {
        return loose + 2 * people.before().size() + (isFinished() ? BLANKS : 0);
    }

    /** What the first writer put on a leaf after the cover, or nothing. */
    public String page(int leaf) {
        return leaf <= loose ? PAGES.get(leaf - 1) : "";
    }

    /** Whose leaf this is, if it belongs to somebody who had the detector after the first writer, or null. */
    public Leaf leaf(int leaf) {
        int after = leaf - loose - 1;
        int who = after / 2;
        return after < 0 || who >= people.before().size() ? null : new Leaf(who, people.before().get(who), after % 2 == 1);
    }

    /** The first page nobody has looked at yet, or -1. */
    public int unread() {
        return read < loose ? read + 1 : chapters < people.before().size() ? loose + 1 + 2 * chapters : -1;
    }

    public void read(int leaf) {
        Leaf theirs = leaf(leaf);
        if (theirs != null && theirs.who >= chapters) {
            chapters = theirs.who + 1;
            changed();
        } else if (leaf > read && leaf <= loose) {
            read = leaf;
            changed();
        }
    }

    private void changed() {
        listeners.forEach(Runnable::run);
    }

    // --- for the save ----------------------------------------------------------------------------

    public Set<String> moments() {
        return Set.copyOf(moments);
    }

    public int loose() {
        return loose;
    }

    public int pagesRead() {
        return read;
    }

    public int chaptersRead() {
        return chapters;
    }

    /** Puts it back as it was, without a word. Pages may have been added or taken out since, so the counts are only a guide. */
    public void restore(boolean noticed, int loose, int read, List<String> moments, int chapters) {
        this.chapters = chapters;
        this.noticed = noticed;
        this.loose = Math.clamp(loose, 0, PAGES.size());
        this.read = Math.clamp(read, 0, this.loose);
        this.moments.addAll(moments);
    }
}
