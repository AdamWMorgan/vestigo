package game.season;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.input.InputManager;
import com.jme3.input.KeyInput;
import com.jme3.input.MouseInput;
import com.jme3.input.RawInputListener;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.AnalogListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.input.controls.MouseAxisTrigger;
import com.jme3.input.controls.MouseButtonTrigger;
import com.jme3.input.event.JoyAxisEvent;
import com.jme3.input.event.JoyButtonEvent;
import com.jme3.input.event.KeyInputEvent;
import com.jme3.input.event.MouseButtonEvent;
import com.jme3.input.event.MouseMotionEvent;
import com.jme3.input.event.TouchEvent;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.scene.Spatial;
import game.GameSession;
import game.ModeState;
import game.artefact.ArtefactCatalog;
import game.artefact.FindLog;
import game.artefact.Specimen;
import game.audio.AudioState;
import game.people.Keepsake;
import game.people.Keepsakes;
import game.people.Sign;
import game.people.Voice;
import game.player.DetectorState;
import game.player.PlayerState;
import game.ui.HandoverPanels;
import game.ui.HudState;
import game.ui.Memoir;
import game.world.Excavations;
import game.world.Shapes;
import game.world.Valley;
import game.world.WorldState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The end of somebody's time with the detector: something to leave, a place to leave it, one last line, and then
 * somebody new. Nothing in the journal, the ground or the save changes until the new person is chosen, and then
 * it changes all at once, so whoever quits halfway is still themselves when they come back.
 */
public final class HandoverState extends BaseAppState implements ActionListener, AnalogListener {
    private static final String USE = "handover.use";
    private static final String CLICK = "handover.click";
    private static final String BACK = "handover.back";
    private static final String UP = "handover.up";
    private static final String DOWN = "handover.down";
    /** As much as fits on a line or two of the notebook. */
    private static final int LONGEST = 80;
    /** So that a double click never answers two questions. */
    private static final float SETTLE = 0.4f;

    // --- the burying, in seconds -------------------------------------------------------------
    private static final float KNEEL = 0.7f;
    private static final int SPADEFULS = 2;
    private static final float SPADEFUL = 0.55f;
    private static final float SET_DOWN = KNEEL + SPADEFULS * SPADEFUL + 0.3f;
    private static final float LOOK = SET_DOWN + 2.6f;
    private static final float SCOOP = 0.45f;
    private static final float TURF = LOOK + 2 * SCOOP + 0.2f;
    private static final float DONE = TURF + 3 * 0.30f + 1.3f;

    private enum Phase {
        LIVING, ASKING, CHOOSING, CARRYING, HERE, BURYING, WRITING, TURNING, MEETING
    }

    private final TypingListener typing = new TypingListener();
    private Phase phase = Phase.LIVING;
    private float clock;
    private ModeState mode;
    private PlayerState player;
    private GameSession session;
    private DetectorState detector;
    private WorldState world;
    private AudioState audio;
    private HandoverPanels panels;
    /** What is being left, and the find it was, or null for something of the player's own. */
    private Specimen gift;
    private FindLog.Entry found;
    private Vector3f spot;
    private Excavations.Pit pit;
    private Spatial held;
    private int stroke;
    private float still;
    private final StringBuilder line = new StringBuilder();
    private boolean backing;
    private boolean atGate;
    private float sinceBreath = 99;

    @Override
    protected void initialize(Application app) {
        mode = getState(ModeState.class);
        player = getState(PlayerState.class);
        session = getState(GameSession.class);
        detector = getState(DetectorState.class);
        world = getState(WorldState.class);
        audio = getState(AudioState.class);
        panels = new HandoverPanels(app, session);
        InputManager in = app.getInputManager();
        in.addMapping(USE, new KeyTrigger(KeyInput.KEY_E));
        in.addMapping(CLICK, new MouseButtonTrigger(MouseInput.BUTTON_LEFT));
        in.addMapping(BACK, new KeyTrigger(KeyInput.KEY_ESCAPE));
        in.addMapping(UP, new MouseAxisTrigger(MouseInput.AXIS_WHEEL, false));
        in.addMapping(DOWN, new MouseAxisTrigger(MouseInput.AXIS_WHEEL, true));
        in.addListener(this, USE, CLICK, BACK, UP, DOWN);
    }

    // --- the gate ------------------------------------------------------------------------------

    /** Asked at the gate instead of the usual question. The mode is already that of the turning year. */
    void ask() {
        go(Phase.ASKING);
        panels.open();
    }

