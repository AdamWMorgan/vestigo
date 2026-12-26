package game.mystery;

import game.people.Voice;

import java.util.Map;
import java.util.Set;

/**
 * Something in the ground that makes a detectorist stop and think, and what they write about it.
 *
 * @param id       never changes, since the save goes by it
 * @param signs    what has to turn up before anyone would notice, any one of these
 * @param suits    the answers it sits well with. Empty if it says nothing either way
 * @param troubles the answers it is hard to square with
 * @param seen     what anyone would write down, whoever they are
 * @param thoughts and what each of them makes of it
 */
public record Clue(String id, Sign signs, Set<String> suits, Set<String> troubles, String seen, Map<Voice, String> thoughts) {

    /**
     * @param trace  the name of something a story left behind, or a pattern for the end of a part's id, or nothing
     * @param finds  ids of finds or of pots which will do, wherever in the place they lay
     * @param enough how many it takes: one boot nail is a boot nail
     */
    public record Sign(String trace, String part, Set<String> finds, int enough) {
        static Sign left(String trace, int enough) {
            return new Sign(trace, "", Set.of(), enough);
        }

        static Sign uncovered(String part) {
            return new Sign("", part, Set.of(), 1);
        }

        static Sign any(String... finds) {
            return new Sign("", "", Set.of(finds), 1);
        }
    }

    /** What this person writes about it. */
    public String note(Voice voice) {
        return seen + " " + thoughts.get(voice);
    }
}
