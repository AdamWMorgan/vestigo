package game.land;

import game.artefact.Specimen;
import game.trench.Layer;

/**
 * Something small that slipped into the ground and has lain at one spot ever since.
 *
 * @param id    never changes for one seed, e.g. {@code Gate road/ROMAN/31.24}
 * @param group shared by all the pieces of one broken pot, and empty for anything else
 */
public record Deposit(String id, String group, Specimen specimen, Layer layer, float x, float z, int depthCm) {
}
