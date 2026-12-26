package game.ui;

import game.GameSession;
import game.artefact.ArtefactDefinition;
import game.artefact.FindLog;
import game.people.Sign;
import game.trench.Trenches;
import game.world.Anomaly;
import game.world.SurveyZones;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Looking back on one season: what came up, what it told us and the best of it. Read afresh from the
 * journal each time, so whatever is cleaned later still finds its way in. It never counts anything.
 *
 * @param best the find to show beside it, or null if there were none
 */
record SeasonPage(long season, FindLog.Entry best, String cameUp, String told) {
    private static final int NAMED = 4;

    static SeasonPage of(GameSession session, SurveyZones zones, long season) {
        List<FindLog.Entry> all = session.finds().entries();
        List<FindLog.Entry> mine = all.stream().filter(e -> e.season() == season).toList();
        Comparator<FindLog.Entry> finest = Comparator.comparing(FindLog.Entry::isCleaned)
                .thenComparing(e -> e.definition().rarity()).thenComparing(e -> e.specimen().value());
        List<FindLog.Entry> ranked = mine.stream().sorted(finest.reversed()).toList();
        if (session.people().showing(Sign.NOTES, season) > 0) {
            return new SeasonPage(season, ranked.isEmpty() ? null : ranked.get(0), briefly(ranked), brieflyTold(session, zones, season, all));
        }
        return new SeasonPage(season, ranked.isEmpty() ? null : ranked.get(0), cameUp(ranked), told(session, zones, season, all, mine));
    }

    /** What there is to say about it when there is less to say about most things. */
    private static String briefly(List<FindLog.Entry> ranked) {
        return ranked.isEmpty() ? "Nothing. Fine weather for it." : !ranked.get(0).isCleaned() ? "Still in their mud. No hurry."
                : PlainWords.sentence(PlainWords.find(ranked.get(0).definition())) + ". That'll do.";
    }

    private static String brieflyTold(GameSession session, SurveyZones zones, long season, List<FindLog.Entry> all) {
        List<FindLog.Entry> before = all.stream().filter(e -> e.season() < season).toList();
        List<FindLog.Entry> since = all.stream().filter(e -> e.season() <= season).toList();
        for (Anomaly place : zones.all()) {
            if (EstateMap.certainty(place, before) < 1 && EstateMap.certainty(place, since) >= 1) {
                return "So that was " + PlainWords.place(place) + ".";
            }
        }
        for (FindLog.Discovery d : session.finds().discoveries()) {
            if (d.season() == season) {
                return PlainWords.sentence(d.feature().phrase) + ". Still there.";
            }
        }
        return session.trenches().pots().stream().anyMatch(p -> season(p) == season) ? "The pieces fitted." : "Good light this year.";
    }

    private static String cameUp(List<FindLog.Entry> ranked) {
        if (ranked.isEmpty()) {
            return "Nothing this time. The field kept its thoughts to itself.";
        }
        List<String> names = ranked.stream().filter(FindLog.Entry::isCleaned).map(e -> name(e.definition())).distinct().toList();
        if (names.isEmpty()) {
            return "Muddy shapes, every one of them still waiting for the bench.";
        }
        return (names.size() > NAMED ? String.join(", ", names.subList(0, NAMED)) + " and humbler things" : list(names)) + "."
                + (ranked.stream().allMatch(FindLog.Entry::isCleaned) ? "" : " Some still wait for the bench.");
    }

