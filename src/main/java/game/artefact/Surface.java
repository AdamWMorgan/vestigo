package game.artefact;

import com.jme3.math.ColorRGBA;
import game.world.Tint;

/** What the eye sees once a find is clean: its base finish, and how time shows on it. */
public enum Surface {
    //         base                      dulls to  growth: fresh, old   hold  odds: pristine, worn, corroded, encrusted
    IRON(      0x5A3A28, 0.55f, 0.72f,   0x9A6A50, 0xA5532A, 0x452014,  1.05f, 6, 26, 44, 24),
    LEAD(      0x77787C, 0.60f, 0.62f,   0xB9B8AF, 0xCFCBBB, 0x98978E,  0.70f, 16, 48, 26, 10),
    BRONZE(    0x9C7436, 0.85f, 0.42f,   0xA88457, 0x86A184, 0x49634C,  1.00f, 16, 40, 29, 15),
    SILVER(    0xD5D6D2, 1.00f, 0.30f,   0x9A95A0, 0x39343C, 0x6C6875,  0.62f, 30, 45, 20, 5),
    GOLD(      0xFFB743, 1.00f, 0.24f,   0xE6D3A6, 0x8A5A32, 0x6B4426,  0.18f, 70, 30, 0, 0), // gold does not corrode
    ALUMINIUM( 0xC2C6C8, 1.00f, 0.34f,   0xBDBDB8, 0xDEDCD3, 0xA3A39E,  0.45f, 30, 50, 20, 0),
    CERAMIC(   0xA8452B, 0.00f, 0.30f,   0xD6B19E, 0xC58A66, 0xD4C0A2,  0.62f, 16, 48, 26, 10),
    BLACKWARE( 0x6E6760, 0.00f, 0.50f,   0xCFC6B8, 0x9C9284, 0x7A7268,  0.55f, 16, 48, 26, 10),
    /** Coloured by the model itself, under a lead glaze. */
    GLAZE(     0xFFFFFF, 0.00f, 0.26f,   0xDDD2BE, 0xC8B696, 0xA8987C,  0.55f, 16, 48, 26, 10),
    /** Fills the gaps in a mended pot, and is meant to be seen. */
    PLASTER(   0xD9CFBC, 0.00f, 0.92f,   0xFFFFFF, 0xFFFFFF, 0xFFFFFF,  0.00f, 1, 0, 0, 0),
    /** Floors, walls and hearths, coloured by the model itself. */
    MASONRY(   0xFFFFFF, 0.00f, 0.86f,   0xFFFFFF, 0xFFFFFF, 0xFFFFFF,  0.00f, 1, 0, 0, 0),
    /** Gemstones, and the dark insides of things: nothing grows here. */
    INERT(     0xFFFFFF, 0.00f, 0.50f,   0xFFFFFF, 0xFFFFFF, 0xFFFFFF,  0.00f, 1, 0, 0, 0);

    final ColorRGBA base;
    final float metallic;
    final float roughness;
    /** Multiplies the base colour as the shine goes. */
    final ColorRGBA dulled;
    /** Verdigris, rust, tarnish, lime or bare clay, in two shades. */
    final ColorRGBA growth;
    final ColorRGBA oldGrowth;
    /** How readily corrosion takes hold. */
    final float hold;
    /** Relative chance of each {@link ConditionGrade}, in order. */
    final int[] odds;

    Surface(int base, float metallic, float roughness, int dulled, int growth, int oldGrowth, float hold, int... odds) {
        this.base = Tint.linear(base);
        this.metallic = metallic;
        this.roughness = roughness;
        this.dulled = Tint.linear(dulled);
        this.growth = Tint.linear(growth);
        this.oldGrowth = Tint.linear(oldGrowth);
        this.hold = hold;
        this.odds = odds;
    }
}
