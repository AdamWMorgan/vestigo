package game.mystery;

import com.jme3.math.Vector2f;
import game.artefact.FindLog;
import game.land.LandPlan;
import game.people.People;
import game.world.Anomaly;
import game.world.SurveyZones;
import game.world.TrenchSites;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

/**
 * What people have wondered about this land, in the order they wondered it. A clue is anything in the journal that means
 * something where it lay: it stays one whatever becomes of the find. Which story is the true one is never looked up here,
 * so nothing can give it away.
 */
public final class Casebook {
    /** Clues that lean some way, before anyone would care to say what happened. */
    private static final int ENOUGH = 3;

    /** @param by who wrote it, as a place in {@link People#all} */
    public record Note(Clue clue, int by) {
    }

    /** How a clue that came later goes with what somebody had already made up their mind about. */
    public enum Bearing {
        NONE, SITS, JARS
    }

    /** The page for one place. */
    public static final class Case {
        private final String place;
        private final Riddle riddle;
        private final List<Note> notes = new ArrayList<>();
        private Answer answer;
        private int by;
        private int after;
        private boolean again;

        private Case(String place, Riddle riddle) {
            this.place = place;
            this.riddle = riddle;
        }

        /** See {@link TrenchSites#key}. */
        public String place() {
            return place;
        }

        public Riddle riddle() {
            return riddle;
        }

        public List<Note> notes() {
            return Collections.unmodifiableList(notes);
        }

        /** What somebody thinks happened, or null while nobody has made up their mind. */
        public Answer answer() {
            return answer;
        }

        /** Who thinks so, as a place in {@link People#all}. */
        public int by() {
            return by;
        }

        /** How many notes there were by then. */
        public int after() {
            return after;
        }

        /** Whether something else was written there before. */
        public boolean again() {
            return again;
        }

        /** Whether there is anything to go on yet. Nobody is told what it would take. */
        public boolean isRipe() {
            return notes.stream().filter(n -> !n.clue.suits().isEmpty()).count() >= ENOUGH;
        }

        public Bearing bearing(int note) {
            Clue clue = notes.get(note).clue;
            return answer == null || note < after ? Bearing.NONE : clue.suits().contains(answer.id()) ? Bearing.SITS
                    : clue.troubles().contains(answer.id()) ? Bearing.JARS : Bearing.NONE;
        }
    }

    /** Something in the journal that counts, and how far into it. */
    private record Trace(float order, long season, Vector2f at) {
    }

    private final LandPlan plan;
    private final SurveyZones zones;
    private final FindLog finds;
    private final People people;
    private final List<Case> cases = new ArrayList<>();
    private final List<Runnable> changed = new ArrayList<>();
    private final List<Consumer<Case>> written = new ArrayList<>();

    public Casebook(LandPlan plan, SurveyZones zones, FindLog finds, People people) {
        this.plan = plan;
        this.zones = zones;
        this.finds = finds;
        this.people = people;
        finds.onClean(e -> look());
        finds.onDiscovery(this::look);
    }

    /** Every place somebody has begun to wonder about, the first of them first. */
    public List<Case> cases() {
        return Collections.unmodifiableList(cases);
    }

    /** Told whenever somebody changes their mind. Notes are taken along with the find that led to them. */
    public void onChange(Runnable listener) {
        changed.add(listener);
    }

    /** Told of a page with something new on it. */
    public void onWritten(Consumer<Case> listener) {
        written.add(listener);
    }

    /** Writes down whatever the journal has come to mean since the last time. */
    private void look() {
        tell(write(false));
    }

    private void tell(List<Case> news) {
        news.forEach(c -> written.forEach(l -> l.accept(c)));
    }

