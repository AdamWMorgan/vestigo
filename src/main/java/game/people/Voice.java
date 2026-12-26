package game.people;

import java.util.List;

/** Who somebody was before they came through the gate, and so how they write. The words are listed in docs/the-voice.md. */
public enum Voice {
    FINDER("the one who found the notebook",
            line(Event.OPENING, "Found this in the bag with the machine. There were pages left, so."),
            line(Event.BEST, "Best of it was {find}, {where}. I looked at it for longer than I needed to."),
            line(Event.BEST, "If anyone asks: {find}. Nobody has asked, but I'm ready."),
            line(Event.QUIET, "One season gave me nothing at all. I've had worse company than nothing."),
            line(Event.NAMED, "Put a name to {place}. The sheep must have known for years."),
            line(Event.UNCOVERED, "Opened the ground and there was {thing}. I think I said sorry to it."),
            line(Event.MENDED, "Pieced {pot} back together. It wouldn't hold water. Neither does my coat."),
            line(Event.EMPTY_TRENCH, "Paid for a hole with nothing in it. It was a good hole."),
            line(Event.RETURNED, "Put {find} back where I found it. Whoever had this book before me did that once. I see why "
                    + "now."),
            line(Event.SOLD, "Sold {find}. I could still tell you what it weighed."),
            line(Event.NOTHING, "Not much to report. It was a good place not to report from.")),

    FAMILY("somebody it was handed down to",
            line(Event.OPENING, "You left me the machine, the coat and no instructions."),
            line(Event.OPENING, "I used to wait at the gate for you. Now I'm the one who's late for tea."),
            line(Event.BEST, "Found {find}, {where}, and turned round to show you."),
            line(Event.BEST, "You'd have liked this one: {find}. You'd have pretended not to."),
            line(Event.QUIET, "A season with nothing in it. You always said those were the good ones. You said it quite "
                    + "loudly."),
            line(Event.NAMED, "Worked out {place}. You must have walked over it a hundred times. So had I."),
            line(Event.UNCOVERED, "Got down to {thing}. I told it who'd sent me."),
            line(Event.MENDED, "Mended {pot}. You'd have had the last piece in your pocket the whole time."),
            line(Event.EMPTY_TRENCH, "Dug a trench with nothing in it. I could hear you not saying anything."),
            line(Event.RETURNED, "Put {find} back where it was. I can't tell you why. I expect you know."),
            line(Event.SOLD, "Sold {find}. I've decided you'd have understood."),
            line(Event.NOTHING, "Not much to tell you. The meadow says hello, I think.")),

    CHILD("the neighbour's child",
            line(Event.OPENING, "I'm allowed the machine now. I have to shut the gate, fill in my holes and be back for tea."),
            line(Event.OPENING, "Nobody said I could write in this. Nobody said I couldn't."),
            line(Event.BEST, "I found {find}. Me. It was {where}, and I hardly shouted."),
            line(Event.BEST, "Best thing: {find}. I've told everybody. Some of them twice."),
            line(Event.QUIET, "Nothing the whole season. I'm not cross. I was a bit cross."),
            line(Event.NAMED, "I worked out {place} from the pins on the map. I'm going to be unbearable about it."),
            line(Event.UNCOVERED, "There's {thing} down there. It was under everybody the whole time and nobody said."),
            line(Event.MENDED, "I fixed {pot}. Whoever broke it can stop worrying now."),
            line(Event.EMPTY_TRENCH, "I dug a whole trench and it was empty. I've decided it was practice."),
            line(Event.RETURNED, "I put {find} back. I didn't tell anyone, so this is me telling someone."),
            line(Event.SOLD, "Sold {find}. I asked if I could visit it."),
            line(Event.NOTHING, "Nothing happened, but I was here."),
            line(Event.CLOSING, "I've just read this from the start. I used to press so hard.")),

    STRANGER("a stranger with a second-hand detector",
            line(Event.OPENING, "Bought second-hand from a card in a shop window. One detector, one bag, one notebook, not "
                    + "mentioned."),
            line(Event.OPENING, "The card said \"hardly used\". The card was lying, and I'm glad."),
            line(Event.BEST, "For the record: {find}, {where}. Also for the record, I was very pleased."),
            line(Event.BEST, "Best find: {find}. I hadn't planned on minding so much about it."),
            line(Event.QUIET, "One season, nothing recovered. I looked for someone to complain to, and there was only the "
                    + "view."),
            line(Event.NAMED, "Identified {place}. I've lived in towns for years and known them less well."),
            line(Event.UNCOVERED, "Uncovered {thing}. Noted the depth. Then sat down, which I hadn't scheduled."),
            line(Event.MENDED, "Reassembled {pot}. There was no earthly reason to. I'd do it again."),
            line(Event.EMPTY_TRENCH, "One trench, empty. It was a very tidy emptiness."),
            line(Event.RETURNED, "Returned {find} to the ground. I haven't got a column for that."),
            line(Event.SOLD, "Sold {find} for a fair price. I've gone off fair prices."),
            line(Event.NOTHING, "Little to report. I've stopped minding, which may be worth reporting."));

    /** What a page in the notebook can be about. A line is only used if the thing really happened. */
    public enum Event {
        OPENING, BEST, QUIET, NAMED, UNCOVERED, MENDED, EMPTY_TRENCH, RETURNED, SOLD, NOTHING,
        /** Written years after the rest, always. */
        CLOSING
    }

    private record Line(Event event, String words) {
    }

    /** e.g. "the neighbour's child", for the middle of a sentence. */
    public final String who;
    private final List<Line> lines;

    Voice(String who, Line... lines) {
        this.who = who;
        this.lines = List.of(lines);
    }

    private static Line line(Event event, String words) {
        return new Line(event, words);
    }

    /** Every way they have of putting it, with gaps such as {@code {find}} still to fill in. */
    public List<String> words(Event event) {
        return lines.stream().filter(l -> l.event == event).map(Line::words).toList();
    }
}
