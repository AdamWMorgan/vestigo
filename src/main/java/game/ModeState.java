package game;

import com.jme3.app.Application;
import com.jme3.app.state.BaseAppState;
import com.jme3.input.InputManager;
import com.jme3.input.KeyInput;
import com.jme3.input.MouseInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.input.controls.MouseButtonTrigger;

/** Who has the mouse: the meadow, the journal, the estate map, the restoration bench, a trench, the turning year, or the desktop. */
public final class ModeState extends BaseAppState implements ActionListener {
    public enum Mode {
        PLAYING, PAUSED, JOURNAL, MAP, BENCH, TRENCH, SEASON
    }

    private static final String ESCAPE = "mode.escape";
    private static final String JOURNAL = "mode.journal";
    private static final String MAP = "mode.map";
    private static final String QUIT = "mode.quit";
    private static final String CLICK = "mode.click";

    private Mode mode = Mode.PLAYING;
    private float sinceChange;
    private boolean dreaming;
    private boolean handsFull;

    @Override
    protected void initialize(Application app) {
        InputManager in = app.getInputManager();
        in.addMapping(ESCAPE, new KeyTrigger(KeyInput.KEY_ESCAPE));
        in.addMapping(JOURNAL, new KeyTrigger(KeyInput.KEY_TAB), new KeyTrigger(KeyInput.KEY_J));
        in.addMapping(MAP, new KeyTrigger(KeyInput.KEY_M));
        in.addMapping(QUIT, new KeyTrigger(KeyInput.KEY_Q));
        in.addMapping(CLICK, new MouseButtonTrigger(MouseInput.BUTTON_LEFT));
        in.addListener(this, ESCAPE, JOURNAL, MAP, QUIT, CLICK);
        set(Mode.PLAYING);
    }

    @Override
    public void onAction(String name, boolean pressed, float tpf) {
        if (!pressed || mode == Mode.SEASON) { // the seasons answer for themselves
            return;
        }
        switch (name) {
            case ESCAPE -> set(mode == Mode.PLAYING ? Mode.PAUSED : Mode.PLAYING);
            case JOURNAL -> {
                if (!handsFull) {
                    set(mode == Mode.JOURNAL || mode == Mode.BENCH || mode == Mode.TRENCH ? Mode.PLAYING : Mode.JOURNAL);
                }
            }
            case MAP -> {
                if (mode != Mode.BENCH && mode != Mode.TRENCH) { // hands full
                    set(mode == Mode.MAP ? Mode.PLAYING : Mode.MAP);
                }
            }
            case QUIT -> {
                if (mode == Mode.PAUSED) {
                    getApplication().stop();
                }
            }
            case CLICK -> {
                if (mode == Mode.PAUSED) {
                    set(Mode.PLAYING);
                }
            }
            default -> {
            }
        }
    }

    public void pause() {
        if (mode == Mode.PLAYING) {
            set(Mode.PAUSED);
        }
    }

    public void enterBench() {
        if (mode == Mode.PLAYING) {
            set(Mode.BENCH);
        }
    }

    public void leaveBench() {
        if (mode == Mode.BENCH) {
            set(Mode.PLAYING);
        }
    }

    public void enterTrench() {
        if (mode == Mode.PLAYING) {
            set(Mode.TRENCH);
        }
    }

    public void leaveTrench() {
        if (mode == Mode.TRENCH) {
            set(Mode.PLAYING);
        }
    }

    public void enterSeason() {
        if (mode == Mode.PLAYING) {
            set(Mode.SEASON);
        }
    }

    public void leaveSeason() {
        if (mode == Mode.SEASON) {
            set(Mode.PLAYING);
        }
    }

    private void set(Mode next) {
        mode = next;
        sinceChange = 0;
        getApplication().getInputManager().setCursorVisible(next != Mode.PLAYING);
    }

    public Mode mode() {
        return mode;
    }

    public boolean isPlaying() {
        return mode == Mode.PLAYING;
    }

    /** True once play has settled, so the click that resumes the game does not also dig. */
    public boolean acceptsActions() {
        return isSettled() && !handsFull;
    }

    private boolean isSettled() {
        return isPlaying() && !dreaming && sinceChange > 0.12f;
    }

    /** Carrying something to where it will be left: walking, looking and setting it down are all there is to do. */
    public void setHandsFull(boolean full) {
        handsFull = full;
        sinceChange = 0;
    }

    public boolean isHandsFull() {
        return handsFull;
    }

    /** The same as {@link #acceptsActions}, for whoever is carrying something. */
    public boolean acceptsBurying() {
        return isSettled() && handsFull;
    }

    /** While the past shows, the player can walk and look, and nothing else. */
    public void setDreaming(boolean dreaming) {
        this.dreaming = dreaming;
        sinceChange = 0;
    }

    public boolean isDreaming() {
        return dreaming;
    }

    @Override
    public void update(float tpf) {
        sinceChange += tpf;
    }

    @Override
    protected void cleanup(Application app) {
        app.getInputManager().removeListener(this);
    }

    @Override
    protected void onEnable() {
    }

    @Override
    protected void onDisable() {
    }
}
