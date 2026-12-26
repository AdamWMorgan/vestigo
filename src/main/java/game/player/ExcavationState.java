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
import game.bench.BenchState;
import game.people.Sign;
import game.season.SeasonState;
import game.trench.Trench;
import game.trench.TrenchState;
import game.ui.HudState;
import game.world.Excavations;
import game.world.Shapes;
import game.world.TrenchWorks;
import game.world.WorldState;

import java.util.function.Consumer;

/** Three spadefuls, a crater, something muddy rising into the light, and the turf put back after. */
public final class ExcavationState extends BaseAppState implements ActionListener {
    private static final String DIG = "excavate.dig";
    private static final String REFILL = "excavate.refill";
    private static final int STROKES = 3;
    private static final int SCOOPS = 2;
    private static final int PATS = 3;
    private static final float SCOOP_TIME = 0.38f;
    private static final float PAT_TIME = 0.27f;
    private static final float REFILL_REACH = 2.5f;
    private static final float HANDS_FREE = 1.15f;
    /** Seconds the years add to kneeling down, and to getting up again. */
    private static final float DOWN = 0.55f;
    private static final float UP = 0.40f;

    /** Something open in the turf that can be put back. */
    private record Opening(Vector3f mouth, int scoops, Consumer<Float> fill, Runnable close, Consumer<Integer> puff) {
    }

    private enum Phase {
        IDLE, DIGGING, LIFTING, REFILLING
    }

