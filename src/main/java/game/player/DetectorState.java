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
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import game.GameSession;
import game.ModeState;
import game.artefact.BuriedArtefact;
import game.artefact.MaterialClass;
import game.audio.AudioState;
import game.world.Tint;
import game.world.Valley;
import game.world.WorldState;

import java.util.HashSet;
import java.util.Set;

/** Swings the coil, listens to the ground and turns what it hears into sound and numbers. */
public final class DetectorState extends BaseAppState implements ActionListener {
    private static final String PINPOINT_KEY = "detector.pinpoint.key";
    private static final String PINPOINT_MOUSE = "detector.pinpoint.mouse";
    private static final float SWEEP_REACH = 1.45f;
    private static final float PINPOINT_REACH = 0.85f;
    private static final float DIG_REACH = 0.95f;

    private final Set<String> pinpointHeld = new HashSet<>();
    private final Vector3f coil = new Vector3f();
    private final Vector3f coilVelocity = new Vector3f();
    private DetectorRig rig;
    private PlayerState player;
    private WorldState world;
    private AudioState audio;
    private GameSession session;
    private ModeState mode;
    private boolean stowed;
    private float idle;
    private float sweepPhase;
    private float pinpointBlend;
    private float stowBlend;

    private float strength;
    private float shownStrength;
    private float nextPing;
    private float nextReading;
    private float readingHold;
    private int vdi;
    private MaterialClass heard;
    private BuriedArtefact target;
    private float targetAge = 99;

    @Override
    protected void initialize(Application app) {
        player = getState(PlayerState.class);
        world = getState(WorldState.class);
        audio = getState(AudioState.class);
        session = getState(GameSession.class);
        mode = getState(ModeState.class);
        rig = new DetectorRig(app.getAssetManager());
        ((SimpleApplication) app).getRootNode().attachChild(rig.node);
        coil.set(restPoint(0));

        InputManager in = app.getInputManager();
        in.addMapping(PINPOINT_KEY, new KeyTrigger(KeyInput.KEY_F));
        in.addMapping(PINPOINT_MOUSE, new MouseButtonTrigger(MouseInput.BUTTON_RIGHT));
        in.addListener(this, PINPOINT_KEY, PINPOINT_MOUSE);
    }

    @Override
    public void onAction(String name, boolean pressed, float tpf) {
        if (pressed) {
            pinpointHeld.add(name);
        } else {
            pinpointHeld.remove(name);
        }
    }

    @Override
    public void update(float tpf) {
        float dt = Math.min(tpf, 0.05f);
        boolean pinpoint = isPinpointing();
        player.setSpeedFactor(pinpoint ? 0.38f : 1);
        pinpointBlend = approach(pinpointBlend, pinpoint ? 1 : 0, 9, dt);
        stowBlend = approach(stowBlend, stowed ? 1 : 0, 7, dt);

        if (mode.isPlaying()) {
            swing(dt);
        }
        listen(pinpoint);
        speak(pinpoint, dt);
        readout(pinpoint, dt);
    }

    // --- movement ----------------------------------------------------------------------

    private void swing(float dt) {
        idle += dt;
        float pace = Math.min(1, player.speed() / 2.4f);
        // Walking swings the coil in time with the feet; standing still leaves a lazy idle sway.
        sweepPhase += dt * FastMath.interpolateLinear(pace, 1.25f, 3.5f);
        float swing = FastMath.sin(sweepPhase) * FastMath.interpolateLinear(pace, 0.20f, 0.66f) * (1 - pinpointBlend);

        Vector3f goal = restPoint(swing);
        // Critically damped follow: the coil trails the body a little, which gives it weight.
        float stiffness = FastMath.interpolateLinear(pinpointBlend, 12, 20);
        float x = 2 * stiffness * dt;
        Vector3f accel = goal.subtract(coil).multLocal(stiffness * stiffness).subtractLocal(coilVelocity.mult(2 * stiffness));
        coilVelocity.addLocal(accel.multLocal(dt / (1 + x)));
        coil.addLocal(coilVelocity.x * dt, 0, coilVelocity.z * dt);

        float hover = 0.060f + 0.010f * FastMath.sin(idle * 2.1f) - 0.018f * pinpointBlend;
        coil.y = Math.max(world.ground().height(coil.x, coil.z), Valley.WATER_LEVEL - 0.03f) + hover;

        Vector3f slope = world.ground().normal(coil.x, coil.z);
        Vector3f eye = getApplication().getCamera().getLocation();
        Vector3f hand = eye.add(player.forward().multLocal(0.36f)).addLocal(player.right().multLocal(0.27f + swing * 0.10f))
                .addLocal(0, -0.52f, 0);
        Vector3f shownCoil = coil.add(player.right().multLocal(0.9f * stowBlend)).addLocal(player.forward().multLocal(-0.7f * stowBlend));
        shownCoil.y = Math.max(shownCoil.y, world.ground().height(shownCoil.x, shownCoil.z) + hover);
        rig.pose(hand, shownCoil, slope, player.yaw() + swing * -0.35f);
        world.setCoilPosition(shownCoil);
    }

