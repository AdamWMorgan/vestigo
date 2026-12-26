package game.artefact;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import game.world.Materials;
import game.world.MeshBuilder;
import game.world.Shapes;
import game.world.Tint;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Stylised stand-ins for artefacts that have no real model yet. Units are arbitrary because
 * {@link ModelFitter} normalises size. Flat things lie facing +z so they present well.
 */
final class ProceduralModels {
    private static final Tint NONE = Tint.hex(0xFFFFFF);
    private static final Quaternion UPRIGHT = Quaternion.IDENTITY;

    private final AssetManager assets;

    ProceduralModels(AssetManager assets) {
        this.assets = assets;
    }

    Spatial build(String key, Surface surface) {
        MeshBuilder main = new MeshBuilder();
        MeshBuilder accent = new MeshBuilder();
        Material accentLook = null;
        Surface accentSurface = Surface.INERT;
        float tilt = 0;
        switch (key) {
            case "claudius_as", "hadrian_sestertius", "tetricus_radiate", "constantine_follis", "vespasian_coin", "long_cross_penny",
                    "bun_penny" -> coin(main);
            case "bronze_ring" -> { // worn thin at the back, with a plain flat bezel
                List<Vector3f> band = arc(0, 0, 0.44f, 0.42f, FastMath.HALF_PI, FastMath.HALF_PI + FastMath.TWO_PI, 40, false);
                float[] r = new float[41];
                for (int i = 0; i <= 40; i++) {
                    r[i] = 0.058f + 0.034f * FastMath.cos(FastMath.TWO_PI * i / 40);
                }
                Shapes.tube(main, band, r, 12, 1.5f, NONE, NONE);
                Shapes.rock(main, v(0, 0.485f, 0), v(0.21f, 0.055f, 0.165f), UPRIGHT, 0.85f, 0.006f, 7, 3, NONE);
                Shapes.box(main, v(0, 0.533f, 0), v(0.085f, 0.012f, 0.016f), UPRIGHT, NONE);
                Shapes.box(main, v(0, 0.533f, 0), v(0.016f, 0.012f, 0.085f), UPRIGHT, NONE);
            }
            case "ringpull" -> {
                hoop(main, 0, 0, 0.42f, 0.42f, 0.07f);
                Shapes.rock(main, v(0, 0.72f, 0), v(0.17f, 0.36f, 0.03f), UPRIGHT, 0.5f, 0.02f, 4, 1, NONE);
            }
            case "gem_ring" -> {
                hoop(main, 0, 0, 0.5f, 0.5f, 0.075f);
                Shapes.rock(main, v(0, 0.56f, 0), v(0.24f, 0.10f, 0.20f), UPRIGHT, 0.75f, 0, 5, 1, NONE);
                Shapes.rock(accent, v(0, 0.63f, 0), v(0.17f, 0.08f, 0.14f), UPRIGHT, 1, 0, 6, 1, NONE);
                accentLook = Materials.pbr(assets, Tint.linear(0xA32A1C), 0, 0.12f); // carnelian
            }
            case "whorl" -> hoop(main, 0, 0, 0.36f, 0.36f, 0.21f);
            case "ball" -> Shapes.rock(main, Vector3f.ZERO, v(0.5f, 0.48f, 0.5f), UPRIGHT, 1, 0.012f, 8, 5, NONE);
            case "bell" -> {
                Shapes.rock(main, Vector3f.ZERO, v(0.5f, 0.5f, 0.5f), UPRIGHT, 1, 0, 9, 1, NONE);
                Shapes.tube(main, arc(0, 0, 0.515f, 0.515f, 0, FastMath.TWO_PI, 28, true), fill(29, 0.035f), 6, 1, NONE, NONE);
                hoop(main, 0, 0.60f, 0.13f, 0.13f, 0.045f);
                Shapes.box(accent, v(0, -0.36f, 0), v(0.40f, 0.03f, 0.055f), UPRIGHT, NONE);
                Shapes.box(accent, v(0, -0.36f, 0), v(0.055f, 0.03f, 0.40f), UPRIGHT, NONE);
                accentLook = Materials.pbr(assets, Tint.linear(0x1C140C), 0, 1);
            }
            case "thimble" -> {
                Shapes.tube(main, List.of(v(0, -0.5f, 0), v(0, -0.42f, 0), v(0, -0.38f, 0), v(0, 0.2f, 0), v(0, 0.42f, 0), v(0, 0.5f, 0)),
                        new float[] {0.40f, 0.40f, 0.36f, 0.30f, 0.23f, 0.08f}, 22, 1, NONE, NONE);
                for (int row = 0; row < 4; row++) {
                    for (int i = 0; i < 12; i++) {
                        float a = FastMath.TWO_PI * (i + row * 0.5f) / 12;
                        float r = 0.352f - 0.0155f * (row + 1) - 0.012f * row;
                        Shapes.rock(accent, v(FastMath.cos(a) * r, -0.24f + row * 0.13f, FastMath.sin(a) * r),
                                v(0.024f, 0.024f, 0.024f), UPRIGHT, 1, 0, 2, 1, NONE);
                    }
                }
                accentLook = Materials.pbr(assets, Tint.linear(0x4A3316), 0.4f, 0.8f);
            }
            case "hobnail" -> {
                Shapes.rock(main, v(0, 0.22f, 0), v(0.34f, 0.20f, 0.34f), UPRIGHT, 1, 0.03f, 6, 3, NONE);
                Shapes.tube(main, List.of(v(0, 0.2f, 0), v(0.02f, -0.15f, 0), v(0.13f, -0.42f, 0.02f)),
                        new float[] {0.10f, 0.085f, 0.02f}, 5, 1, NONE, NONE);
            }
            case "iron_nail" -> {
                Shapes.tube(main, List.of(v(0, 0.95f, 0), v(0.01f, 0.4f, 0), v(-0.02f, -0.2f, 0), v(0.10f, -0.65f, 0.02f), v(0.30f, -0.95f, 0.03f)),
                        new float[] {0.085f, 0.085f, 0.075f, 0.055f, 0.012f}, 4, 1, NONE, NONE);
                Shapes.rock(main, v(0, 0.97f, 0), v(0.23f, 0.07f, 0.21f), UPRIGHT, 0.45f, 0.05f, 4, 9, NONE);
            }
            case "linchpin" -> {
                Shapes.rod(main, v(0, -0.9f, 0), v(0, 0.55f, 0), 0.12f, 0.12f, 12, NONE);
                Shapes.rock(main, v(0, 0.62f, 0), v(0.20f, 0.17f, 0.20f), UPRIGHT, 0.7f, 0.02f, 5, 2, NONE);
                Shapes.tube(main, arc(0.02f, 0.18f, 0.45f, 0.45f, 0.9f, 5.0f, 18, false), fill(19, 0.045f), 7, 1, NONE, NONE);
            }
            case "horseshoe" -> {
                List<Vector3f> shoe = arc(0, 0, 0.72f, 0.86f, -FastMath.HALF_PI + 0.62f, FastMath.TWO_PI - FastMath.HALF_PI - 0.62f, 26, false);
                float[] r = fill(27, 0.16f);
                r[0] = r[26] = 0.12f;
                Shapes.tube(main, shoe, r, 8, 0.42f, NONE, NONE);
                for (int i = 0; i < 8; i++) {
                    Vector3f p = shoe.get(i < 4 ? 4 + i * 2 : 16 + (i - 4) * 2);
                    Shapes.box(accent, p.add(0, 0, 0.066f), v(0.03f, 0.045f, 0.012f), UPRIGHT, NONE);
                }
                accentLook = Materials.pbr(assets, Tint.linear(0x20150E), 0, 1);
            }
            case "buckle" -> {
                Shapes.tube(main, arc(0, 0, 0.44f, 0.58f, 0, FastMath.TWO_PI, 26, false), fill(27, 0.085f), 8, 0.8f, NONE, NONE);
                Shapes.rod(main, v(-0.10f, -0.56f, 0), v(-0.10f, 0.56f, 0), 0.05f, 0.05f, 8, NONE);
                Shapes.tube(main, List.of(v(-0.1f, 0, 0.05f), v(0.2f, 0.02f, 0.11f), v(0.52f, 0.05f, 0.08f)),
                        new float[] {0.075f, 0.055f, 0.03f}, 7, 0.8f, NONE, NONE);
            }
            case "strap" -> {
                strip(main, new float[][] {{-0.9f, 0.16f}, {-0.5f, 0.02f}, {0, 0}, {0.45f, 0.10f}, {0.75f, 0.34f}}, 0.21f);
                Shapes.rod(main, v(-0.92f, -0.24f, 0.17f), v(-0.92f, 0.24f, 0.17f), 0.075f, 0.075f, 9, NONE);
                for (float[] p : new float[][] {{-0.45f, 0.05f}, {0.0f, 0.04f}, {0.42f, 0.13f}}) {
                    Shapes.rock(main, v(p[0], 0, p[1]), v(0.075f, 0.075f, 0.05f), UPRIGHT, 1, 0, 4, 1, NONE);
                }
            }
            case "bow_brooch" -> {
                Shapes.tube(main, List.of(v(0, 0.62f, 0.02f), v(0, 0.52f, 0.16f), v(0, 0.36f, 0.27f), v(0, 0.12f, 0.29f),
                                v(0, -0.12f, 0.20f), v(0, -0.42f, 0.07f), v(0, -0.72f, 0)),
                        new float[] {0.27f, 0.20f, 0.10f, 0.085f, 0.075f, 0.07f, 0.085f}, 14, 0.7f, NONE, NONE);
                Shapes.rock(main, v(0, 0.10f, 0.29f), v(0.16f, 0.075f, 0.12f), UPRIGHT, 0.9f, 0, 5, 1, NONE);
                Shapes.rock(main, v(0, 0.0f, 0.255f), v(0.13f, 0.05f, 0.10f), UPRIGHT, 0.9f, 0, 5, 1, NONE);
                Shapes.rod(main, v(-0.22f, 0.60f, -0.05f), v(0.22f, 0.60f, -0.05f), 0.06f, 0.06f, 9, NONE);
                Shapes.rod(main, v(0.03f, 0.58f, -0.10f), v(0, -0.66f, -0.09f), 0.028f, 0.010f, 6, NONE);
                hoop(main, 0, 0.80f, 0.11f, 0.11f, 0.032f);
            }
            case "samian_sherd" -> {
                curvedSherd(main);
                Shapes.rod(accent, v(0.10f, 0.04f, -0.13f), v(0.10f, 0.04f, 0.17f), 0.06f, 0.06f, 8, NONE);
                Shapes.rock(accent, v(0.10f, 0.04f, 0.16f), v(0.13f, 0.10f, 0.05f), UPRIGHT, 1, 0.04f, 4, 6, NONE);
                accentSurface = Surface.LEAD;
                accentLook = look(accentSurface);
            }
            case "key" -> {
                hoop(main, 0, 0, 0.42f, 0.42f, 0.085f);
                Shapes.box(main, v(0, 0.62f, 0), v(0.085f, 0.24f, 0.075f), UPRIGHT, NONE);
                Shapes.box(main, v(0.20f, 0.80f, 0), v(0.24f, 0.075f, 0.075f), UPRIGHT, NONE);
                for (float x : new float[] {0.10f, 0.24f, 0.38f}) {
                    Shapes.box(main, v(x, 0.93f, 0), v(0.032f, 0.09f, 0.06f), UPRIGHT, NONE);
                }
            }
            case "spoon" -> {
                Shapes.rock(main, v(0, 0.72f, 0), v(0.22f, 0.32f, 0.05f), UPRIGHT, 1, 0, 7, 1, NONE);
                Shapes.tube(main, List.of(v(0, 0.45f, 0), v(0, 0.30f, -0.06f), v(0, -0.2f, -0.04f), v(0.02f, -1.0f, 0)),
                        new float[] {0.055f, 0.045f, 0.035f, 0.008f}, 8, 1, NONE, NONE);
            }
            case "spearhead" -> {
                Shapes.tube(main, List.of(v(0, -1.0f, 0), v(0, -0.45f, 0), v(0, -0.30f, 0), v(0, -0.05f, 0), v(0, 0.25f, 0), v(0, 0.65f, 0), v(0, 1.0f, 0)),
                        new float[] {0.125f, 0.085f, 0.10f, 0.25f, 0.24f, 0.13f, 0.008f}, 14, 0.26f, NONE, NONE);
                Shapes.rod(main, v(0, -1.0f, 0), v(0, -0.32f, 0), 0.115f, 0.07f, 12, NONE);
                Shapes.rod(main, v(0, -0.32f, 0), v(0, 0.92f, 0), 0.06f, 0.012f, 6, NONE);
            }
            case "eagle" -> {
                Shapes.rock(main, v(0, 0, 0), v(0.20f, 0.36f, 0.17f), UPRIGHT, 1, 0.01f, 7, 1, NONE);
                Shapes.rock(main, v(0.02f, 0.45f, 0.05f), v(0.125f, 0.14f, 0.13f), UPRIGHT, 1, 0, 6, 1, NONE);
                Shapes.tube(main, List.of(v(0.04f, 0.47f, 0.14f), v(0.07f, 0.46f, 0.25f), v(0.08f, 0.39f, 0.29f)),
                        new float[] {0.06f, 0.04f, 0.008f}, 7, 1, NONE, NONE);
                for (int side = -1; side <= 1; side += 2) {
                    for (int feather = 0; feather < 6; feather++) {
                        float f = feather / 5f;
                        Shapes.tube(main, List.of(v(side * 0.12f, 0.20f - f * 0.06f, -0.03f),
                                        v(side * (0.45f - f * 0.10f), 0.42f - f * 0.30f, -0.08f),
                                        v(side * (0.84f - f * 0.42f), 0.36f - f * 0.72f, -0.05f)),
                                new float[] {0.075f, 0.085f, 0.030f}, 7, 0.4f, NONE, NONE);
                    }
                }
                Shapes.rock(main, v(0, -0.46f, -0.05f), v(0.16f, 0.20f, 0.04f), UPRIGHT, 0.5f, 0.01f, 5, 1, NONE);
                Shapes.rod(main, v(0, -0.62f, 0), v(0, -0.70f, 0), 0.26f, 0.30f, 16, NONE);
            }
            case "plain_ring" -> { // worn thin on the palm side
                float[] r = new float[41];
                for (int i = 0; i <= 40; i++) {
                    r[i] = 0.058f + 0.026f * FastMath.sin(FastMath.TWO_PI * i / 40);
                }
                Shapes.tube(main, arc(0, 0, 0.45f, 0.44f, 0, FastMath.TWO_PI, 40, false), r, 12, 1.7f, NONE, NONE);
            }
            case "pocket_knife" -> { // shut, with the edge of each blade showing
                Shapes.rock(main, Vector3f.ZERO, v(1, 0.23f, 0.09f), UPRIGHT, 0.45f, 0, 8, 1, NONE);
                for (int side = -1; side <= 1; side += 2) {
                    Shapes.rock(accent, v(0, -0.01f, side * 0.085f), v(0.70f, 0.19f, 0.07f), UPRIGHT, 0.55f, 0.008f, 7, 5, NONE);
                    Shapes.rod(main, v(-0.42f, 0, side * 0.10f), v(-0.42f, 0, side * 0.165f), 0.035f, 0.035f, 8, NONE);
                    Shapes.rod(main, v(0.42f, 0, side * 0.10f), v(0.42f, 0, side * 0.165f), 0.035f, 0.035f, 8, NONE);
                }
                Shapes.box(main, v(-0.10f, 0.235f, 0.035f), v(0.70f, 0.045f, 0.013f), UPRIGHT, NONE);
                Shapes.box(main, v(0.22f, 0.215f, -0.035f), v(0.46f, 0.028f, 0.013f), UPRIGHT, NONE);
                hoop(main, 1.06f, 0, 0.10f, 0.10f, 0.026f);
                accentLook = Materials.pbr(assets, Tint.linear(0x6E5338), 0, 0.55f); // horn
            }
            case "tobacco_tin", "flat_tin" -> {
                boolean flat = key.equals("flat_tin");
                float across = flat ? 0.60f : 0.68f;
                Shapes.rock(main, v(0, 0, -0.02f), v(1, across, flat ? 0.13f : 0.20f), UPRIGHT, 0.24f, 0.004f, 9, 3, NONE);
                Shapes.rock(main, v(0, 0, flat ? 0.06f : 0.10f), v(1.035f, across + 0.035f, flat ? 0.085f : 0.12f), UPRIGHT, 0.24f, 0.004f, 9, 7, NONE);
                float face = flat ? 0.142f : 0.217f;
                Shapes.tube(main, arc(0, 0, 0.74f, across * 0.70f, 0, FastMath.TWO_PI, 36, false).stream().map(p -> p.add(0, 0, face)).toList(),
                        fill(37, 0.014f), 6, 1, NONE, NONE); // pressed into the lid
                for (int side = -1; side <= 1; side += 2) {
                    Shapes.rod(main, v(side * 0.5f - 0.13f, across + 0.045f, 0.03f), v(side * 0.5f + 0.13f, across + 0.045f, 0.03f), 0.035f, 0.035f, 8, NONE);
                }
            }
            case "flask_cup" -> { // tipped forward to show the inside
                Shapes.tube(main, List.of(v(0, -0.46f, 0), v(0, -0.42f, 0), v(0.015f, -0.10f, 0), v(0, 0.36f, 0), v(0, 0.42f, 0)),
                        new float[] {0.36f, 0.40f, 0.425f, 0.47f, 0.475f}, 32, 1, NONE, NONE);
                for (float y : new float[] {-0.28f, 0.18f}) {
                    float r = 0.425f + 0.05f * (y + 0.28f);
                    Shapes.tube(main, arc(0, y, r, r, 0, FastMath.TWO_PI, 36, true), fill(37, 0.014f), 6, 1, NONE, NONE);
                }
                Shapes.tube(main, arc(0, 0.42f, 0.475f, 0.475f, 0, FastMath.TWO_PI, 36, true), fill(37, 0.03f), 8, 1, NONE, NONE);
                Shapes.rod(accent, v(0, 0.40f, 0), v(0, 0.432f, 0), 0.45f, 0.455f, 32, NONE);
                Shapes.tube(main, List.of(v(0.44f, 0.22f, 0), v(0.66f, 0.20f, 0), v(0.74f, 0.02f, 0), v(0.64f, -0.16f, 0), v(0.42f, -0.20f, 0)),
                        new float[] {0.035f, 0.035f, 0.035f, 0.035f, 0.035f}, 8, 1, NONE, NONE);
                accentLook = Materials.pbr(assets, Tint.linear(0x3A342C), 0.3f, 0.9f);
                tilt = 0.55f;
            }
            default -> Shapes.rock(main, Vector3f.ZERO, v(0.5f, 0.38f, 0.42f), UPRIGHT, 0.85f, 0.07f, 7, 11, NONE);
        }
        Node node = new Node(key);
        attach(node, main, look(surface));
        if (accentLook != null) {
            attach(node, accent, accentLook).setUserData(ModelFitter.SURFACE, accentSurface.name());
        }
        node.setLocalRotation(new Quaternion().fromAngleAxis(tilt, Vector3f.UNIT_X));
        return node;
    }

