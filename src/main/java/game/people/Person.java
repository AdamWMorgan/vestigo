package game.people;

import java.util.List;

/**
 * Somebody who has had the detector.
 *
 * @param came    their first season
 * @param seasons how many they get. Never told, and never hinted at with a number
 * @param lines   what they wrote about themselves in the notebook, or empty while they are still here
 * @param last    the last thing they wrote, which may be nothing
 */
public record Person(Voice voice, long came, int seasons, List<String> lines, String last) {
    public Person {
        lines = List.copyOf(lines);
    }

    public long lastSeason() {
        return came + seasons - 1;
    }
}