    private static String told(GameSession session, SurveyZones zones, long season, List<FindLog.Entry> all, List<FindLog.Entry> mine) {
        List<String> lines = new ArrayList<>();
        List<String> uncovered = session.finds().discoveries().stream().filter(d -> d.season() == season).map(d -> d.feature().phrase)
                .distinct().toList();
        if (!uncovered.isEmpty()) {
            lines.add("You uncovered " + list(uncovered) + ".");
        }
        List<FindLog.Entry> before = all.stream().filter(e -> e.season() < season).toList();
        List<FindLog.Entry> since = all.stream().filter(e -> e.season() <= season).toList();
        List<String> known = new ArrayList<>();
        boolean stirring = false;
        for (Anomaly place : zones.all()) {
            float was = EstateMap.certainty(place, before);
            float is = EstateMap.certainty(place, since);
            if (is >= 1 && was < 1) {
                known.add("the " + place.name().toLowerCase());
            }
            stirring |= is > was && is < 1;
        }
        if (!known.isEmpty()) {
            lines.add("You could put a name to " + list(known.stream().distinct().toList()) + ".");
        }
        List<String> pots = session.trenches().pots().stream().filter(p -> season(p) == season).map(p -> p.vessel().name()).distinct().toList();
        if (!pots.isEmpty()) {
            lines.add("Broken edges fitted: " + list(pots) + ".");
        }
        if (lines.size() < 2 && stirring) {
            lines.add("Something is taking shape on the estate map.");
        }
        if (lines.isEmpty()) {
            Set<String> old = before.stream().filter(FindLog.Entry::isCleaned).map(e -> name(e.definition())).collect(Collectors.toSet());
            List<String> met = mine.stream().filter(FindLog.Entry::isCleaned).map(e -> name(e.definition())).distinct()
                    .filter(n -> !old.contains(n)).limit(2).toList();
            lines.add(!met.isEmpty() ? "New to you: " + list(met) + "."
                    : mine.stream().anyMatch(e -> !e.isCleaned()) ? "Nobody can say yet. The mud is still on."
                    : "Nothing new, and no harm done. The birds were good company.");
        }
        return String.join(" ", lines);
    }

    /** A mended pot belongs to the season its last piece came up. */
    static long season(Trenches.Pot pot) {
        return pot.sherds().get(pot.sherds().size() - 1).season();
    }

    private static String name(ArtefactDefinition d) {
        return d.vessel().isEmpty() ? d.name() : d.name() + "s"; // sherds come in handfuls
    }

    private static String list(List<String> names) {
        return names.size() == 1 ? names.get(0) : names.size() > NAMED ? String.join(", ", names.subList(0, NAMED - 1)) + " and more besides"
                : String.join(", ", names.subList(0, names.size() - 1)) + " and " + names.get(names.size() - 1);
    }

    /** Laid out like the other pages of the journal, with room at the top for a portrait of the best find. */
    void paint(Graphics2D g, float x, float w) {
        float cx = x + w / 2;
        Style.text(g, "Looking back", x, 66, Style.font(Font.ITALIC, 20), Style.FADED);
        g.setColor(new Color(110, 78, 40, 30));
        g.fill(new Ellipse2D.Float(cx - 142, 98, 284, 284));
        if (best == null) {
            Style.centred(g, "A quiet one", cx, 246, Style.font(Font.ITALIC, 24), Style.FADED);
        }
        Style.centred(g, "Season " + season, cx, 436, Style.font(Font.BOLD, 30), Style.INK);
        String finest = best == null ? "The gate shut on an empty satchel" : "Best of the season: " + best.title();
        Font small = Style.snug(g, finest, Style.font(Font.ITALIC, 20), w);
        Style.centred(g, Style.fit(g, finest, small, w), cx, 466, small, Style.FADED);
        Style.rule(g, x + 90, x + w - 90, 484);
        Font label = Style.font(Font.ITALIC, 18);
        boolean full = cameUp.length() + told.length() > 270; // a busy year in a smaller hand
        Font body = Style.font(Font.PLAIN, full ? 17 : 20);
        float leading = full ? 21 : 26;
        Style.text(g, "What came up", x + 4, 514, label, Style.RUST);
        float y = Style.paragraph(g, cameUp, x + 4, 541, w - 8, leading, body, Style.INK);
        Style.text(g, "What it told us", x + 4, y + 10, label, Style.RUST);
        Style.paragraph(g, told, x + 4, y + 37, w - 8, leading, body, Style.INK);
    }
}
