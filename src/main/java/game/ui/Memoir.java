package game.ui;

import game.GameSession;
import game.artefact.FindLog;
import game.artefact.Rarity;
import game.people.Person;
import game.people.Voice;
import game.people.Voice.Event;
import game.trench.Trench;
import game.world.Anomaly;
import game.world.SurveyZones;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.stream.LongStream;

/**
 * What somebody writes about their own time with the detector: how it began, and up to three things that really
 * happened. Written once, as they leave, and then it belongs to the notebook.
 */
public final class Memoir {
    /** The page of the old notebook where its first writer lays a ring back. Nobody can mention it before it has come loose. */
    private static final int THE_RING = 8;

    private record Note(Event event, String gap, String with, String where) {
    }

    private final GameSession session;
    private final SurveyZones zones;
    private final Person who;

    private Memoir(GameSession session, SurveyZones zones) {
        this.session = session;
        this.zones = zones;
        this.who = session.people().current();
    }

    /** For whoever has the detector now, in the season they give it up. */
    public static List<String> write(GameSession session, SurveyZones zones) {
        return new Memoir(session, zones).lines();
    }

    private List<String> lines() {
        Random rnd = new Random(session.seed() * 31 + who.came());
        List<Note> others = new ArrayList<>();
        Note best = events(others);
        Collections.shuffle(others, rnd);
        List<Note> told = new ArrayList<>(others.subList(0, Math.min(best == null ? 3 : 2, others.size())));
        if (best != null) {
            told.add(best);
        }
        if (told.isEmpty()) {
            told.add(new Note(Event.NOTHING, "", "", ""));
        }
        told.sort(Comparator.comparing(Note::event));
        // Two people alike enough to share a voice still don't use the same words, for as long as there are others.
        int again = (int) session.people().before().stream().filter(p -> p.voice() == who.voice()).count();
        List<String> lines = new ArrayList<>();
        lines.add(pick(Event.OPENING, again));
        for (Note n : told) {
            String line = pick(n.event, again + (again == 0 ? rnd.nextInt(2) : 0));
            lines.add(n.gap.isEmpty() ? line : start(line.replace("{" + n.gap + "}", n.with).replace("{where}", n.where)));
        }
        lines.addAll(who.voice().words(Event.CLOSING));
        return lines;
    }

    private String pick(Event event, int which) {
        List<String> ways = who.voice().words(event);
        return ways.get(which % ways.size());
    }

    private static String start(String line) {
        return PlainWords.sentence(line);
    }

    private boolean mine(long season) {
        return season >= who.came() && season <= session.season();
    }

    /** @param others everything worth telling apart from the best find, which is returned, or null */
    private Note events(List<Note> others) {
        FindLog finds = session.finds();
        List<FindLog.Entry> mine = finds.entries().stream().filter(e -> mine(e.season()) && !e.isKeepsake()).toList();
        FindLog.Entry best = mine.stream().filter(FindLog.Entry::isCleaned)
                .max(Comparator.<FindLog.Entry, Rarity>comparing(e -> e.definition().rarity()).thenComparing(e -> e.specimen().value())).orElse(null);

        if (LongStream.rangeClosed(who.came(), session.season()).anyMatch(s -> finds.entries().stream().noneMatch(e -> e.season() == s)
                && finds.discoveries().stream().noneMatch(d -> d.season() == s))) {
            others.add(new Note(Event.QUIET, "", "", ""));
        }
        List<FindLog.Entry> before = finds.entries().stream().filter(e -> !mine(e.season())).toList();
        for (Anomaly place : zones.all()) {
            if (EstateMap.certainty(place, before) < 1 && EstateMap.certainty(place, finds.entries()) >= 1) {
                others.add(new Note(Event.NAMED, "place", PlainWords.place(place), ""));
                break;
            }
        }
        finds.discoveries().stream().filter(d -> mine(d.season())).min(Comparator.comparing(FindLog.Discovery::feature))
                .ifPresent(d -> others.add(new Note(Event.UNCOVERED, "thing", d.feature().phrase, "")));
        session.trenches().pots().stream().filter(p -> mine(SeasonPage.season(p))).findFirst()
                .ifPresent(p -> others.add(new Note(Event.MENDED, "pot", PlainWords.pot(p.vessel().id()), "")));
        if (session.trenches().all().stream().anyMatch(this::myEmpty)) {
            others.add(new Note(Event.EMPTY_TRENCH, "", "", ""));
        }
        if (who.voice() != Voice.FINDER || session.notebook().loose() >= THE_RING) {
            mine.stream().filter(e -> e.isReturned() && e != best).findFirst().ifPresent(e -> others.add(about(Event.RETURNED, e)));
        }
        mine.stream().filter(e -> e.isSold() && e != best && e.definition().rarity().compareTo(Rarity.RARE) >= 0).findFirst()
                .ifPresent(e -> others.add(about(Event.SOLD, e)));
        return best == null ? null : about(Event.BEST, best);
    }

    private static Note about(Event event, FindLog.Entry e) {
        return new Note(event, "find", PlainWords.find(e.definition()), e.spot().label);
    }

    private boolean myEmpty(Trench trench) {
        return (!trench.isBackfilled() || mine(trench.filled())) && isEmpty(session, trench);
    }

    /** Dug to the bottom, and nothing to show for it. */
    static boolean isEmpty(GameSession session, Trench trench) {
        return trench.isFinished()
                && session.finds().entries().stream().noneMatch(e -> !e.layer().isEmpty() && trench.site().distance(e.x(), e.z()) <= 0.5f)
                && session.finds().discoveries().stream().noneMatch(d -> d.trenches().contains(trench.site().name()));
    }
}
