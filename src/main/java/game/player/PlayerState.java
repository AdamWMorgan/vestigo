package game.player;

import com.jme3.app.Application;
import com.jme3.app.state.BaseAppState;
import com.jme3.input.InputManager;
import com.jme3.input.KeyInput;
import com.jme3.input.MouseInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.AnalogListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.input.controls.MouseAxisTrigger;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import game.ModeState;
import game.audio.AudioState;
import game.world.Heightfield;
import game.world.Valley;
import game.world.WorldState;

import java.util.HashSet;
import java.util.Set;

/** First-person stroll: smooth walking, slope following, wading and gentle head movement. */
public final class PlayerState extends BaseAppState implements ActionListener, AnalogListener {
    private static final float EYE = 1.66f;
    private static final float WALK = 3.3f;
    private static final float STRIDE = 5.4f;
    private static final float LOOK_SPEED = 1.7f;
    private static final String[] KEYS = {"walk.forward", "walk.back", "walk.left", "walk.right", "walk.brisk"};
    private static final String[] LOOK = {"look.left", "look.right", "look.up", "look.down"};

    private final Vector3f feet = new Vector3f();
    private final Vector3f velocity = new Vector3f();
    private final Set<String> held = new HashSet<>();
    private Camera camera;
    private Heightfield ground;
    private WorldState world;
    private AudioState audio;
    private float yaw;
    private float pitch;
    private float eyeHeight;
    private float stride;
    private float bob;
    private float speedFactor = 1;
    private float crouch;
    private boolean rooted;
    private boolean hasMoved;

    @Override
    protected void initialize(Application app) {
        camera = app.getCamera();
        camera.setFrustumPerspective(64, camera.getWidth() / (float) camera.getHeight(), 0.07f, 1500);
        world = getState(WorldState.class);
        audio = getState(AudioState.class);
        ground = world.ground();
        place(Valley.START.x, Valley.START.y, 0, -0.27f);

        InputManager in = app.getInputManager();
        in.addMapping(KEYS[0], new KeyTrigger(KeyInput.KEY_W), new KeyTrigger(KeyInput.KEY_UP));
        in.addMapping(KEYS[1], new KeyTrigger(KeyInput.KEY_S), new KeyTrigger(KeyInput.KEY_DOWN));
        in.addMapping(KEYS[2], new KeyTrigger(KeyInput.KEY_A), new KeyTrigger(KeyInput.KEY_LEFT));
        in.addMapping(KEYS[3], new KeyTrigger(KeyInput.KEY_D), new KeyTrigger(KeyInput.KEY_RIGHT));
        in.addMapping(KEYS[4], new KeyTrigger(KeyInput.KEY_LSHIFT), new KeyTrigger(KeyInput.KEY_RSHIFT));
        in.addMapping(LOOK[0], new MouseAxisTrigger(MouseInput.AXIS_X, true));
        in.addMapping(LOOK[1], new MouseAxisTrigger(MouseInput.AXIS_X, false));
        in.addMapping(LOOK[2], new MouseAxisTrigger(MouseInput.AXIS_Y, false));
        in.addMapping(LOOK[3], new MouseAxisTrigger(MouseInput.AXIS_Y, true));
        in.addListener(this, KEYS);
        in.addListener(this, LOOK);
        applyCamera();
    }

    @Override
    public void onAction(String name, boolean pressed, float tpf) {
        if (pressed) {
            held.add(name);
        } else {
            held.remove(name);
        }
    }

    @Override
    public void onAnalog(String name, float value, float tpf) {
        if (!getState(ModeState.class).isPlaying()) {
            return;
        }
        float turn = value * LOOK_SPEED;
        switch (name) {
            case "look.left" -> yaw += turn;
            case "look.right" -> yaw -= turn;
            case "look.up" -> pitch = Math.min(pitch + turn, 1.35f);
            case "look.down" -> pitch = Math.max(pitch - turn, -1.42f);
            default -> {
            }
        }
    }

