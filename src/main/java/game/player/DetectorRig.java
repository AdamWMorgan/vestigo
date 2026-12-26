package game.player;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import game.world.Materials;
import game.world.MeshBuilder;
import game.world.Shapes;
import game.world.Tint;

import java.util.ArrayList;
import java.util.List;

/** The machine itself: cream coil, brass trim, telescopic shaft and a little glowing dial. */
final class DetectorRig {
    private static final Tint NONE = Tint.hex(0xFFFFFF);

    final Node node = new Node("Detector");
    private final Node coil = new Node("Coil");
    private final Node upper = new Node("Upper shaft");
    private final Geometry lower;
    private final Node gauge = new Node("Depth gauge");
    private final Material dial;
    private final Material cream;
    private final Material green;
    private final Material brass;
    private final Material dark;
    private float coilRadius;
    private int coilStep = -1;
    private int pointerStep = -1;

    DetectorRig(AssetManager am) {
        cream = Materials.pbr(am, Tint.linear(0xD3C4A0), 0, 0.50f);
        green = Materials.pbr(am, Tint.linear(0x34503F), 0, 0.38f);
        brass = Materials.pbr(am, Tint.linear(0xD1A24C), 1, 0.27f);
        dark = Materials.pbr(am, Tint.linear(0x35291F), 0, 0.62f);
        dial = Materials.pbr(am, Tint.linear(0x20180C), 0, 0.30f);

        // Upper assembly lies along +z from the hand towards the coil.
        MeshBuilder tube = new MeshBuilder();
        Shapes.rod(tube, new Vector3f(0, 0, -0.32f), new Vector3f(0, 0, 0.62f), 0.0145f, 0.0145f, 12, NONE);
        part(upper, tube, green);
        MeshBuilder collars = new MeshBuilder();
        for (float z : new float[] {0.60f, 0.30f, 0.045f}) {
            Shapes.rod(collars, new Vector3f(0, 0, z - 0.016f), new Vector3f(0, 0, z + 0.016f), 0.021f, 0.021f, 14, NONE);
        }
        Shapes.rod(collars, new Vector3f(0.047f, 0.052f, 0.17f), new Vector3f(0.060f, 0.052f, 0.17f), 0.013f, 0.012f, 14, NONE);
        part(upper, collars, brass);
        MeshBuilder grip = new MeshBuilder();
        Shapes.tube(grip, List.of(new Vector3f(0, -0.005f, 0), new Vector3f(0, -0.05f, -0.014f), new Vector3f(0, -0.115f, -0.030f)),
                new float[] {0.018f, 0.0205f, 0.017f}, 10, 1, NONE, NONE);
        for (int band = 0; band < 4; band++) { // arm cuff: a strap of four close bands
            List<Vector3f> cuff = new ArrayList<>();
            float[] cuffR = new float[13];
            for (int i = 0; i <= 12; i++) {
                float a = FastMath.PI + FastMath.PI * i / 12;
                cuff.add(new Vector3f(FastMath.cos(a) * 0.050f, 0.060f + FastMath.sin(a) * 0.050f, -0.33f + band * 0.013f));
                cuffR[i] = 0.0075f;
            }
            Shapes.tube(grip, cuff, cuffR, 7, 1, NONE, NONE);
        }
        part(upper, grip, dark);
        MeshBuilder box = new MeshBuilder();
        Shapes.rock(box, new Vector3f(0, 0.047f, 0.17f), new Vector3f(0.040f, 0.026f, 0.062f), Quaternion.IDENTITY, 0.12f, 0, 6, 1, NONE);
        part(upper, box, green);
        MeshBuilder face = new MeshBuilder();
        Shapes.box(face, new Vector3f(0, 0.0765f, 0.172f), new Vector3f(0.027f, 0.0025f, 0.040f), Quaternion.IDENTITY, NONE);
        part(upper, face, dial);

        MeshBuilder rod = new MeshBuilder();
        Shapes.rod(rod, Vector3f.ZERO, Vector3f.UNIT_Z, 0.0105f, 0.0105f, 12, NONE);
        lower = part(node, rod, dark);
        node.attachChild(coil);
        node.attachChild(upper);
        upper.attachChild(gauge);
        node.setShadowMode(RenderQueue.ShadowMode.CastAndReceive);
    }

    float coilRadius() {
        return coilRadius;
    }

    /** Rebuilds the coil and gauge to match what has been bought; does nothing while that stays the same. */
    void fit(Kit kit) {
        int wantedCoil = kit.fitted(Kit.Part.COIL);
        int wantedPointer = kit.fitted(Kit.Part.POINTER);
        if (wantedCoil == coilStep && wantedPointer == pointerStep) {
            return;
        }
        coilStep = wantedCoil;
        pointerStep = wantedPointer;
        coilRadius = kit.coilRadius();
        coil.detachAllChildren();
        gauge.detachAllChildren();
        buildCoil();
        if (pointerStep > 0) {
            buildGauge();
        }
    }

