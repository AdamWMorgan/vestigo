package game.ui;

import game.mystery.Answer;
import game.mystery.Casebook;
import game.mystery.Tales;
import game.people.Person;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * What somebody wonders about one place: a drawing, the clues in the order they came, and what they think happened if they
 * have made up their mind. As many sheets as it takes. Everyone writes in their own hand, and nobody is told if they are right.
 */
final class MysteryPage {
    private static final float TOP = 104;
    private static final float BOTTOM = 698;
    /** Where the notes begin on the first sheet, below the drawing. */
    private static final float BELOW_SKETCH = 496;
    private static final float GAP = 16;
    private static final float SIZE = 21;
    private static final float LEADING = 27;
    private static final Color RULE = Style.alpha(Style.BRASS, 0.65f);

    private record Line(String text, float x, float y, Font font, Color colour) {
    }

    /** One of the answers, to be clicked on. */
    private record Choice(Answer answer, Rectangle at) {
    }

    private static final class Sheet {
        final List<Line> lines = new ArrayList<>();
        final List<Float> rules = new ArrayList<>();
        final List<Choice> choices = new ArrayList<>();
        Rectangle again;
    }

    /** A few lines that belong together, set from nought and moved down the page as one. */
    private final class Block {
        final List<Line> lines = new ArrayList<>();
        float height;
        float margin;

        /** Keeps clear of the right-hand edge as well. */
        Block within(float by) {
            margin = by;
            return this;
        }

        Block say(String text, float indent, float leading, Font font, Color colour) {
            for (String line : Style.wrap(ruler, text, font, width - indent - margin)) {
                height += leading;
                lines.add(new Line(line, x + indent, height, font, colour));
            }
            return this;
        }

        Block gap(float by) {
            height += by;
            return this;
        }
    }

    private final Casebook.Case page;
    private final float x;
    private final float width;
    private final Graphics2D ruler;
    private final List<Sheet> sheets = new ArrayList<>();
    /** The sheet each note is on. */
    private final List<Integer> where = new ArrayList<>();
    private int believed;
    private float y = BELOW_SKETCH;

    /**
     * @param everyone  who has had the detector, the player last
     * @param wondering whether to lay the answers out to choose from, though somebody has already chosen
     */
    MysteryPage(Casebook.Case page, List<Person> everyone, boolean wondering, float x, float width) {
        this.page = page;
        this.x = x;
        this.width = width;
        ruler = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
        ruler.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        ruler.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        sheets.add(new Sheet());
        write(everyone, wondering);
        ruler.dispose();
    }

    private void write(List<Person> everyone, boolean wondering) {
        List<Casebook.Note> notes = page.notes();
        int now = everyone.size() - 1;
        int sat = 0;
        int jarred = 0;
        for (int i = 0; i < notes.size(); i++) {
            if (page.answer() != null && page.after() == i) {
                believe(everyone);
            }
            Casebook.Note note = notes.get(i);
            Person writer = everyone.get(note.by());
            Hand hand = Hand.of(everyone, note.by());
            Block block = new Block().say(note.clue().note(writer.voice()), 0, LEADING, hand.font(SIZE), hand.ink());
            Tales.Manner manner = Tales.manner(writer.voice());
            boolean own = note.by() == page.by();
            Casebook.Bearing bearing = page.bearing(i);
            if (bearing == Casebook.Bearing.SITS && sat < manner.sits().size()) { // said once or twice, and then taken as read
                block.say(own ? manner.sits().get(sat) : manner.theirsSits(), 22, LEADING, hand.font(SIZE), hand.ink());
                sat += own ? 1 : manner.sits().size();
            } else if (bearing == Casebook.Bearing.JARS) {
                block.say(own || jarred > 0 ? manner.jars().get(own ? jarred % manner.jars().size() : 1) : manner.theirsJars(), 22, LEADING, hand.font(SIZE), hand.ink());
                jarred++;
            }
            set(block);
            where.add(sheets.size() - 1);
            boolean lastWord = i == notes.size() - 1 || notes.get(i + 1).by() != note.by();
            if (lastWord && note.by() < now && (page.answer() == null || page.by() > note.by())) {
                set(new Block().gap(4).say(manner.passing(), 0, LEADING, hand.font(SIZE), hand.ink()));
                sheet().rules.add(y + 4);
                y += 20;
            }
        }
        if (page.answer() != null && page.after() == notes.size()) {
            believe(everyone);
        }
        if (page.answer() != null && !wondering) {
            sheets.get(believed).again = new Rectangle(Math.round(x + width) - 222, 712, 160, 44); // at the foot, beside the arrows
        } else if (page.isRipe() || page.answer() != null) {
            choose();
        } else {
            set(new Block().say("Too soon to say what happened here.", 0, 24, Style.font(Font.ITALIC, 18), Style.FADED));
        }
    }