    @Override
    public void update(float tpf) {
        float dt = Math.min(tpf, 0.05f);
        boolean active = getState(ModeState.class).isPlaying() && !rooted;

        Vector3f wish = new Vector3f();
        if (active) {
            float f = axis("walk.forward", "walk.back");
            float s = axis("walk.right", "walk.left");
            wish.addLocal(forward().multLocal(f)).addLocal(right().multLocal(s));
            if (wish.lengthSquared() > 0) {
                hasMoved = true;
                wish.normalizeLocal();
            }
        }
        float depth = Valley.WATER_LEVEL - feet.y;
        float wading = depth > 0.04f ? FastMath.clamp(1 - depth * 0.95f, 0.42f, 0.9f) : 1;
        wish.multLocal((held.contains("walk.brisk") ? STRIDE : WALK) * speedFactor * wading);
        velocity.interpolateLocal(wish, 1 - FastMath.exp(-9 * dt));
        if (velocity.lengthSquared() < 1e-4f) {
            velocity.zero();
        }

        feet.addLocal(velocity.x * dt, 0, velocity.z * dt);
        world.obstacles().resolve(feet, 0.34f);
        feet.x = FastMath.clamp(feet.x, -86, 85.5f);
        feet.z = FastMath.clamp(feet.z, -84.5f, world.valley().southLimit(feet.x) - 0.2f);
        feet.y = ground.height(feet.x, feet.z);

        float speed = speed();
        float before = stride;
        stride += speed * dt / 0.78f;
        if ((int) stride != (int) before && speed > 0.6f) {
            audio.step(feet.y < Valley.WATER_LEVEL - 0.02f);
        }
        bob = FastMath.interpolateLinear(1 - FastMath.exp(-8 * dt), bob, Math.min(1, speed / WALK));
        crouch = FastMath.interpolateLinear(1 - FastMath.exp(-5 * dt), crouch, rooted ? 0.34f : 0);
        eyeHeight = FastMath.interpolateLinear(1 - FastMath.exp(-13 * dt), eyeHeight, feet.y + EYE);
        applyCamera();
    }

    private void applyCamera() {
        // Each stride is one footfall, so the bob dips on every step and rolls once per pair.
        float rise = FastMath.abs(FastMath.sin(stride * FastMath.PI)) * 0.045f * bob;
        float roll = FastMath.sin(stride * FastMath.PI) * 0.016f * bob;
        Vector3f side = right().multLocal(roll);
        camera.setLocation(new Vector3f(feet.x + side.x, eyeHeight + rise - 0.02f * bob - crouch, feet.z + side.z));
        camera.setRotation(new Quaternion().fromAngleAxis(yaw + FastMath.PI, Vector3f.UNIT_Y)
                .mult(new Quaternion().fromAngleAxis(-pitch, Vector3f.UNIT_X)));
    }

    private float axis(String plus, String minus) {
        return (held.contains(plus) ? 1 : 0) - (held.contains(minus) ? 1 : 0);
    }

    /** Level heading; yaw 0 looks north (-z). */
    public Vector3f forward() {
        return new Vector3f(-FastMath.sin(yaw), 0, -FastMath.cos(yaw));
    }

    public Vector3f right() {
        return new Vector3f(FastMath.cos(yaw), 0, -FastMath.sin(yaw));
    }

    public Vector3f feet() {
        return feet;
    }

    public float yaw() {
        return yaw;
    }

    public float pitch() {
        return pitch;
    }

    /** Strides taken so far; the detector swings in time with the walk. */
    public float stride() {
        return stride;
    }

    public float speed() {
        return FastMath.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
    }

    public boolean hasMoved() {
        return hasMoved;
    }

    /** Kneeling to dig: no walking, lower eyes. */
    public void setRooted(boolean rooted) {
        this.rooted = rooted;
    }

    public void setSpeedFactor(float factor) {
        this.speedFactor = factor;
    }

    /** Turns to look at a point in the world, gently. */
    public void glanceAt(Vector3f target, float amount) {
        Vector3f d = target.subtract(camera.getLocation());
        float flat = FastMath.sqrt(d.x * d.x + d.z * d.z);
        float wantYaw = FastMath.atan2(-d.x, -d.z);
        float turn = FastMath.normalize(wantYaw - yaw, -FastMath.PI, FastMath.PI);
        yaw += turn * amount;
        pitch += (FastMath.atan2(d.y, flat) - pitch) * amount;
    }

    /** Puts the player somewhere at once. */
    public void place(float x, float z, float yaw, float pitch) {
        feet.set(x, ground.height(x, z), z);
        eyeHeight = feet.y + EYE;
        velocity.zero();
        this.yaw = yaw;
        this.pitch = pitch;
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
