package game.past;

import game.artefact.Era;
import game.artefact.Feature;
import game.audio.Echo;
import game.past.Raising.Lay;
import game.world.Air;
import game.world.Tint;

import java.util.List;
import java.util.Set;

/** The valley under Rome: limewash and red tile inside the fort, thatch and hurdles outside it. */
public final class RomanAge {
    private static final int LIMEWASH = 0xE6DAC0;
    private static final int OXBLOOD = 0x9A4A36;
    private static final int DAUB = 0xC7AE86;
    private static final int OAK = 0x7A5F42;
    private static final int STONE = 0xA9A08C;
    private static final int TILE = 0xB4623F;
    private static final int STRAW = 0xB79C5E;

    private static final Piece WALL = Piece.part("roman_wall", Form.WALL, 1.25f, 2.5f, 0.56f, LIMEWASH, OXBLOOD);
    private static final Piece WINDOW = Piece.part("roman_window", Form.WINDOW, 1.25f, 2.5f, 0.56f, LIMEWASH, OXBLOOD);
    private static final Piece DOORWAY = Piece.part("roman_doorway", Form.DOORWAY, 1.25f, 2.5f, 0.56f, LIMEWASH, OXBLOOD);
    private static final Piece GABLE = Piece.part("roman_gable", Form.GABLE, 0.34f, 2.4f, 9, LIMEWASH, OXBLOOD);
    private static final Piece TILES = Piece.part("roman_tile_roof", Form.TILES, 1.25f, 2.5f, 9.4f, TILE, 0x8E4A30);
    private static final Piece WATTLE = Piece.part("roman_wattle_wall", Form.WATTLE, 1.1f, 1.8f, 0.30f, DAUB, OAK);
    private static final Piece THATCH = Piece.part("roman_thatch_roof", Form.THATCH, 1.1f, 2.4f, 4.2f, STRAW, 0x8C7443);
    private static final Piece WATTLE_GABLE = Piece.part("roman_wattle_gable", Form.GABLE, 0.2f, 2.2f, 3.6f, DAUB, OAK);
    private static final Piece CONE = Piece.part("roman_thatch_cone", Form.CONE, 7.6f, 3.9f, 7.6f, STRAW, 0x8C7443);
    private static final Piece TOWER = Piece.part("roman_tower_wall", Form.MASONRY, 1.2f, 4.6f, 0.72f, STONE, 0x8B8474);
    private static final Piece PARAPET = Piece.part("roman_rampart_face", Form.MASONRY, 1.9f, 3.1f, 0.72f, STONE, 0x8B8474);
    private static final Piece RAMPART = Piece.part("roman_rampart", Form.RAMPART, 1.9f, 1.75f, 3.3f, 0x6F6E3E, 0x8A7348);
    private static final Piece DRYSTONE = Piece.part("roman_field_wall", Form.DRYSTONE, 1.3f, 1.05f, 0.58f, STONE, 0x7F796B);
    private static final Piece HURDLE = Piece.part("roman_hurdle", Form.HURDLE, 1.4f, 1.05f, 0.12f, 0x8A7250, OAK);
    private static final Piece HEARTH = Piece.thing("roman_hearth", Form.HEARTH, 1.4f, 0.95f, 1.2f, TILE, 0x3A332E).burning(0, 0.16f, 0);
    private static final Piece KILN = Piece.thing("roman_kiln", Form.KILN, 2.1f, 1.1f, 1.3f, 0xB07A50, 0x4A2A1C).burning(0.92f, 0.08f, 0);

    /** A row of rooms: doors to the south, small windows to the north. */
    private static final String FRONT = "wall\\.(south|corridor)";
    private static final String BACK = "wall\\.north";
    private static final String ENDS = "wall\\.(west|east)";