    /** What the player can do with what they are carrying, just here, or empty. */
    public String prompt() {
        if (phase != Phase.CARRYING || !mode.isPlaying() || mode.isDreaming()) {
            return "";
        }
        return getState(SeasonState.class).isAtGate() ? "[E] Choose again" : still > 0.35f ? "[E] Bury it here" : "";
    }

    public boolean isCarrying() {
        return phase == Phase.CARRYING;
    }

    @Override
    public void onAction(String name, boolean pressed, float tpf) {
        if (!pressed || phase == Phase.LIVING) {
            return;
        }
        if (phase == Phase.CARRYING) {
            if (name.equals(USE) && mode.acceptsBurying()) {
                if (getState(SeasonState.class).isBesideGate()) {
                    mode.enterSeason();
                    offer();
                } else {
                    here();
                }
            }
            return;
        }
        if (clock < SETTLE) {
            return;
        }
        Vector2f cursor = getApplication().getInputManager().getCursorPosition();
        boolean click = name.equals(CLICK);
        switch (phase) {
            case ASKING -> {
                if (click && panels.over(HandoverPanels.CHOOSE, cursor)) {
                    offer();
                } else if (name.equals(BACK) || click && panels.over(HandoverPanels.NOT_YET, cursor)) {
                    backing = true; // on the next frame, or the same key press would go on to pause the game
                }
            }
            case CHOOSING -> {
                int row = panels.row(cursor);
                if (click && row >= 0) {
                    take(row);
                } else if (name.equals(BACK) || click && panels.over(HandoverPanels.PUT_BACK, cursor)) {
                    gift = null;
                    backing = true;
                }
            }
            case HERE -> {
                if (click && panels.over(HandoverPanels.HERE, cursor)) {
                    bury();
                } else if (name.equals(BACK) || click && panels.over(HandoverPanels.FURTHER, cursor)) {
                    backing = true;
                }
            }
            case WRITING -> {
                if (click && panels.over(HandoverPanels.WRITE, cursor) && !line.toString().isBlank()) {
                    leave(line.toString().strip());
                } else if (click && panels.over(HandoverPanels.BLANK, cursor)) {
                    leave("");
                }
            }
            case MEETING -> {
                int who = panels.who(cursor);
                if (click && who >= 0) {
                    handOn(HandoverPanels.NEXT.get(who));
                }
            }
            default -> {
            }
        }
    }

    @Override
    public void onAnalog(String name, float value, float tpf) {
        if (phase == Phase.CHOOSING) {
            panels.scroll(name.equals(UP) ? -1 : 1);
        }
    }

    private void go(Phase next) {
        phase = next;
        clock = 0;
    }

    // --- something to leave --------------------------------------------------------------------

    private void offer() {
        List<HandoverPanels.Choice> choices = new ArrayList<>();
        for (String id : ArtefactCatalog.OWN) {
            choices.add(new HandoverPanels.Choice(Keepsakes.own(session.catalog(), id, session.seed(), session.season()), null));
        }
        session.finds().entries().stream()
                .filter(e -> e.isInHand() && e.definition().material().voice != null) // it has to ring, or nobody would ever find it
                .filter(e -> !e.definition().id().equals(ArtefactCatalog.FLAT_TIN)) // that one is M.'s joke, and has been left already
                .sorted(Comparator.<FindLog.Entry>comparingInt(e -> e.definition().rarity().stars).thenComparingInt(e -> e.specimen().value()).reversed())
                .forEach(e -> choices.add(new HandoverPanels.Choice(e.specimen(), e)));
        go(Phase.CHOOSING);
        panels.offer(choices);
        audio.page();
    }

    private void take(int row) {
        HandoverPanels.Choice choice = panels.choice(row);
        gift = choice.specimen();
        found = choice.find();
        audio.pickup();
        backing = true;
    }

    /** Back to the meadow, with something in hand or without. */
    private void walkOn() {
        boolean carrying = gift != null;
        boolean before = phase == Phase.HERE;
        panels.hide();
        mode.leaveSeason();
        mode.setHandsFull(carrying);
        carry(carrying);
        still = 0;
        go(carrying ? Phase.CARRYING : Phase.LIVING);
        if (carrying && !before) {
            getState(HudState.class).hint("Find the right place for it. There's no hurry.", 7);
        }
    }

    /** The detector stays on its strap until both hands are free again. */
    private void carry(boolean something) {
        detector.setStowed(something);
        detector.setOutOfSight(something);
    }

    // --- a place for it ----------------------------------------------------------------------------