    /** @param before for what was found in earlier visits: each note goes to whoever had the detector then */
    private List<Case> write(boolean before) {
        List<Case> news = new ArrayList<>();
        plan.stories().forEach((place, story) -> {
            Riddle riddle = Tales.riddle(story.riddle());
            Case known = cases.stream().filter(c -> c.place.equals(place)).findFirst().orElse(null);
            record Fresh(Clue clue, Trace trace) {
            }
            List<Fresh> fresh = new ArrayList<>();
            for (Clue clue : riddle.clues()) {
                if (known == null || known.notes.stream().noneMatch(n -> n.clue == clue)) {
                    List<Trace> traces = traces(place, clue);
                    if (traces.size() >= clue.signs().enough()) {
                        fresh.add(new Fresh(clue, traces.get(clue.signs().enough() - 1)));
                    }
                }
            }
            if (fresh.isEmpty()) {
                return;
            }
            Case page = known;
            if (page == null) {
                page = new Case(place, riddle);
                cases.add(page);
            }
            fresh.sort(Comparator.comparingDouble(f -> f.trace.order));
            for (Fresh f : fresh) {
                page.notes.add(new Note(f.clue, before ? people.during(f.trace.season) : people.all().size() - 1));
            }
            news.add(page);
        });
        return news;
    }

    /** Everything recognised so far that this clue goes by, in the order it was found. */
    private List<Trace> traces(String place, Clue clue) {
        Clue.Sign sign = clue.signs();
        List<Trace> all = new ArrayList<>();
        for (int i = 0; i < finds.entries().size(); i++) {
            FindLog.Entry e = finds.entries().get(i);
            if (e.isCleaned() && !e.isKeepsake() && (sign.trace().isEmpty() ? isAny(e, place, sign) : isLeft(e, place, sign))) {
                all.add(new Trace(i, e.season(), new Vector2f(e.x(), e.z())));
            }
        }
        for (FindLog.Discovery d : finds.discoveries()) {
            if (!sign.part().isEmpty() && d.part().startsWith(place + "/") && d.part().substring(d.part().lastIndexOf('/') + 1).matches(sign.part())) {
                all.add(new Trace(d.after() - 0.5f, d.season(), new Vector2f(d.x(), d.z())));
            }
        }
        all.sort(Comparator.comparingDouble(Trace::order));
        return all;
    }

    private static boolean isLeft(FindLog.Entry e, String place, Clue.Sign sign) {
        String trace = place + LandPlan.STORY + sign.trace();
        return e.source().startsWith(trace + ".") || e.source().startsWith(trace + "#");
    }

    /** Anything of this sort that was lost here in the usual way, whether a trench or the detector found it. */
    private boolean isAny(FindLog.Entry e, String place, Clue.Sign sign) {
        if (!sign.finds().contains(e.definition().id()) || e.source().contains(LandPlan.STORY)) {
            return false;
        }
        Anomaly here = zones.anomalyAt(e.x(), e.z());
        return e.source().startsWith(place + "/") || here != null && TrenchSites.key(zones, here).equals(place);
    }

    /** Where everything lay that this page has a note about. */
    public List<Vector2f> spots(Case page) {
        return page.notes.stream().flatMap(n -> traces(page.place, n.clue).stream()).map(Trace::at).toList();
    }

    /** Where the answer to this page would have happened, as far as anyone can tell: by the first clue that goes with it. */
    public Vector2f scene(Case page) {
        return page.notes.stream().filter(n -> n.clue.suits().contains(page.answer.id())).findFirst().or(() -> page.notes.stream().findFirst())
                .map(n -> traces(page.place, n.clue)).filter(t -> !t.isEmpty()).map(t -> t.get(0).at).orElse(null);
    }

    /** Whoever has the detector makes up their mind, or changes it. */
    public void choose(Case page, Answer answer) {
        if (page.answer == answer && page.by == people.all().size() - 1) {
            return;
        }
        page.again = page.answer != null && page.answer != answer;
        page.answer = answer;
        page.by = people.all().size() - 1;
        page.after = page.notes.size();
        changed.forEach(Runnable::run);
    }

    // --- from one visit to the next ----------------------------------------------------------------------------------

    /** Puts back a page from an earlier visit, unless this land no longer asks that question. @param answer an id, or empty */
    public void restore(String place, String riddle, List<Note> notes, String answer, int by, int after, boolean again) {
        LandPlan.Story story = plan.stories().get(place);
        if (story != null && story.riddle().equals(riddle)) {
            Case page = new Case(place, Tales.riddle(riddle));
            page.notes.addAll(notes);
            page.answer = page.riddle.answer(answer);
            page.by = by;
            page.after = after;
            page.again = again;
            cases.add(page);
        }
    }

    /** Whatever was found before anyone kept these pages counts as well, in the hand of whoever found it. */
    public void catchUp() {
        tell(write(true));
    }
}