    public static final Age AGE = new Age(Era.ROMAN,
            new Air(Tint.linear(0xFFE9CC).mult(1.30f), Tint.linear(0xD9DEE2).mult(0.78f), Tint.linear(0xA89B84).mult(0.62f),
                    Tint.linear(0xD3D3CC), Tint.linear(0xF0DDBE), 0.0145f, 0.50f, 0.72f),
            List.of(
                    Raising.of(Feature.WALL, "tower\\..*", Lay.ALONG, TOWER).levelled().heard(Echo.HORN),
                    Raising.of(Feature.WALL, "(wall|older)\\.\\d+", Lay.ALONG, DRYSTONE),
                    Raising.of(Feature.WALL, "blocking", Lay.ALONG, DRYSTONE), // thrown up in a hurry, and never as high as the gate
                    Raising.of(Feature.WALL, "barn\\.(north|south)", Lay.ALONG, WATTLE).roofed(THATCH).heard(Echo.HAMMER),
                    Raising.of(Feature.WALL, "barn\\..*", Lay.ALONG, WATTLE).ending(WATTLE_GABLE),
                    Raising.of(Feature.WALL, FRONT, Lay.ALONG, WALL, DOORWAY, WALL, WINDOW, WALL).roofed(TILES).heard(Echo.HAMMER),
                    Raising.of(Feature.WALL, BACK, Lay.ALONG, WALL, WALL, WINDOW, WALL).roofed(TILES).heard(Echo.HAMMER),
                    Raising.of(Feature.WALL, ENDS, Lay.ALONG, WALL).ending(GABLE),
                    Raising.of(Feature.WALL, ".*", Lay.ALONG, WALL, WALL, DOORWAY, WALL).levelled(),
                    Raising.of(Feature.DITCH, "roundhouse", Lay.ALONG, WATTLE).crowned(CONE),
                    Raising.of(Feature.DITCH, ".*", Lay.ALONG, HURDLE),
                    Raising.of(Feature.FACING, ".*", Lay.ALONG, PARAPET),
                    Raising.of(Feature.RAMPART, ".*", Lay.ALONG, RAMPART),
                    Raising.of(Feature.FLOOR, ".*", Lay.SPREAD, Piece.asFound(Feature.FLOOR)),
                    Raising.of(Feature.ROAD, ".*", Lay.SPREAD, Piece.asFound(Feature.ROAD)),
                    Raising.of(Feature.MOSAIC, ".*", Lay.WHOLE, Piece.asFound(Feature.MOSAIC)),
                    Raising.of(Feature.HEARTH, ".*", Lay.WHOLE, HEARTH).heard(Echo.FIRE),
                    Raising.of(Feature.KILN, ".*", Lay.WHOLE, KILN).heard(Echo.FIRE)),
            List.of(
                    new Touch(Set.of("hobnail"), Piece.asFound(Feature.ROAD), 3, false),
                    new Touch(Set.of("trumpet_brooch"), Piece.thing("roman_cloak", Form.CLOAK_PEG, 0.75f, 1.75f, 0.5f, 0x8C3B2E, OAK), 1, false),
                    new Touch(Set.of("claudian_as", "sestertius", "radiate", "follis", "denarius", "aureus"),
                            Piece.thing("roman_table", Form.TABLE, 1.3f, 0.86f, 0.7f, 0x9A7B55, 0xC9A24A), 1, false),
                    new Touch(Set.of("samian_bowl", "cooking_jar", "samian_rivet", "cochlear"),
                            Piece.thing("roman_bowl", Form.BOWL, 0.46f, 0.30f, 0.46f, 0xA8442C, STONE), 1, true),
                    new Touch(Set.of("ring_key", "bronze_ring", "intaglio_ring"),
                            Piece.thing("roman_chest", Form.CHEST, 0.85f, 0.55f, 0.5f, 0x86643F, 0xB08A48), 1, false),
                    new Touch(Set.of("armour_hinge", "spearhead", "eagle_mount"),
                            Piece.thing("roman_spears", Form.SPEARS, 1.1f, 2.1f, 0.7f, OXBLOOD, 0xB9BBB8), 1, false),
                    new Touch(Set.of("roman_nail"), Piece.thing("roman_timber", Form.TIMBER, 1.9f, 0.5f, 0.8f, 0xA58A60, OAK), 1, false)),
            Piece.thing("roman_figure", Form.FIGURE, 0.62f, 1.70f, 0.48f, 0x6E6456, 0x8A7D6A));

    private RomanAge() {
    }
}
