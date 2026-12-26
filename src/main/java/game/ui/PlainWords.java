package game.ui;

import game.artefact.ArtefactDefinition;
import game.world.Anomaly;

import java.util.Map;

/** What people call things when they aren't writing labels for them. */
final class PlainWords {
    private static final Map<String, String> FINDS = Map.ofEntries(
            Map.entry("Hobnail from a Soldier's Boot", "a boot nail"),
            Map.entry("Hand-forged Roman Nail", "a Roman nail"),
            Map.entry("Copper As of Claudius", "a copper coin of Claudius"),
            Map.entry("Sestertius of Hadrian", "a big coin of Hadrian's"),
            Map.entry("Radiate of the Gallic Empire", "a coin from an empire I'd never heard of"),
            Map.entry("Follis of Constantine", "a small coin of Constantine's"),
            Map.entry("Bronze Finger Ring", "a little bronze ring"),
            Map.entry("Trumpet Brooch", "a brooch shaped like a trumpet"),
            Map.entry("Armour Strap Fitting", "a bit of somebody's armour"),
            Map.entry("Mended Samian Sherd", "a mended piece of red bowl"),
            Map.entry("Bronze Ring-key", "a key made to be worn"),
            Map.entry("Roman Spoon", "a Roman spoon"),
            Map.entry("Iron Spearhead", "a spearhead"),
            Map.entry("Denarius of Vespasian", "a silver denarius"),
            Map.entry("Gold Aureus of Vespasian", "a gold coin"),
            Map.entry("Gold Ring with Engraved Gem", "a gold ring with its stone still in"),
            Map.entry("Silver Eagle Mount", "a silver eagle"),
            Map.entry("Long Cross Penny of Henry III", "a silver penny"),
            Map.entry("Medieval Belt Buckle", "a belt buckle"),
            Map.entry("Lead Spindle Whorl", "a lead spindle whorl"),
            Map.entry("Lead Musket Ball", "a musket ball"),
            Map.entry("Crotal Bell", "a crotal bell"),
            Map.entry("Brass Thimble", "a thimble"),
            Map.entry("Worn Horseshoe", "a horseshoe"),
            Map.entry("Fencing Nail", "a fencing nail"),
            Map.entry("Tractor Linchpin", "a pin off a tractor"),
            Map.entry("Ring-pull", "a ring-pull"),
            Map.entry("Victorian Bun Penny", "a Victorian penny"));
    private static final Map<String, String> POTS = Map.of("samian_bowl", "a red bowl", "cooking_jar", "a cooking jar",
            "green_jug", "a green jug", "slipware_dish", "a slipware dish");
    /** For sentences such as "Left four seasons ago". */
    private static final String[] NUMBERS = {"no", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve"};

    private PlainWords() {
    }

    /** e.g. "a boot nail". */
    static String find(ArtefactDefinition d) {
        return !d.vessel().isEmpty() ? "a piece of " + pot(d.vessel()) : FINDS.getOrDefault(d.name(), "a " + d.name().toLowerCase());
    }

    static String pot(String vessel) {
        return POTS.getOrDefault(vessel, "a pot");
    }

    /** e.g. "the gate road", or "a lost farmstead" for somewhere nobody could have known about. */
    static String place(Anomaly place) {
        return (place instanceof Anomaly.Hidden ? "a " : "the ") + place.name().toLowerCase();
    }

    static String number(long n) {
        return n >= 0 && n < NUMBERS.length ? NUMBERS[(int) n] : "many";
    }

    static String sentence(String words) {
        return Character.toUpperCase(words.charAt(0)) + words.substring(1);
    }
}
