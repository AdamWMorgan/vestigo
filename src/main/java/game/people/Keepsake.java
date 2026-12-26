package game.people;

import game.artefact.FindSpot;
import game.artefact.Specimen;

/**
 * Something laid in the ground on purpose, by somebody who was leaving.
 *
 * @param specimen as it was then. The ground will have had its way with it since
 * @param depth    metres below the turf
 * @param left     the season it was left, 0 for before the first
 * @param by       who left it: a place in {@link People#all}, or {@link #FIRST_WRITER}
 */
public record Keepsake(Specimen specimen, FindSpot spot, float x, float z, float depth, long left, int by) {
    /** Whoever had the notebook before anyone else. */
    public static final int FIRST_WRITER = -1;
}
