package game.artefact;

import java.util.Set;

/**
 * One kind of thing that can come out of the ground.
 *
 * @param id              stable identifier, e.g. for saves
 * @param name            what it proves to be, shown in the journal
 * @param provisionalName first guess while it is still caked in mud
 * @param shape           what the muddy lump feels like in the hand, e.g. "disc"
 * @param grams           true weight
 * @param surface         how it looks once clean, and how it ages
 * @param vdi             target reading on the detector, 0-99
 * @param valuePounds     estimated value in ordinary worn condition; see {@link Specimen#value}
 * @param scrap           modern rubbish, sold by the handful
 * @param note            short historical note
 * @param meshKey         looked up by {@link AssetRegistry}; gameplay never knows what it resolves to
 * @param displaySize     longest side in metres
 * @param spots           where it plausibly turns up; empty for what only a trench can find
 * @param vessel          the {@link Vessel} it is a piece of, or empty
 */
public record ArtefactDefinition(
        String id, String name, String provisionalName, String shape, int grams, Era era, MaterialClass material,
        Surface surface, int vdi, Rarity rarity, int valuePounds, boolean scrap, String note,
        String meshKey, float displaySize, Set<FindSpot> spots, String vessel) {
}
