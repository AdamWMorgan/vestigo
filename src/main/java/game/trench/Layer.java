package game.trench;

import game.artefact.Era;
import game.world.TrenchWorks;

import java.util.Set;

/** What a trowel passes through on the way down, youngest first. Colours are in {@code TrenchWorks}. */
public enum Layer {
    TOPSOIL("Topsoil", "the topsoil", "Dark and crumbly, turned over by every plough", Set.of(Era.MODERN, Era.POST_MEDIEVAL)),
    MEDIEVAL("Medieval layer", "the medieval layer", "Olive-brown, and older than the hedges", Set.of(Era.MEDIEVAL)),
    ROMAN("Roman layer", "the Roman layer", "Red-brown, flecked with charcoal and mortar", Set.of(Era.ROMAN));

    public final String label;
    /** For the middle of a sentence. */
    public final String phrase;
    public final String look;
    public final Set<Era> eras;

    Layer(String label, String phrase, String look, Set<Era> eras) {
        this.label = label;
        this.phrase = phrase;
        this.look = look;
        this.eras = eras;
    }

    /** The one that lies this many centimetres down. */
    public static Layer at(int depthCm) {
        for (Layer layer : values()) {
            if (depthCm < TrenchWorks.bottom(layer.ordinal())) {
                return layer;
            }
        }
        return ROMAN;
    }
}