    /** Where the coil wants to be. Looking down draws it in, so it sits under the crosshair. */
    private Vector3f restPoint(float swing) {
        float look = Math.max(0.05f, -player.pitch());
        float ahead = FastMath.clamp(1.62f / FastMath.tan(Math.min(look, 1.4f)), 0.95f, 2.70f);
        Vector3f p = player.feet().add(player.forward().multLocal(ahead - 0.22f * Math.abs(swing)))
                .addLocal(player.right().multLocal(swing));
        p.y = 0;
        return p;
    }

    // --- signal ------------------------------------------------------------------------

    private void listen(boolean pinpoint) {
        strength = 0;
        if (stowed || !mode.isPlaying()) {
            return;
        }
        float reach = pinpoint ? PINPOINT_REACH : SWEEP_REACH;
        BuriedArtefact loudest = null;
        for (BuriedArtefact b : session.burials().all()) {
            if (b.isRecovered()) {
                continue;
            }
            float d = distance(b);
            if (d > reach) {
                continue;
            }
            float near = 1 - d / reach;
            float s = near * near * (3 - 2 * near) * (1 - 0.95f * b.depth);
            if (pinpoint) {
                s = (float) Math.pow(s, 1.25);
            }
            if (s > strength) {
                strength = s;
                loudest = b;
            }
        }
        if (loudest != null && strength > 0.12f) {
            target = loudest;
            heard = loudest.definition.material();
            targetAge = 0;
        }
    }

    private float distance(BuriedArtefact b) {
        float dx = b.x - coil.x;
        float dz = b.z - coil.z;
        return FastMath.sqrt(dx * dx + dz * dz);
    }

    private void speak(boolean pinpoint, float dt) {
        audio.hum(pinpoint && strength > 0.02f ? Math.max(0.05f, strength) : 0, dt);
        nextPing -= dt;
        if (!pinpoint && strength > 0.10f && nextPing <= 0) {
            audio.ping(target != null ? target.definition.material() : MaterialClass.IRON, strength);
            nextPing = FastMath.interpolateLinear(strength, 0.40f, 0.13f);
        }
    }

    private void readout(boolean pinpoint, float dt) {
        targetAge += dt;
        // Quick to rise, slow to fall, so a passing sweep leaves a readable trace.
        shownStrength = strength > shownStrength
                ? approach(shownStrength, strength, 26, dt) : approach(shownStrength, strength, 2.6f, dt);
        nextReading -= dt;
        if (strength > 0.12f && target != null) {
            readingHold = 1.3f;
            if (nextReading <= 0) {
                float doubt = (1 - strength) * (pinpoint ? 5 : 11);
                vdi = Math.round(FastMath.clamp(target.definition.vdi() + (FastMath.nextRandomFloat() - 0.5f) * 2 * doubt, 1, 99));
                nextReading = 0.11f;
            }
        } else {
            readingHold -= dt;
        }
        ColorRGBA glow = hasReading() ? Tint.linear(heard.accent) : Tint.linear(0xE8C98A);
        rig.setDial(glow, hasReading() ? 0.45f + 0.9f * shownStrength : 0.22f);
    }

    private static float approach(float from, float to, float rate, float dt) {
        return from + (to - from) * (1 - FastMath.exp(-rate * dt));
    }

    // --- what the HUD and the spade need to know ---------------------------------------

    public boolean isPinpointing() {
        return !pinpointHeld.isEmpty() && mode.isPlaying() && !stowed;
    }

    public boolean hasReading() {
        return readingHold > 0 && heard != null;
    }

    public int vdi() {
        return vdi;
    }

    /** Material family suggested by the current reading; only meaningful with a reading. */
    public MaterialClass heard() {
        return heard;
    }

    public float signal() {
        return shownStrength;
    }

    /** Estimated depth in cm: rough while sweeping, honest when pinpointing. */
    public int depthCm() {
        if (target == null) {
            return 0;
        }
        float cm = target.depth * 100;
        return isPinpointing() ? Math.round(cm) : Math.max(5, Math.round(cm / 5) * 5);
    }

    /** The find a spade would hit right now, or null. Forgives the coil having just swung past. */
    public BuriedArtefact diggable() {
        if (target == null || target.isRecovered() || stowed || targetAge > 0.8f) {
            return null;
        }
        return distance(target) < DIG_REACH + 0.35f ? target : null;
    }

    /** True when the coil is held dead centre in pinpoint mode: earns a small, neat hole. */
    public boolean isCentred(BuriedArtefact b) {
        return isPinpointing() && distance(b) < 0.24f;
    }

    /** Swings the machine aside while both hands are on the spade. */
    void setStowed(boolean stowed) {
        this.stowed = stowed;
        if (stowed) {
            readingHold = 0;
        }
    }

    @Override
    protected void cleanup(Application app) {
        rig.node.removeFromParent();
        app.getInputManager().removeListener(this);
    }

    @Override
    protected void onEnable() {
    }

    @Override
    protected void onDisable() {
    }
}