    /** One piece of a pot on its own. */
    Spatial sherd(Vessel vessel, int piece) {
        MeshBuilder mb = new MeshBuilder();
        Pots.piece(mb, vessel.id(), piece);
        Node node = new Node(vessel.sherdKey(piece));
        attach(node, mb, painted(vessel.surface()));
        node.setLocalRotation(new Quaternion().fromAngleAxis(0.10f, Vector3f.UNIT_Y).mult(Pots.presented(vessel.id(), piece)));
        return node;
    }

    /** The pot put back together: these pieces where they belong, and plaster for the rest. */
    Spatial mended(Vessel vessel, Set<Integer> pieces) {
        MeshBuilder found = new MeshBuilder();
        MeshBuilder plaster = new MeshBuilder();
        pieces.forEach(piece -> Pots.piece(found, vessel.id(), piece));
        Pots.core(plaster, vessel.id(), pieces);
        Node node = new Node(vessel.id());
        attach(node, found, painted(vessel.surface()));
        attach(node, plaster, look(Surface.PLASTER)).setUserData(ModelFitter.SURFACE, Surface.PLASTER.name());
        // Dishes are looked into, and jugs are looked at.
        node.setLocalRotation(new Quaternion().fromAngleAxis(vessel.height() < 10 ? 0.95f : vessel.height() < 15 ? 0.16f : 0, Vector3f.UNIT_X));
        return node;
    }