    /** An open double-D hoop, seen mostly from above. Each step is broader; the second adds an inner brass ring. */
    private void buildCoil() {
        float r = coilRadius;
        MeshBuilder hoop = new MeshBuilder();
        ring(hoop, r, r * 1.18f, 0.021f, 0);
        ring(hoop, 0.058f, 0.200f * 0.62f, 0.013f, 0);
        for (int side = -1; side <= 1; side += 2) {
            Shapes.rod(hoop, new Vector3f(side * 0.05f, 0, 0.03f), new Vector3f(side * (r - 0.01f), 0, 0.05f), 0.012f, 0.012f, 8, NONE);
            Shapes.rod(hoop, new Vector3f(side * 0.05f, 0, -0.03f), new Vector3f(side * (r - 0.01f), 0, -0.05f), 0.012f, 0.012f, 8, NONE);
        }
        part(coil, hoop, cream);
        MeshBuilder trim = new MeshBuilder();
        ring(trim, r, r * 1.18f, 0.0075f, 0.0185f);
        Shapes.rod(trim, new Vector3f(-0.04f, 0.045f, 0), new Vector3f(0.04f, 0.045f, 0), 0.013f, 0.013f, 10, NONE);
        if (coilStep > 1) {
            ring(trim, r * 0.74f, r * 0.74f * 1.18f, 0.0095f, 0.008f);
        }
        if (pointerStep > 1) { // sights: four brass points towards the middle
            for (int side = -1; side <= 1; side += 2) {
                Shapes.rod(trim, new Vector3f(side * r, 0.022f, 0), new Vector3f(side * 0.066f, 0.022f, 0), 0.009f, 0.004f, 8, NONE);
                Shapes.rod(trim, new Vector3f(0, 0.022f, side * r * 1.18f), new Vector3f(0, 0.022f, side * 0.10f), 0.009f, 0.004f, 8, NONE);
            }
        }
        part(coil, trim, brass);
        MeshBuilder ears = new MeshBuilder();
        Shapes.box(ears, new Vector3f(-0.028f, 0.028f, 0), new Vector3f(0.006f, 0.028f, 0.020f), Quaternion.IDENTITY, NONE);
        Shapes.box(ears, new Vector3f(0.028f, 0.028f, 0), new Vector3f(0.006f, 0.028f, 0.020f), Quaternion.IDENTITY, NONE);
        Shapes.box(ears, new Vector3f(0, 0.004f, 0), new Vector3f(0.040f, 0.006f, 0.085f), Quaternion.IDENTITY, NONE);
        part(coil, ears, green);
        coil.setShadowMode(RenderQueue.ShadowMode.CastAndReceive);
    }

    /** A little brass depth gauge on the shaft, tipped back towards the eye. The second step is larger. */
    private void buildGauge() {
        float r = pointerStep > 1 ? 0.034f : 0.026f;
        Vector3f at = new Vector3f(0, 0.046f, 0.38f);
        Vector3f facing = new Vector3f(0, 0.80f, -0.60f);
        MeshBuilder bezel = new MeshBuilder();
        Shapes.rod(bezel, new Vector3f(0, 0.010f, 0.38f), at, 0.008f, 0.008f, 8, NONE);
        Shapes.rod(bezel, at.subtract(facing.mult(0.007f)), at.add(facing.mult(0.007f)), r, r, 20, NONE);
        part(gauge, bezel, brass);
        MeshBuilder face = new MeshBuilder();
        Shapes.rod(face, at, at.add(facing.mult(0.0085f)), r * 0.80f, r * 0.80f, 20, NONE);
        part(gauge, face, cream);
        MeshBuilder needle = new MeshBuilder();
        Vector3f lifted = at.add(facing.mult(0.0095f));
        Vector3f up = new Vector3f(0.45f, 0.54f, 0.72f).normalizeLocal();
        Shapes.rod(needle, lifted, lifted.add(up.mult(r * 0.66f)), 0.0026f, 0.0012f, 6, NONE);
        part(gauge, needle, dark);
        gauge.setShadowMode(RenderQueue.ShadowMode.CastAndReceive);
    }

    private static void ring(MeshBuilder mb, float rx, float rz, float r, float y) {
        List<Vector3f> path = new ArrayList<>();
        float[] radii = new float[41];
        for (int i = 0; i <= 40; i++) {
            float a = FastMath.TWO_PI * i / 40;
            path.add(new Vector3f(FastMath.cos(a) * rx, y, FastMath.sin(a) * rz));
            radii[i] = r;
        }
        Shapes.tube(mb, path, radii, 10, 1, NONE, NONE);
    }

    private static Geometry part(Node parent, MeshBuilder mb, Material m) {
        Geometry g = new Geometry("Part", mb.build());
        g.setMaterial(m);
        parent.attachChild(g);
        return g;
    }

    /** Spans the machine from the hand to a coil lying flat on the slope. */
    void pose(Vector3f hand, Vector3f coilAt, Vector3f slope, float yaw) {
        Quaternion heading = Shapes.yaw(yaw);
        Vector3f ahead = heading.mult(new Vector3f(0, 0, -1));
        Vector3f flat = ahead.subtract(slope.mult(ahead.dot(slope))).normalizeLocal();
        coil.setLocalTranslation(coilAt);
        coil.setLocalRotation(new Quaternion().fromAxes(slope.cross(flat), slope, flat));

        Vector3f joint = coilAt.add(slope.mult(0.045f));
        Vector3f reach = joint.subtract(hand);
        Quaternion along = new Quaternion();
        along.lookAt(reach, Vector3f.UNIT_Y);
        upper.setLocalTranslation(hand);
        upper.setLocalRotation(along);
        lower.setLocalTranslation(hand);
        lower.setLocalRotation(along);
        lower.setLocalScale(1, 1, reach.length());
    }

    /** The dial glows in the colour of whatever is under the coil. */
    void setDial(ColorRGBA colour, float brightness) {
        dial.setColor("Emissive", new ColorRGBA(colour.r * brightness, colour.g * brightness, colour.b * brightness, 1));
    }
}