    /** What somebody thinks, in their own hand. */
    private void believe(List<Person> everyone) {
        Hand hand = Hand.of(everyone, page.by());
        Tales.Manner manner = Tales.manner(everyone.get(page.by()).voice());
        y += 4;
        set(new Block().say(page.again() ? manner.again() : manner.opening(), 0, LEADING, hand.font(SIZE), hand.ink()).gap(2)
                .say(page.answer().belief(), 22, LEADING, hand.font(SIZE), hand.ink()).gap(6));
        believed = sheets.size() - 1;
    }

    private void choose() {
        Font font = Style.font(Font.PLAIN, 20);
        List<Block> all = page.riddle().answers().stream().map(a -> new Block().within(18).gap(8).say(a.belief(), 40, 26, font, Style.INK).gap(14)).toList();
        Block heading = new Block().say("What do you think happened?", 0, 30, Style.font(Font.BOLD, 23), Style.INK).gap(10);
        float tall = heading.height + 12 * all.size();
        for (Block b : all) {
            tall += b.height;
        }
        if (y + tall > BOTTOM) {
            turn();
        }
        set(heading);
        for (int i = 0; i < all.size(); i++) {
            sheet().choices.add(new Choice(page.riddle().answers().get(i),
                    new Rectangle(Math.round(x), Math.round(y), Math.round(width), Math.round(all.get(i).height))));
            set(all.get(i));
            y -= GAP - 12;
        }
    }

    private Sheet sheet() {
        return sheets.get(sheets.size() - 1);
    }

    private void turn() {
        sheets.add(new Sheet());
        y = TOP;
    }

    private void set(Block block) {
        if (y + block.height > BOTTOM) {
            turn();
        }
        for (Line l : block.lines) {
            sheet().lines.add(new Line(l.text, l.x, y + l.y, l.font, l.colour));
        }
        y += block.height + GAP;
    }

    int last() {
        return sheets.size() - 1;
    }

    /** Which sheet a note is on. */
    int sheetOf(int note) {
        return where.get(note);
    }

    int sheetOfAnswer() {
        return believed;
    }

    /** The answer written here, or null. */
    Answer choiceAt(int sheet, float px, float py) {
        return sheets.get(sheet).choices.stream().filter(c -> c.at.contains(px, py)).map(Choice::answer).findFirst().orElse(null);
    }

    boolean isAgainAt(int sheet, float px, float py) {
        return sheets.get(sheet).again != null && sheets.get(sheet).again.contains(px, py);
    }

    /** @param sketch draws the place, centred on x and y in the room it is given */
    void paint(Graphics2D g, int number, Consumer<Graphics2D> sketch) {
        Sheet sheet = sheets.get(number);
        if (number == 0) {
            float cx = x + width / 2;
            Style.centred(g, page.riddle().title(), cx, 84, Style.font(Font.BOLD, 30), Style.INK);
            float at = 116;
            Font asked = Style.font(Font.ITALIC, 21);
            float room = Math.max(Style.width(g, page.riddle().question(), asked) / 2 + 45, width - 190); // two even lines rather than one word over
            for (String line : Style.wrap(g, page.riddle().question(), asked, Math.min(room, width - 20))) {
                Style.centred(g, line, cx, at, asked, Style.INK);
                at += 27;
            }
            Style.rule(g, x + 90, x + width - 90, at - 10);
            sketch.accept(g);
        } else {
            Style.text(g, page.riddle().title(), x, 66, Style.font(Font.ITALIC, 20), Style.FADED);
            Style.rule(g, x, x + width, 80);
        }
        for (float rule : sheet.rules) {
            g.setColor(RULE);
            g.draw(new Line2D.Float(x + 120, rule - 6, x + width - 120, rule - 6));
        }
        for (Choice c : sheet.choices) {
            Style.button(g, c.at.x, c.at.y, c.at.width, c.at.height, "", false, false);
            g.setColor(Style.FADED);
            g.draw(new Ellipse2D.Float(c.at.x + 15, c.at.y + c.at.height / 2f - 6, 12, 12));
        }
        for (Line l : sheet.lines) {
            Style.text(g, l.text, l.x, l.y, l.font, l.colour);
        }
        if (sheet.again != null) {
            Style.button(g, sheet.again.x, sheet.again.y, sheet.again.width, sheet.again.height, "Think again", false, false);
        }
    }
}