    Spatial feature(Feature feature) {
        MeshBuilder mb = new MeshBuilder();
        Footings.build(mb, feature);
        Node node = new Node(feature.meshKey);
        attach(node, mb, painted(Surface.MASONRY));
        return node;
    }

    /** Coloured by its own vertices. */
    private Material painted(Surface s) {
        Material m = look(s);
        m.setBoolean("UseVertexColor", true);
        return m;
    }

    private Material look(Surface s) {
        return Materials.pbr(assets, s.base, s.metallic, s.roughness);
    }

    private static Geometry attach(Node node, MeshBuilder mb, Material m) {
        Geometry g = new Geometry("Part", mb.build());
        g.setMaterial(m);
        node.attachChild(g);
        return g;
    }

    private static Vector3f v(float x, float y, float z) {
        return new Vector3f(x, y, z);
    }

    private static float[] fill(int n, float r) {
        float[] a = new float[n];
        java.util.Arrays.fill(a, r);
        return a;
    }

    /** Elliptical arc in the xy plane, or lying flat in xz. */
    private static List<Vector3f> arc(float cx, float cy, float rx, float ry, float from, float to, int steps, boolean flat) {
        List<Vector3f> path = new ArrayList<>();
        for (int i = 0; i <= steps; i++) {
            float a = from + (to - from) * i / steps;
            float p = FastMath.cos(a) * rx;
            float q = FastMath.sin(a) * ry;
            path.add(flat ? v(cx + p, cy, q) : v(cx + p, cy + q, 0));
        }
        return path;
    }

