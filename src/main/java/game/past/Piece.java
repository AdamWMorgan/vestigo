package game.past;

import com.jme3.math.Vector3f;
import game.artefact.Feature;
import game.world.Tint;

/**
 * One model the past is built from. {@link game.artefact.AssetRegistry} looks for {@code meshKey} among the
 * models on disk and otherwise makes a stand-in from the form.
 *
 * @param length  metres along x
 * @param height  metres along y, standing on 0
 * @param depth   metres along z
 * @param fitted  stretched to exactly this size, as the parts of a building must be, rather than kept in proportion
 * @param fire    where a fire burns in it, or null
 */
public record Piece(String meshKey, Form form, float length, float height, float depth, boolean fitted, Vector3f fire, Tint main, Tint trim) {

    /** Part of a building, laid end to end. */
    static Piece part(String meshKey, Form form, float length, float height, float depth, int main, int trim) {
        return new Piece(meshKey, form, length, height, depth, true, null, Tint.hex(main), Tint.hex(trim));
    }

    /** Something that stands by itself. */
    static Piece thing(String meshKey, Form form, float length, float height, float depth, int main, int trim) {
        return new Piece(meshKey, form, length, height, depth, false, null, Tint.hex(main), Tint.hex(trim));
    }

    static Piece asFound(Feature f) {
        return new Piece(f.meshKey, Form.AS_FOUND, 2 * f.halfX, f.rise, 2 * f.halfZ, false, null, Tint.hex(0xFFFFFF), Tint.hex(0xFFFFFF));
    }

    Piece burning(float x, float y, float z) {
        return new Piece(meshKey, form, length, height, depth, fitted, new Vector3f(x, y, z), main, trim);
    }
}
