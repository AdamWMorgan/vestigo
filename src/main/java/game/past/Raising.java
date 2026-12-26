package game.past;

import game.artefact.Feature;
import game.audio.Echo;

import java.util.List;
import java.util.regex.Pattern;

/**
 * How one kind of thing in the ground stood in its own day. The first raising that matches a part is the one used.
 *
 * @param name  what the last bit of the part's id must look like, see {@link game.land.Part#id}
 * @param run   models laid along it in turn, or the one that stands for it
 * @param level its top is level however the ground rolls, as a building's is
 * @param roof  spans the space to the wall facing it, once both have mostly been seen, or null
 * @param gable closes the end of such a roof where this wall stands, or null
 * @param crown roofs the whole of something round, or null
 * @param echo  what may be heard from it once it stands firm, or null
 */
public record Raising(Feature feature, Pattern name, Lay lay, List<Piece> run, boolean level, Piece roof, Piece gable, Piece crown, Echo echo) {
    public enum Lay {
        /** End to end along its line. */
        ALONG,
        /** In squares, side by side. */
        SPREAD,
        /** One thing in one place. */
        WHOLE
    }

    static Raising of(Feature feature, String name, Lay lay, Piece... run) {
        return new Raising(feature, Pattern.compile(name), lay, List.of(run), false, null, null, null, null);
    }

    Raising roofed(Piece roof) {
        return new Raising(feature, name, lay, run, true, roof, gable, crown, echo);
    }

    Raising ending(Piece gable) {
        return new Raising(feature, name, lay, run, true, roof, gable, crown, echo);
    }

    Raising crowned(Piece crown) {
        return new Raising(feature, name, lay, run, true, roof, gable, crown, echo);
    }

    Raising levelled() {
        return new Raising(feature, name, lay, run, true, roof, gable, crown, echo);
    }

    Raising heard(Echo echo) {
        return new Raising(feature, name, lay, run, level, roof, gable, crown, echo);
    }
}