    private static void hoop(MeshBuilder mb, float cx, float cy, float rx, float ry, float r) {
        Shapes.tube(mb, arc(cx, cy, rx, ry, 0, FastMath.TWO_PI, 36, false), fill(37, r), 10, 1, NONE, NONE);
    }

    /** Disc with a raised rim, a profile portrait and a hint of lettering. */
    private static void coin(MeshBuilder mb) {
        Shapes.tube(mb, List.of(v(0, 0, -0.045f), v(0, 0, 0.045f)), new float[] {0.5f, 0.5f}, 40, 1, NONE, NONE);
        for (int side = -1; side <= 1; side += 2) {
            float z = side * 0.045f;
            // A separate flat face keeps the field crisp instead of sharing the edge's normals.
            int centre = mb.vertex(v(0, 0, z + side * 0.002f), v(0, 0, side), NONE, 1, 0, 0);
            int last = -1;
            for (int i = 0; i <= 40; i++) {
                float a = side * FastMath.TWO_PI * i / 40;
                int p = mb.vertex(v(FastMath.cos(a) * 0.485f, FastMath.sin(a) * 0.485f, z + side * 0.002f), v(0, 0, side), NONE, 1, 0, 0);
                if (last >= 0) {
                    mb.tri(centre, last, p);
                }
                last = p;
            }
            List<Vector3f> rim = new ArrayList<>();
            for (int i = 0; i <= 40; i++) {
                float a = FastMath.TWO_PI * i / 40;
                rim.add(v(FastMath.cos(a) * 0.475f, FastMath.sin(a) * 0.475f, z));
            }
            Shapes.tube(mb, rim, fill(41, 0.022f), 6, 1, NONE, NONE);
        }
        float f = 0.047f;
        portrait(mb, f);
        Shapes.tube(mb, List.of(v(0.085f, 0.185f, f + 0.012f), v(0.0f, 0.205f, f + 0.018f), v(-0.09f, 0.165f, f + 0.018f), v(-0.135f, 0.075f, f + 0.014f)),
                fill(4, 0.013f), 6, 1, NONE, NONE); // laurel
        for (int i = 0; i < 15; i++) {
            float a = -0.75f + i * 0.33f;
            Shapes.box(mb, v(FastMath.cos(a) * 0.385f, FastMath.sin(a) * 0.385f, f), v(0.010f + 0.012f * (i % 3 == 0 ? 1 : 0), 0.036f, 0.010f),
                    new Quaternion().fromAngleAxis(a - FastMath.HALF_PI, Vector3f.UNIT_Z), NONE);
        }
        Shapes.box(mb, v(0, 0, -f), v(0.30f, 0.026f, 0.014f), UPRIGHT, NONE); // simple cross for the reverse
        Shapes.box(mb, v(0, 0, -f), v(0.026f, 0.30f, 0.014f), UPRIGHT, NONE);
    }

