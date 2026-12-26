package game.past;

import java.util.Set;

/**
 * A small thing that a cleaned find brings back near where it lay.
 *
 * @param finds    ids of finds, or of pots for any piece of one
 * @param piece    what stands there
 * @param repeat   how many are laid in a row, for a strip of road
 * @param byHearth moves to the nearest hearth, if one has been uncovered close by
 */
public record Touch(Set<String> finds, Piece piece, int repeat, boolean byHearth) {
}
