package game.past;

import com.jme3.material.MatParamOverride;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.math.Vector4f;
import com.jme3.renderer.Camera;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import game.artefact.AssetRegistry;
import game.world.Heightfield;

import java.util.List;
import java.util.Random;

/** Somebody at the edge of sight, standing still. Look straight at them, or walk closer, and there is nobody. */
final class Glimpse {
    // --- tuning ------------------------------------------------------------------------------
    /** Seconds of looking before anyone might be there, and between one and the next. */
    private static final float SOONEST = 9;
    private static final float LONGEST = 38;
    /** Metres. */
    private static final float TOO_NEAR = 11;
    private static final float TOO_FAR = 34;
    /** Degrees from where the player is looking: they appear beyond the first and are gone within the second. */
    private static final float EDGE = 27;
    private static final float NOTICED = 15;
    private static final float FAINT = 0.60f;

    private final Spatial figure;
    private final Vector4f ghost = new Vector4f(-9, 10, 0, 0);
    private final Random dice = new Random();
    private final Heightfield ground;
    private float wait = SOONEST;
    private float there;
    private boolean leaving = true;

    Glimpse(AssetRegistry registry, Piece piece, Heightfield ground, Node past) {
        this.ground = ground;
        figure = registry.piece(piece);
        figure.addMatParamOverride(new MatParamOverride(com.jme3.shader.VarType.Vector4, "Ghost", ghost));
        figure.setShadowMode(com.jme3.renderer.queue.RenderQueue.ShadowMode.Off);
        figure.setCullHint(Spatial.CullHint.Always);
        past.attachChild(figure);
    }

    /** @param open whether the past shows fully just now */
    void update(float tpf, boolean open, Camera eye, Vision vision) {
        if (there > 0 || !leaving) {
            float angle = angle(eye, figure.getLocalTranslation());
            float away = flat(eye.getLocation(), figure.getLocalTranslation());
            if (!open || angle < NOTICED || angle > 62 || away < TOO_NEAR || away > TOO_FAR + 8) {
                leaving = true;
            }
            there = FastMath.clamp(there + (leaving ? -tpf / 0.45f : tpf / 2.6f), 0, 1);
            ghost.z = FAINT * there;
            figure.setCullHint(there > 0 ? Spatial.CullHint.Inherit : Spatial.CullHint.Always);
            return;
        }
        if (!open || vision.haunts().isEmpty()) {
            return;
        }
        wait -= tpf;
        if (wait <= 0) {
            wait = 0.8f; // if nowhere will do, look again shortly
            Vector3f spot = spot(eye, vision);
            if (spot != null) {
                figure.setLocalTranslation(spot);
                figure.setLocalRotation(new Quaternion().fromAngleAxis(dice.nextFloat() * FastMath.TWO_PI, Vector3f.UNIT_Y));
                leaving = false;
                wait = SOONEST + (LONGEST - SOONEST) * dice.nextFloat();
            }
        }
    }

    /** Beside something that has been uncovered, and never anywhere else: they must not lead anyone to what is still hidden. */
    private Vector3f spot(Camera eye, Vision vision) {
        List<Vector3f> haunts = vision.haunts();
        for (int i = 0; i < 60; i++) {
            Vector3f by = haunts.get(dice.nextInt(haunts.size()));
            float a = dice.nextFloat() * FastMath.TWO_PI;
            float r = 1.2f + 3 * dice.nextFloat();
            Vector3f p = by.add(FastMath.cos(a) * r, 0, FastMath.sin(a) * r);
            p.y = ground.height(p.x, p.z) - 0.02f;
            float angle = angle(eye, p);
            float away = flat(eye.getLocation(), p);
            if (vision.isDry(p.x, p.z) && angle > EDGE && angle < 41 && away > TOO_NEAR + 3 && away < TOO_FAR && vision.canSee(eye.getLocation(), p)) {
                return p;
            }
        }
        return null;
    }

    private static float flat(Vector3f a, Vector3f b) {
        return FastMath.sqrt(FastMath.sqr(a.x - b.x) + FastMath.sqr(a.z - b.z));
    }

    /** Degrees to one side of where the player is looking. */
    private static float angle(Camera eye, Vector3f p) {
        Vector3f look = eye.getDirection().setY(0).normalizeLocal();
        Vector3f to = p.subtract(eye.getLocation()).setY(0).normalizeLocal();
        return FastMath.acos(FastMath.clamp(look.dot(to), -1, 1)) * FastMath.RAD_TO_DEG;
    }

    boolean isThere() {
        return there > 0;
    }
}