    private void here() {
        Vector3f at = ahead();
        String trouble = trouble(at.x, at.z);
        if (trouble != null) {
            audio.knock();
            getState(HudState.class).hint(trouble);
            return;
        }
        spot = at;
        mode.enterSeason();
        go(Phase.HERE);
        panels.askHere();
    }

    /** The turf at the player's feet, or a little way on if that is where they are looking. */
    private Vector3f ahead() {
        Vector3f gaze = getApplication().getCamera().getDirection();
        float drop = getApplication().getCamera().getLocation().y - player.feet().y;
        float reach = gaze.y > -0.3f ? 1.3f : FastMath.clamp(drop * FastMath.sqrt(1 - gaze.y * gaze.y) / -gaze.y, 0.7f, 1.8f);
        Vector3f at = player.feet().add(player.forward().multLocal(reach));
        at.y = world.ground().height(at.x, at.z);
        return at;
    }

    /** Why it can't go here, or null. */
    private String trouble(float x, float z) {
        Valley valley = world.valley();
        if (valley.streamDistance(x, z) < valley.streamHalfWidth(z) + 1.4f) {
            return "Too near the water. It wouldn't stay.";
        }
        boolean good = Math.abs(x) < 80 && z > -78 && z < valley.southLimit(x) - 1.5f
                && new Vector2f(x, z).distance(Valley.BENCH) > 3
                && !world.obstacles().blocks(x, z, 0.8f)
                && session.trenches().all().stream().allMatch(t -> t.isBackfilled() || t.site().distance(x, z) > 1)
                && world.excavations().dug().stream().allMatch(p -> p.isRefilled() || FastMath.sqr(p.x() - x) + FastMath.sqr(p.z() - z) > 1)
                && session.keepsakes().all().stream().noneMatch(k -> near(k, x, z));
        return good ? null : "Not here.";
    }

    private static boolean near(Keepsake k, float x, float z) {
        return FastMath.sqr(k.x() - x) + FastMath.sqr(k.z() - z) < 1.5f * 1.5f;
    }

    private void bury() {
        go(Phase.BURYING);
        clock = -0.5f * session.people().showing(Sign.KNEES, session.season());
        stroke = 0;
        panels.hide();
        getApplication().getInputManager().setCursorVisible(false);
        pit = world.excavations().open(spot.x, spot.z, 0.27f, spot.subtract(player.feet()).setY(0).normalizeLocal());
        player.setRooted(true);
    }

    /** A small hole, one thing set down in it, and the turf laid back more carefully than ever. */
    private void bury(float tpf) {
        player.glanceAt(spot, 1 - FastMath.exp(-4 * tpf));
        if (stroke < SPADEFULS && clock > KNEEL + stroke * SPADEFUL) {
            stroke++;
            pit.deepen(stroke / (float) SPADEFULS);
            world.excavations().burst(spot.x, spot.z, stroke == 1);
            audio.dig(stroke);
        }
        if (clock > SET_DOWN && clock < LOOK + SCOOP) {
            if (held == null) {
                held = session.registry().model(gift, Math.max(0.05f, gift.definition().displaySize()));
                ((SimpleApplication) getApplication()).getRootNode().attachChild(held);
            }
            float down = FastMath.clamp((clock - SET_DOWN) / 1.5f, 0, 1);
            down = down * down * (3 - 2 * down);
            Vector3f hand = getApplication().getCamera().getLocation().add(getApplication().getCamera().getDirection().mult(0.42f));
            held.setLocalTranslation(hand.interpolateLocal(spot.add(0, -0.17f, 0), down));
            held.setLocalRotation(Shapes.yaw(player.yaw()).mult(new Quaternion().fromAngleAxis(-down * 1.35f, Vector3f.UNIT_X)));
        }
        for (int i = 0; i < 2; i++) {
            if (stroke == SPADEFULS + i && clock > LOOK + i * SCOOP) {
                stroke++;
                audio.scoop(i);
                player.nod(0.02f);
            }
        }
        if (clock > LOOK && clock < TURF) {
            pit.fill(FastMath.clamp((clock - LOOK) / (2 * SCOOP), 0, 1));
        }
        if (held != null && clock > LOOK + SCOOP) {
            putAway();
        }
        for (int i = 0; i < 3; i++) {
            if (stroke == SPADEFULS + 2 + i && clock > TURF + i * 0.30f) {
                stroke++;
                if (i == 0) {
                    pit.close();
                }
                audio.pat(i);
                player.nod(0.03f);
                world.excavations().puff(spot);
            }
        }
        if (clock > DONE) {
            player.setRooted(false);
            line.setLength(0);
            go(Phase.WRITING);
            getApplication().getInputManager().setCursorVisible(true);
            getApplication().getInputManager().addRawInputListener(typing);
            panels.askForLine();
            audio.page();
        }
    }

