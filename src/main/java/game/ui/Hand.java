package game.ui;

import game.people.Person;

import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Somebody's handwriting, and what they write with. */
record Hand(String family, Color ink) {
    private static final Set<String> INSTALLED = new HashSet<>(Arrays.asList(
            GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
    /** Whoever had the notebook first, in biro. */
    static final Hand FIRST = new Hand(pick("Segoe Print", "Ink Free", "Bradley Hand ITC", "Bradley Hand", "Noteworthy", "Chalkboard",
            "Comic Neue", "Purisa"), new Color(0x2B3550));
    /** Two or three words on a scrap of paper are all there is of this one. */
    static final Hand M = new Hand(pick("Gabriola", "Lucida Handwriting", "Snell Roundhand", "Apple Chancery", "URW Chancery L"), new Color(0x4A3A2C));

    /** The same sort of person can come twice, but never with the same pen. */
    static Hand of(List<Person> all, int who) {
        Person person = all.get(who);
        int again = (int) all.subList(0, who).stream().filter(p -> p.voice() == person.voice()).count();
        return switch (person.voice()) {
            case FINDER -> new Hand(pick("Bradley Hand ITC", "Bradley Hand", "Ink Free", "Noteworthy"), new Color(0x3A2A1E));
            case FAMILY -> new Hand(again % 2 == 0 ? pick("Ink Free", "Noteworthy", "Segoe Print") : pick("Lucida Handwriting", "Segoe Print", "Ink Free"),
                    ink(again, 0x24468A, 0x1E5A52, 0x503A7A));
            case CHILD -> new Hand(again % 2 == 0 ? pick("Kristen ITC", "Comic Sans MS", "Chalkboard") : pick("Comic Sans MS", "Kristen ITC", "Chalkboard"),
                    ink(again, 0x55534F, 0x7A3E86, 0x2F6B3A));
            case STRANGER -> new Hand(again % 2 == 0 ? pick("Segoe Script", "Lucida Handwriting", "Snell Roundhand") : pick("Bradley Hand ITC", "Segoe Script"),
                    ink(again, 0x1C1C20, 0x6A2A22, 0x27405C));
        };
    }

    private static Color ink(int again, int... colours) {
        return new Color(colours[again % colours.length]);
    }

    /** The first of these the machine has, or null for the journal's own slanted letters. */
    private static String pick(String... families) {
        return Arrays.stream(families).filter(INSTALLED::contains).findFirst().orElse(null);
    }

    /** The same ink for marks as small as a pin: a dark brown has to be browner, or it would pass for black. */
    Color mark() {
        float[] c = Color.RGBtoHSB(ink.getRed(), ink.getGreen(), ink.getBlue(), null);
        return c[1] < 0.25f ? ink : Color.getHSBColor(c[0], Math.max(c[1], 0.65f), Math.max(c[2], 0.52f));
    }

    Font font(float size) {
        return family == null ? Style.font(Font.ITALIC, size) : new Font(family, Font.PLAIN, 1).deriveFont(size);
    }

    boolean canWrite(char c) {
        return c >= ' ' && c != 127 && font(20).canDisplay(c);
    }
}