    /** An emperor in profile: a domed relief fanned out from the cheek to a drawn outline. */
    private static void portrait(MeshBuilder mb, float z) {
        float[][] outline = {
            {0.150f, 0.045f}, {0.118f, 0.080f}, {0.122f, 0.125f}, {0.108f, 0.180f}, {0.060f, 0.235f}, {-0.010f, 0.255f},
            {-0.085f, 0.235f}, {-0.140f, 0.180f}, {-0.160f, 0.105f}, {-0.148f, 0.030f}, {-0.115f, -0.030f}, {-0.100f, -0.095f},
            {-0.115f, -0.160f}, {-0.190f, -0.215f}, {-0.215f, -0.265f}, {-0.080f, -0.300f}, {0.060f, -0.290f}, {0.120f, -0.250f},
            {0.060f, -0.190f}, {0.030f, -0.130f}, {0.045f, -0.095f}, {0.095f, -0.090f}, {0.112f, -0.062f}, {0.096f, -0.040f},
            {0.114f, -0.022f}, {0.102f, 0.004f}, {0.146f, 0.018f}};
        int n = outline.length;
        int centre = mb.vertex(v(-0.01f, 0.03f, z + 0.030f), v(0, 0, 1), NONE, 1, 0, 0);
        int[] inner = new int[n];
        int[] edge = new int[n];
        for (int i = 0; i < n; i++) {
            float dx = outline[i][0] + 0.01f;
            float dy = outline[i][1] - 0.03f;
            Vector3f slope = v(dx, dy, 0).normalizeLocal();
            inner[i] = mb.vertex(v(-0.01f + dx * 0.80f, 0.03f + dy * 0.80f, z + 0.024f), slope.mult(0.45f).setZ(1).normalizeLocal(), NONE, 1, 0, 0);
            edge[i] = mb.vertex(v(outline[i][0], outline[i][1], z - 0.004f), slope.mult(1.6f).setZ(1).normalizeLocal(), NONE, 1, 0, 0);
        }
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            mb.tri(centre, inner[i], inner[j]);
            mb.quad(inner[i], edge[i], edge[j], inner[j]);
        }
    }

    /** Bent sheet-metal strip following (x, z) points. */
    private static void strip(MeshBuilder mb, float[][] pts, float halfWidth) {
        for (int i = 0; i + 1 < pts.length; i++) {
            Vector3f a = v(pts[i][0], 0, pts[i][1]);
            Vector3f b = v(pts[i + 1][0], 0, pts[i + 1][1]);
            Vector3f d = b.subtract(a);
            Quaternion q = new Quaternion().fromAngleAxis(-FastMath.atan2(d.z, d.x), Vector3f.UNIT_Y);
            Shapes.box(mb, a.add(b).multLocal(0.5f), v(d.length() / 2 + 0.012f, halfWidth, 0.024f), q, NONE);
        }
    }

    /** A broken, gently curved piece of bowl with a moulded band. */
    private static void curvedSherd(MeshBuilder mb) {
        float[] edge = {0.62f, 0.55f, 0.70f, 0.66f, 0.50f, 0.58f, 0.72f, 0.60f, 0.52f, 0.66f, 0.71f, 0.57f};
        int n = edge.length;
        int[][] rim = new int[2][n + 1];
        Vector3f[][] pos = new Vector3f[2][n + 1];
        for (int side = 0; side < 2; side++) {
            float lift = side == 0 ? 0.055f : -0.055f;
            int dir = side == 0 ? 1 : -1;
            int[] mid = new int[n + 1];
            int c = mb.vertex(bend(0, 0, lift), v(0, 0, dir), NONE, 1, 0, 0);
            for (int i = 0; i <= n; i++) {
                float a = FastMath.TWO_PI * (i % n) / n;
                float r = edge[i % n];
                float x = FastMath.cos(a) * r;
                float y = FastMath.sin(a) * r;
                mid[i] = mb.vertex(bend(x * 0.55f, y * 0.55f, lift), v(x * 0.25f * dir, 0, dir).normalizeLocal(), NONE, 1, 0, 0);
                pos[side][i] = bend(x, y, lift);
                rim[side][i] = mb.vertex(pos[side][i], v(x * 0.45f * dir, 0, dir).normalizeLocal(), NONE, 1, 0, 0);
            }
            for (int i = 0; i < n; i++) {
                if (side == 0) {
                    mb.tri(c, mid[i], mid[i + 1]);
                    mb.quad(mid[i], rim[0][i], rim[0][i + 1], mid[i + 1]);
                } else {
                    mb.tri(c, mid[i + 1], mid[i]);
                    mb.quad(mid[i], mid[i + 1], rim[1][i + 1], rim[1][i]);
                }
            }
        }
        for (int i = 0; i < n; i++) { // snapped edge
            Vector3f out = pos[0][i].add(pos[0][i + 1]).setZ(0).normalizeLocal();
            int a = mb.vertex(pos[0][i], out, NONE, 1, 0, 0);
            int b = mb.vertex(pos[1][i], out, NONE, 1, 0, 0);
            int c = mb.vertex(pos[1][i + 1], out, NONE, 1, 0, 0);
            int d = mb.vertex(pos[0][i + 1], out, NONE, 1, 0, 0);
            mb.quad(a, b, c, d);
        }
        Shapes.tube(mb, List.of(bend(-0.50f, 0.26f, 0.06f), bend(-0.2f, 0.27f, 0.06f), bend(0.15f, 0.27f, 0.06f), bend(0.42f, 0.26f, 0.06f)),
                fill(4, 0.032f), 6, 1, NONE, NONE);
    }

    private static Vector3f bend(float x, float y, float lift) {
        return v(x, y, lift - 0.32f * x * x + 0.05f);
    }
}