    private void putAway() {
        if (held != null) {
            held.removeFromParent();
            held = null;
        }
    }

    // --- the last line, and somebody new ---------------------------------------------------------------

    private void leave(String last) {
        line.setLength(0);
        line.append(last);
        getApplication().getInputManager().removeRawInputListener(typing);
        panels.finishLine();
        audio.page();
        go(Phase.TURNING);
        getState(SeasonState.class).shutGate();
    }

    /** The old season has been looked back on, and it is dark. */
    void meet() {
        go(Phase.MEETING);
        panels.askWho();
    }

    /** Everything that happens to the land, the journal and the save happens here, between two frames. */
    private void handOn(Voice next) {
        List<String> memoir = Memoir.write(session, world.valley().zones());
        player.place(Valley.GATE.x, world.valley().southLimit(Valley.GATE.x) - 1.4f, 0, -0.12f);
        session.handOn(new GameSession.Legacy(gift, found, spot.x, spot.z), memoir, line.toString(), next);
        gift = null;
        found = null;
        pit = null;
        mode.setHandsFull(false);
        carry(false);
        panels.finishWho();
        audio.page();
        go(Phase.LIVING);
        getState(SeasonState.class).welcome();
    }

    @Override
    public void update(float tpf) {
        boolean last = session.people().isLast(session.season());
        world.setEvening(last);
        audio.setQuiet(last);
        breathe(tpf);
        float dt = Math.min(tpf, 0.05f);
        clock += dt;
        if (backing) {
            backing = false;
            walkOn();
            return;
        }
        if (mode.isHandsFull()) {
            carry(true); // the bench and the past both like to put the detector back in hand
        }
        Vector2f cursor = getApplication().getInputManager().getCursorPosition();
        switch (phase) {
            case CARRYING -> still = player.speed() < 0.25f && mode.isPlaying() ? still + dt : 0;
            case BURYING -> bury(dt);
            default -> panels.update(tpf, cursor, line.toString());
        }
    }

    /** Leaning on the gate for a moment, some years more than others. */
    private void breathe(float tpf) {
        sinceBreath += tpf;
        boolean there = mode.isPlaying() && !mode.isDreaming() && getState(SeasonState.class).isBesideGate();
        if (there && !atGate && sinceBreath > 45 && session.people().showing(Sign.BREATH, session.season()) > 0) {
            sinceBreath = 0;
            audio.breath();
        }
        atGate = there;
    }

    /** Letters go on the page, and nowhere else: M is a letter here, not a map. */
    private final class TypingListener implements RawInputListener {
        @Override
        public void onKeyEvent(KeyInputEvent evt) {
            if (!evt.isPressed() && !evt.isRepeating()) {
                return; // letting go of a key still counts, or the feet would walk on by themselves afterwards
            }
            evt.setConsumed();
            if (phase != Phase.WRITING) {
                return;
            }
            char c = evt.getKeyChar();
            if (evt.getKeyCode() == KeyInput.KEY_BACK) {
                if (!line.isEmpty()) {
                    line.setLength(line.length() - 1);
                }
            } else if (evt.getKeyCode() == KeyInput.KEY_RETURN || evt.getKeyCode() == KeyInput.KEY_NUMPADENTER) {
                if (!evt.isRepeating() && clock > SETTLE && !line.toString().isBlank()) {
                    leave(line.toString().strip());
                }
            } else if (evt.getKeyCode() == KeyInput.KEY_UNKNOWN && line.length() < LONGEST && panels.canWrite(c) && (c != ' ' || !line.isEmpty())) {
                line.append(c);
            }
        }

        @Override
        public void beginInput() {
        }

        @Override
        public void endInput() {
        }

        @Override
        public void onJoyAxisEvent(JoyAxisEvent evt) {
        }

        @Override
        public void onJoyButtonEvent(JoyButtonEvent evt) {
        }

        @Override
        public void onMouseMotionEvent(MouseMotionEvent evt) {
        }

        @Override
        public void onMouseButtonEvent(MouseButtonEvent evt) {
        }

        @Override
        public void onTouchEvent(TouchEvent evt) {
        }
    }

    @Override
    protected void cleanup(Application app) {
        app.getInputManager().removeListener(this);
        app.getInputManager().removeRawInputListener(typing);
        putAway();
        panels.dispose();
    }

    @Override
    protected void onEnable() {
    }

    @Override
    protected void onDisable() {
    }
}
