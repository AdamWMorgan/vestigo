package game.mystery;

import java.util.List;

/**
 * A question about one kind of place, everything it might be, and what could turn up there.
 *
 * @param title    what its page in the journal is called
 * @param question asked once, at the top of the page
 * @param bother   what nags at somebody when the page first appears
 */
public record Riddle(String id, String title, String question, String bother, List<Answer> answers, List<Clue> clues) {

    /** By id, or null if there is no such answer. */
    public Answer answer(String id) {
        return answers.stream().filter(a -> a.id().equals(id)).findFirst().orElse(null);
    }

    /** By id, or null if there is no such clue. */
    public Clue clue(String id) {
        return clues.stream().filter(c -> c.id().equals(id)).findFirst().orElse(null);
    }
}