    private Phase phase = Phase.IDLE;
    private float clock;
    private float strokeTime;
    private int stroke;
    private boolean tidy;
    private BuriedArtefact target;
    private Excavations.Pit pit;
    private Opening opening;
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
        in.addMapping(REFILL, new KeyTrigger(KeyInput.KEY_R));
        in.addListener(this, DIG, REFILL);
    }

    @Override
    public void onAction(String name, boolean pressed, float tpf) {
        if (!pressed || phase != Phase.IDLE || !getState(ModeState.class).acceptsActions()) {
            return;
        }
        if (name.equals(REFILL)) {
            Excavations.Pit open = refillable();
            Trench trench = open == null ? getState(TrenchState.class).askToFill() : null;
            if (open != null) {
                refill(new Opening(open.mouth(), SCOOPS, open::fill, open::close, pat -> world.excavations().puff(open.mouth())));
            } else if (trench != null) {
                refill(opening(trench));
            }
            return;
        }
        if (getState(BenchState.class).isWithinReach() || getState(TrenchState.class).withinReach() != null
                || getState(SeasonState.class).isAtGate()) {
            return; // E belongs to the bench, the trench or the gate here
        }
        BuriedArtefact found = detector.diggable();
        if (found == null) {
            audio.knock();
            getState(HudState.class).hint(detector.hasReading() ? "Not quite under the coil yet. Follow the signal in."
                    : "Nothing under the coil. Sweep until the detector sings.");
            return;
        }
        begin(found);
    }

    private void begin(BuriedArtefact found) {
        target = found;
        tidy = detector.isCentred(found);
        strokeTime = tidy ? 0.34f : 0.48f;
        phase = Phase.DIGGING;
        clock = -DOWN * knees();
        stroke = 0;
        mouth = new Vector3f(found.x, world.ground().height(found.x, found.z), found.z);
        Vector3f away = mouth.subtract(player.feet()).setY(0).normalizeLocal();
        pit = world.excavations().open(found.x, found.z, tidy ? 0.27f : 0.37f, away);
        player.setRooted(true);
        detector.setStowed(true);
    }

    private float knees() {
        return session.people().showing(Sign.KNEES, session.season());
    }

    /** The open hole the player is looking closely at and could refill right now, or null. */
    public Excavations.Pit refillable() {
        Vector3f at = phase == Phase.IDLE ? gazeOnGround(REFILL_REACH) : null;
        return at == null ? null : world.excavations().openPitAt(at.x, at.z);
    }

    /** The spot of turf the player is looking at, or null if it is further away than this. */
    public Vector3f gazeOnGround(float farthest) {
        Vector3f eye = getApplication().getCamera().getLocation();
        Vector3f gaze = getApplication().getCamera().getDirection();
        float drop = eye.y - player.feet().y;
        if (gaze.y > -0.2f) {
            return null;
        }
        float reach = 0;
        for (int i = 0; i < 4; i++) { // walk the line of sight down onto the sloping ground
            reach = drop / -gaze.y;
            drop = eye.y - world.ground().height(eye.x + gaze.x * reach, eye.z + gaze.z * reach);
        }
        float x = eye.x + gaze.x * reach;
        float z = eye.z + gaze.z * reach;
        if (FastMath.sqr(x - player.feet().x) + FastMath.sqr(z - player.feet().z) > farthest * farthest) {
            return null;
        }
        return new Vector3f(x, 0, z);
    }

    /** A trench goes back the way a hole does, only with more shovelling. */
    private Opening opening(Trench trench) {
        TrenchWorks works = getState(TrenchState.class).works(trench);
        return new Opening(works.above(0), SCOOPS + Math.round(trench.site().area() / 4), works::fill,
                () -> session.trenches().fill(trench), pat -> {
                    for (int side = -1; side <= 1; side++) {
                        world.excavations().puff(works.above(0.6f * side + 0.2f * (pat - 1)));
                    }
                });
    }

    private void refill(Opening open) {
        opening = open;
        mouth = open.mouth;
        phase = Phase.REFILLING;
        clock = -DOWN * knees();
        stroke = 0;
        player.setRooted(true);
        detector.setStowed(true);
    }

    /** A few scoops of spoil, the turf laid back on top, then three pats to say sorry to the farmer. */
    private void putBack() {
        int scoops = opening.scoops;
        float scooping = scoops * SCOOP_TIME;
        if (stroke < scoops && clock >= stroke * SCOOP_TIME + 0.10f) {
            audio.scoop(stroke % SCOOPS);
            player.nod(0.03f);
            stroke++;
        }
        if (stroke <= scoops) {
            float filled = FastMath.clamp((clock - 0.10f) / scooping, 0, 1);
            opening.fill.accept(filled * filled * (3 - 2 * filled));
        }
        if (stroke >= scoops && stroke < scoops + PATS
                && clock >= scooping + 0.16f + (stroke - scoops) * PAT_TIME) {
            if (stroke == scoops) {
                opening.close.run();
            }
            audio.pat(SCOOPS + stroke - scoops);
            player.nod(0.045f);
            opening.puff.accept(stroke - scoops);
            stroke++;
        }
        if (clock > scooping + 0.16f + PATS * PAT_TIME + 0.15f + UP * knees()) {
            player.setRooted(false);
            detector.setStowed(false);
            phase = Phase.IDLE;
        }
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
                world.excavations().burst(target.x, target.z, stroke == 1);
                audio.dig(stroke);
            }
            if (clock > STROKES * strokeTime + 0.25f) {
                unearth();
            }
        } else if (phase == Phase.LIFTING) {
            lift(tpf);
        } else {
            player.glanceAt(mouth, 1 - FastMath.exp(-6 * tpf));
            putBack();
        }
    }

    private void unearth() {
        phase = Phase.LIFTING;
        clock = 0;
        target.markRecovered();
        lifted = session.registry().encrusted(target.specimen, target.definition.displaySize());
        lifted.setLocalTranslation(mouth.add(0, -0.15f, 0));
        root.attachChild(lifted);
        audio.pickup();
        session.finds().add(new FindLog.Entry(target.specimen, target.spot, target.x, target.z,
                Math.round(target.depth * 100), tidy, "", "", "", session.season(), target.keepsake));
    }

    /** Rises from the hole, turns once in the sunlight, then slips into the finds pouch. */
    private void lift(float tpf) {
        float rise = 1 - (float) Math.pow(1 - Math.min(1, clock / 0.9f), 3);
        Vector3f eye = getApplication().getCamera().getLocation();
        // Held up for a look: a coin comes right to the eye, a horseshoe to arm's length.
        Vector3f gaze = getApplication().getCamera().getDirection();
        float reach = 0.17f + 2.6f * target.definition.displaySize();
        Vector3f held = eye.add(gaze.mult(reach)).addLocal(0, 0.006f * FastMath.sin(clock * 3), 0);
        Vector3f show = mouth.add(0, -0.15f, 0).interpolateLocal(held, rise);
        float stowTime = FastMath.clamp((clock - 1.9f) / 0.4f, 0, 1);
        Vector3f pouch = eye.add(player.right().multLocal(0.25f)).addLocal(0, -0.55f, 0);
        show.interpolateLocal(pouch, stowTime * stowTime);
        lifted.setLocalTranslation(show);
        lifted.setLocalRotation(Shapes.yaw(player.yaw() + 0.6f + clock * 2.0f));
        lifted.setLocalScale(target.definition.displaySize() * (1 - 0.8f * stowTime));

        if (clock > HANDS_FREE + UP * knees()) { // hands free again while it is still being admired
            player.setRooted(false);
            detector.setStowed(false);
        }
        if (stowTime >= 1) {
            lifted.removeFromParent();
            lifted = null;
            phase = Phase.IDLE;
        }
    }

    /** Nothing being dug, admired or refilled. */
    public boolean isIdle() {
        return phase == Phase.IDLE;
    }

    public boolean isBusy() {
        return phase == Phase.DIGGING || phase == Phase.REFILLING || (phase == Phase.LIFTING && clock < HANDS_FREE + UP * knees());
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
