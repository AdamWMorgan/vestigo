package game.mystery;

import java.util.List;

/**
 * One thing that may have happened at a place. Nothing in the game ever says whether it did.
 *
 * @param id     never changes, since the save and the land go by it
 * @param belief what somebody thinks, in their own words, and never as a fact
 * @param onMap  a few words of it for the estate map
 * @param pieces models of the past that stand there afterwards, by mesh key
 */
public record Answer(String id, String belief, String onMap, List<String> pieces) {
}
