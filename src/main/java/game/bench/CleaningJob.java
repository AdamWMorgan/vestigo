package game.bench;

import com.jme3.bounding.BoundingBox;
import com.jme3.collision.CollisionResult;
import com.jme3.collision.CollisionResults;
import com.jme3.math.FastMath;
import com.jme3.math.Matrix4f;
import com.jme3.math.Quaternion;
import com.jme3.math.Ray;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import game.artefact.CrustedModel;
import game.artefact.FindLog;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** One find on (or set aside from) the mat, with whatever progress has been made on it. */
final class CleaningJob {
    /** Longest side of anything on the mat, in metres: small things are looked at closely. */
    static final float SIZE = 0.30f;
    /**
     * Face up, leaning towards the person at the bench. Far enough that the low sun misses the face
     * and the lantern lights it: at a lesser lean the sun rakes across and streaks it with shadow.
     */
    static final Quaternion PRESENTED = new Quaternion().fromAngleAxis(-FastMath.HALF_PI + 0.44f, Vector3f.UNIT_X);

    /** Where the brush meets the find, in the find's unit space. */
    record Contact(Vector3f point, Vector3f normal) {
    }

    final FindLog.Entry entry;
    final CrustedModel model;
    final DirtMask mask;
    final Quaternion pose = PRESENTED.clone();
    private float cleaned;
    private boolean finished;

    CleaningJob(FindLog.Entry entry, CrustedModel model) {
        this.entry = entry;
        this.model = model;
        this.mask = new DirtMask(model.coat().getMesh());
        model.coat().getMaterial().setTexture("Mask", mask.texture());
        model.coat().getMaterial().setFloat("MaskSpan", DirtMask.SPAN);
        model.node().setLocalScale(SIZE);
    }

    Node node() {
        return model.node();
    }

    /** First thing a world-space ray touches, or null. */
    Contact touch(Ray world) {
        Vector3f from = node().worldToLocal(world.getOrigin(), null);
        Vector3f to = node().worldToLocal(world.getOrigin().add(world.getDirection()), null);
        CollisionResults hits = new CollisionResults();
        model.coat().getMesh().collideWith(new Ray(from, to.subtractLocal(from).normalizeLocal()), Matrix4f.IDENTITY,
                (BoundingBox) model.coat().getMesh().getBound(), hits);
        CollisionResult hit = hits.getClosestCollision();
        return hit == null ? null : new Contact(hit.getContactPoint(), hit.getContactNormal());
    }

    /** @return share of the surface this dab laid bare */
    float brush(Contact c, float radius, float strength) {
        mask.brush(c.point, c.normal, radius, strength);
        float before = cleaned;
        cleaned = mask.cleaned();
        return cleaned - before;
    }

    /** Clods whose footing has been brushed away; they are no longer part of the model. */
    List<Geometry> looseClods() {
        List<Geometry> loose = new ArrayList<>();
        for (Iterator<Geometry> it = model.clods().iterator(); it.hasNext(); ) {
            Geometry clod = it.next();
            if (!mask.isDirty(clod.getLocalTranslation())) {
                it.remove();
                clod.removeFromParent();
                loose.add(clod);
            }
        }
        return loose;
    }

    float cleaned() {
        return finished ? 1 : cleaned;
    }

    boolean isFinished() {
        return finished;
    }

    void finish() {
        finished = true;
    }

    /** How far the centre must sit above the mat for the lowest point to rest on it. */
    float restingHeight() {
        float lowest = 0;
        Vector3f p = new Vector3f();
        for (Vector3f s : mask.skin()) {
            lowest = Math.min(lowest, pose.mult(s, p).y);
        }
        return -lowest * SIZE;
    }
}
