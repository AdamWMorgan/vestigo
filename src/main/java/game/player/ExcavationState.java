package game.player;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.input.InputManager;
import com.jme3.input.KeyInput;
import com.jme3.input.MouseInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.input.controls.MouseButtonTrigger;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import game.GameSession;
import game.ModeState;
import game.artefact.BuriedArtefact;
import game.artefact.FindLog;
import game.audio.AudioState;
import game.ui.HudState;
import game.world.Excavations;
import game.world.Shapes;
import game.world.WorldState;

/** Three spadefuls, a crater, and something muddy rising into the light. */
public final class ExcavationState extends BaseAppState implements ActionListener {
    private static final String DIG = "excavate.dig";
    private static final int STROKES = 3;

    private enum Phase {
        IDLE, DIGGING, LIFTING
    }

    private Phase phase = Phase.IDLE;
    private float clock;
    private float strokeTime;
    private int stroke;
    private boolean tidy;
    private BuriedArtefact target;
    private Excavations.Pit pit;
    private Spatial lifted;
    private Vector3f mouth;
    private PlayerState player;
    private DetectorState detector;
    private WorldState world;
    private AudioState audio;
    private GameSession session;
    private Node root;

    @Override
    protected void initialize(Application app) {
        player = getState(PlayerState.class);
        detector = getState(DetectorState.class);
        world = getState(WorldState.class);
        audio = getState(AudioState.class);
        session = getState(GameSession.class);
        root = ((SimpleApplication) app).getRootNode();
        InputManager in = app.getInputManager();
        in.addMapping(DIG, new MouseButtonTrigger(MouseInput.BUTTON_LEFT), new KeyTrigger(KeyInput.KEY_E));
        in.addListener(this, DIG);
    }

    @Override
    public void onAction(String name, boolean pressed, float tpf) {
        if (!pressed || phase != Phase.IDLE || !getState(ModeState.class).acceptsActions()) {
            return;
        }
        BuriedArtefact found = detector.diggable();
        if (found == null) {
            audio.knock();
            getState(HudState.class).hint("Nothing under the coil. Sweep until the detector sings.");
            return;
        }
        begin(found);
    }

    private void begin(BuriedArtefact found) {
        target = found;
        tidy = detector.isCentred(found);
        strokeTime = tidy ? 0.34f : 0.48f;
        phase = Phase.DIGGING;
        clock = 0;
        stroke = 0;
        mouth = new Vector3f(found.x, world.ground().height(found.x, found.z), found.z);
        Vector3f away = mouth.subtract(player.feet()).setY(0).normalizeLocal();
        pit = world.excavations().open(found.x, found.z, tidy ? 0.27f : 0.37f, away);
        player.setRooted(true);
        detector.setStowed(true);
    }

    @Override
    public void update(float tpf) {
        if (phase == Phase.IDLE || !getState(ModeState.class).isPlaying()) {
            return;
        }
        clock += tpf;
        if (phase == Phase.DIGGING) {
            player.glanceAt(mouth, 1 - FastMath.exp(-6 * tpf));
            if (stroke < STROKES && clock >= stroke * strokeTime + 0.12f) {
                stroke++;
                pit.deepen(stroke / (float) STROKES);
                world.excavations().burst(target.x, target.z);
                audio.dig(stroke);
            }
            if (clock > STROKES * strokeTime + 0.25f) {
                unearth();
            }
        } else {
            lift(tpf);
        }
    }

    private void unearth() {
        phase = Phase.LIFTING;
        clock = 0;
        target.markRecovered();
        lifted = session.registry().encrusted(target.definition, target.definition.displaySize());
        lifted.setLocalTranslation(mouth.add(0, -0.15f, 0));
        root.attachChild(lifted);
        audio.discovery(target.definition.rarity());
        session.finds().add(new FindLog.Entry(target.definition, target.spot, Math.round(target.depth * 100), tidy));
    }

    /** Rises from the hole, turns once in the sunlight, then slips into the finds pouch. */
    private void lift(float tpf) {
        float rise = 1 - (float) Math.pow(1 - Math.min(1, clock / 0.9f), 3);
        Vector3f eye = getApplication().getCamera().getLocation();
        Vector3f show = mouth.clone().interpolateLocal(eye, 0.42f * rise);
        show.y = mouth.y - 0.15f + rise * 0.80f + 0.015f * FastMath.sin(clock * 3);
        float stowTime = FastMath.clamp((clock - 1.9f) / 0.4f, 0, 1);
        Vector3f pouch = eye.add(player.right().multLocal(0.25f)).addLocal(0, -0.55f, 0);
        show.interpolateLocal(pouch, stowTime * stowTime);
        lifted.setLocalTranslation(show);
        lifted.setLocalRotation(Shapes.yaw(player.yaw() + 0.6f + clock * 2.0f));
        lifted.setLocalScale(target.definition.displaySize() * (1 - 0.8f * stowTime));

        if (clock > 1.15f) { // hands free again while it is still being admired
            player.setRooted(false);
            detector.setStowed(false);
        }
        if (stowTime >= 1) {
            lifted.removeFromParent();
            lifted = null;
            phase = Phase.IDLE;
        }
    }

    public boolean isBusy() {
        return phase == Phase.DIGGING || (phase == Phase.LIFTING && clock < 1.15f);
    }

    @Override
    protected void cleanup(Application app) {
        app.getInputManager().removeListener(this);
        if (lifted != null) {
            lifted.removeFromParent();
        }
    }

    @Override
    protected void onEnable() {
    }

    @Override
    protected void onDisable() {
    }
}
