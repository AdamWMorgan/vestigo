package game.season;

import com.jme3.app.Application;
import com.jme3.app.state.BaseAppState;
import com.jme3.input.InputManager;
import com.jme3.input.KeyInput;
import com.jme3.input.MouseInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.input.controls.MouseButtonTrigger;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import game.GameSession;
import game.ModeState;
import game.audio.AudioState;
import game.player.DetectorState;
import game.player.ExcavationState;
import game.player.PlayerState;
import game.trench.TrenchState;
import game.ui.HudState;
import game.ui.SeasonPanels;
import game.world.Valley;

/**
 * Shutting the farm gate on one season and opening it on the next. Only ever because the player asked:
 * nothing runs out, and nothing hurries them.
 */
public final class SeasonState extends BaseAppState implements ActionListener {
    private static final String USE = "season.use";
    private static final String CLICK = "season.click";
    private static final String ON = "season.on";
    private static final String BACK = "season.back";
    /** How near the gate to stand, and how squarely to face it. The fence line stops the feet some way short. */
    private static final float REACH = 4.4f;
    private static final float FACING = 0.6f;
    private static final float HALF_GATE = 2.1f;

    private static final float DARKEN = 1.2f;
    private static final float LIGHTEN = 1.6f;
    /** Seconds from one picture to the next, and for all of them together. */
    private static final float PICTURE = 1.5f;
    private static final float YEAR = 3 * PICTURE + 2.4f;
    /** So that one click too many does not skip a page nobody has read. */
    private static final float SETTLE = 0.5f;

    private enum Phase {
        AWAY, ASKING, STAYING, DARKENING, READING, TURNING, MEETING, LIGHTENING
    }

    private Phase phase = Phase.AWAY;
    private float clock;
    private ModeState mode;
    private PlayerState player;
    private GameSession session;
    private SeasonPanels panels;
    /** Somebody is leaving for good, and somebody else is on their way. */
    private boolean handingOn;

    @Override
    protected void initialize(Application app) {
        mode = getState(ModeState.class);
        player = getState(PlayerState.class);
        session = getState(GameSession.class);
        panels = new SeasonPanels(app, session);
        InputManager in = app.getInputManager();
        in.addMapping(USE, new KeyTrigger(KeyInput.KEY_E));
        in.addMapping(CLICK, new MouseButtonTrigger(MouseInput.BUTTON_LEFT));
        in.addMapping(ON, new KeyTrigger(KeyInput.KEY_SPACE), new KeyTrigger(KeyInput.KEY_RETURN));
        in.addMapping(BACK, new KeyTrigger(KeyInput.KEY_ESCAPE));
        in.addListener(this, USE, CLICK, ON, BACK);
    }

    /** Standing at the farm gate and looking over it, with nothing better to do there. */
    public boolean isAtGate() {
        return mode.isPlaying() && isBesideGate()
                && getState(ExcavationState.class).isIdle() && getState(TrenchState.class).withinReach() == null
                && getState(DetectorState.class).diggable() == null; // something by the gate comes first
    }

    boolean isBesideGate() {
        Vector3f feet = player.feet();
        return Math.abs(feet.x - Valley.GATE.x) < HALF_GATE && Math.abs(Valley.GATE.y - feet.z) < REACH && player.forward().z > FACING;
    }

    /** The one leaving has done everything they wanted to. The year turns as it always has, up to the gate. */
    void shutGate() {
        handingOn = true;
        panels.ask(session.season());
        go(Phase.DARKENING);
    }

    /** Somebody new is here, and so is the new season. */
    void welcome() {
        go(Phase.LIGHTENING);
    }

    /** Into the new season, or first to whoever is standing at the gate. */
    private void open() {
        if (handingOn) {
            go(Phase.MEETING);
            getState(HandoverState.class).meet();
        } else {
            go(Phase.LIGHTENING);
        }
    }

    @Override
    public void onAction(String name, boolean pressed, float tpf) {
        if (!pressed) {
            return;
        }
        if (phase == Phase.AWAY) {
            if (name.equals(USE) && mode.acceptsActions() && isAtGate()) {
                mode.enterSeason();
                getState(AudioState.class).page();
                if (session.people().isLast(session.season())) {
                    getState(HandoverState.class).ask();
                    return;
                }
                go(Phase.ASKING);
                panels.ask(session.season());
            }
            return;
        }
        if (phase == Phase.ASKING) {
            Vector2f cursor = getApplication().getInputManager().getCursorPosition();
            if (name.equals(CLICK) && panels.overEnd(cursor)) {
                go(Phase.DARKENING);
            } else if (name.equals(BACK) || name.equals(CLICK) && panels.overStay(cursor)) {
                go(Phase.STAYING); // on the next frame, or the same key press would go on to pause the game
            }
        } else if (clock > SETTLE && !name.equals(USE)) {
            if (phase == Phase.READING) {
                go(Phase.TURNING);
                getState(AudioState.class).page();
            } else if (phase == Phase.TURNING) {
                open();
            }
        }
    }

    private void go(Phase next) {
        phase = next;
        clock = 0;
    }

    @Override
    public void update(float tpf) {
        if (phase == Phase.AWAY) {
            return;
        }
        clock += Math.min(tpf, 0.05f);
        Vector2f cursor = getApplication().getInputManager().getCursorPosition();
        switch (phase) {
            case ASKING -> panels.updateAsking(tpf, cursor);
            case STAYING -> leave();
            case DARKENING -> {
                panels.darken(clock / DARKEN);
                if (clock > DARKEN + 0.05f) { // black on screen by now, whatever the next frame costs
                    turn();
                    go(Phase.READING);
                }
            }
            case READING -> panels.updateReading(tpf, clock);
            case TURNING -> {
                panels.updateTurning(tpf, clock / PICTURE);
                if (clock > YEAR) {
                    open();
                }
            }
            case MEETING -> panels.updateMeeting(tpf);
            default -> {
                panels.lighten(tpf, clock / LIGHTEN);
                if (clock > LIGHTEN) {
                    leave();
                    getState(HudState.class).hint(handingOn ? "The same bag, and the same old notebook. The writing at the end is new."
                            : session.people().isLast(session.season()) ? "The plough has been over. The light seems to be staying later this year"
                            : "Season " + session.season() + ". The plough has been over, and the turf is whole again", 7);
                    handingOn = false;
                }
            }
        }
    }

    private void leave() {
        go(Phase.AWAY);
        panels.hide();
        mode.leaveSeason();
    }

    private void turn() {
        panels.close(session.season()); // while the old season is still the one to look back on
        if (handingOn) {
            return; // it stays so until somebody else has the detector
        }
        player.place(player.feet().x, player.feet().z, 0, -0.12f); // back through the gate, facing the meadow
        session.nextSeason();
    }

    @Override
    protected void cleanup(Application app) {
        app.getInputManager().removeListener(this);
        panels.dispose();
    }

    @Override
    protected void onEnable() {
    }

    @Override
    protected void onDisable() {
    }
}
