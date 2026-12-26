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
import com.jme3.scene.Spatial;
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
    private static final float RIM_CLEARANCE = 0.034f; // the hoop's own thickness plus a finger's breadth
    private static final float RING_FAINT = 0.10f;
    private static final float RING_BRIGHT = 0.95f;
    private static final ColorRGBA RUST_RING = Tint.linear(0xB26B4C);
    private static final ColorRGBA BRASS_RING = Tint.linear(0xE8A53C);
    private static final ColorRGBA GOLD_RING = Tint.linear(0xFAEDB8);
    private static final float PINPOINT_REACH = 0.85f;
    private static final float DIG_REACH = 0.95f;
    private static final ColorRGBA QUIET_RING = Tint.linear(0xD8C7A0);

    private final Set<String> pinpointHeld = new HashSet<>();
    private final Vector3f coil = new Vector3f();
    private final Vector3f coilVelocity = new Vector3f();
    private final Vector3f slope = new Vector3f(0, 1, 0);
    private final ColorRGBA ringTint = QUIET_RING.clone();
    private final Vector3f shown = new Vector3f();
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
    /** What a spade could reach: judged by the detector as it came, whatever has been fitted since. */
    private BuriedArtefact inReach;
    private float inReachAge = 99;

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
        session.onSeason(this::forget);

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
        rig.fit(session.kit());
        player.setSpeedFactor(pinpoint ? 0.38f : 1);
        pinpointBlend = approach(pinpointBlend, pinpoint ? 1 : 0, 9, dt);
        stowBlend = approach(stowBlend, stowed ? 1 : 0, 7, dt);

        if (mode.isPlaying()) {
            swing(dt);
        }
        listen(pinpoint);
        speak(pinpoint, dt);
        readout(pinpoint, dt);
        glow(dt);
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

        Vector3f eye = getApplication().getCamera().getLocation();
        Vector3f hand = eye.add(player.forward().multLocal(0.36f)).addLocal(player.right().multLocal(0.27f + swing * 0.10f))
                .addLocal(0, -0.52f, 0);
        Vector3f shownCoil = coil.add(player.right().multLocal(0.9f * stowBlend)).addLocal(player.forward().multLocal(-0.7f * stowBlend));
        settle(shownCoil, 0.060f + 0.010f * FastMath.sin(idle * 2.1f) - 0.018f * pinpointBlend, dt);
        coil.y = shownCoil.y;
        rig.pose(hand, shownCoil, slope, player.yaw() + swing * -0.35f);
        world.setCoilPosition(shownCoil);
        shown.set(shownCoil);
    }

    /** Lays the coil along the ground it covers, just high enough that no part of its rim digs in. */
    private void settle(Vector3f at, float hover, float dt) {
        float r = rig.coilRadius() * 1.2f;
        Vector3f lie = new Vector3f(surface(at.x - r, at.z) - surface(at.x + r, at.z), 2 * r,
                surface(at.x, at.z - r) - surface(at.x, at.z + r)).normalizeLocal();
        slope.interpolateLocal(lie, 1 - FastMath.exp(-16 * dt)).normalizeLocal(); // a wrist, not a servo
        float y = surface(at.x, at.z) + hover;
        for (int i = 0; i < 12; i++) {
            float dx = r * FastMath.cos(FastMath.TWO_PI * i / 12);
            float dz = r * FastMath.sin(FastMath.TWO_PI * i / 12);
            float rimBelowCentre = (slope.x * dx + slope.z * dz) / slope.y;
            y = Math.max(y, surface(at.x + dx, at.z + dz) + rimBelowCentre + RIM_CLEARANCE);
        }
        at.y = y;
    }

    /** Ground, or the skin of the water where there is any. */
    private float surface(float x, float z) {
        return Math.max(world.ground().height(x, z), Valley.WATER_LEVEL - 0.03f);
    }

    /** The ring on the ground: barely there while strolling, warming in the metal's own colour. */
    private void glow(float dt) {
        ColorRGBA wanted = QUIET_RING;
        if (hasReading()) {
            wanted = switch (heard.voice) {
                case LOW -> RUST_RING;
                case MID -> BRASS_RING;
                case HIGH -> GOLD_RING;
            };
        }
        ringTint.interpolateLocal(wanted, 1 - FastMath.exp(-7 * dt));
        float intensity = (RING_FAINT + (RING_BRIGHT - RING_FAINT) * shownStrength) * (1 - stowBlend);
        float ring = rig.coilRadius() * 1.76f - (0.05f + 0.03f * session.kit().fitted(Kit.Part.POINTER)) * pinpointBlend;
        world.coilGlow().set(shown.x, shown.z, ring, intensity, ringTint);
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
        Kit kit = session.kit();
        float reach = pinpoint ? PINPOINT_REACH : kit.sweepReach();
        float plainReach = pinpoint ? PINPOINT_REACH : Kit.plainSweepReach();
        float plainStrength = 0;
        BuriedArtefact plainLoudest = null;
        BuriedArtefact loudest = null;
        for (BuriedArtefact b : session.burials().all()) {
            if (b.isRecovered()) {
                continue;
            }
            float d = distance(b);
            if (d > reach || session.trenches().claims(b.x, b.z)) { // a trowel's business now
                continue;
            }
            float plain = signal(b, d, plainReach, pinpoint, Kit.plainFocus());
            if (plain > plainStrength) {
                plainStrength = plain;
                plainLoudest = b;
            }
            float s = signal(b, d, reach, pinpoint, kit.focus());
            if (s > strength) {
                strength = s;
                loudest = b;
            }
        }
        if (plainLoudest != null) { // what can be dug is what gets heard
            loudest = plainLoudest;
            strength = signal(loudest, distance(loudest), reach, pinpoint, kit.focus());
            if (plainStrength > 0.12f) {
                inReach = plainLoudest;
                inReachAge = 0;
            }
        }
        if (loudest != null && strength > 0.12f) {
            target = loudest;
            heard = loudest.definition.material();
            targetAge = 0;
        }
    }

    /** 0..1 by distance and depth. A sharper focus falls away faster around the centre, but is no quieter there. */
    private static float signal(BuriedArtefact b, float d, float reach, boolean pinpoint, float focus) {
        float near = Math.max(0, 1 - d / reach);
        float shape = near * near * (3 - 2 * near);
        float soil = 1 - 0.95f * b.depth;
        return pinpoint ? (float) (Math.pow(shape, focus) * Math.pow(soil, Kit.plainFocus())) : shape * soil;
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
        inReachAge += dt;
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

    /** Estimated depth in cm: rough while sweeping, less so with a finer pinpointer, and honest when pinpointing. */
    public int depthCm() {
        if (target == null) {
            return 0;
        }
        float cm = target.depth * 100;
        int step = isPinpointing() ? 1 : session.kit().depthStep();
        return Math.max(step, Math.round(cm / step) * step);
    }

    /** The find a spade would hit right now, or null. Forgives the coil having just swung past. */
    public BuriedArtefact diggable() {
        if (inReach == null || inReach.isRecovered() || stowed || inReachAge > 0.8f || session.trenches().claims(inReach.x, inReach.z)) {
            return null;
        }
        return distance(inReach) < DIG_REACH + 0.35f ? inReach : null;
    }

    /** True when the coil is held dead centre in pinpoint mode: earns a small, neat hole. */
    public boolean isCentred(BuriedArtefact b) {
        return isPinpointing() && distance(b) < 0.24f;
    }

    /** New ground: nothing it heard before is there any more. */
    private void forget() {
        target = null;
        inReach = null;
        inReachAge = 99;
        heard = null;
        targetAge = 99;
        readingHold = 0;
        strength = 0;
        shownStrength = 0;
    }

    /** Leaves the machine out of view altogether, e.g. while sitting at the bench. */
    public void setOutOfSight(boolean hidden) {
        rig.node.setCullHint(hidden ? Spatial.CullHint.Always : Spatial.CullHint.Inherit);
    }

    /** Swings the machine aside while both hands are busy. */
    public void setStowed(boolean stowed) {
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
