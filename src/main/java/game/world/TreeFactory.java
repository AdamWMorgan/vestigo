package game.world;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

/** Gnarled hedgerow trees, bushes and hedges, grown once as shared meshes then planted many times. */
final class TreeFactory {
    private static final int[][] LEAF = {
        {0x2C4A20, 0x86A544}, {0x35521F, 0xA3AE48}, {0x28452A, 0x6F9A48}, {0x4A4A1C, 0xC79F42}};

    private record Kind(Mesh wood, Mesh leaves) {
    }

    private final Material bark;
    private final Material foliage;
    private final List<Kind> trees;
    private final List<Kind> bushes;
    private final List<Mesh> hedges;
    private final Kind sapling;
    private final Kind shoots;

    TreeFactory(AssetManager am) {
        bark = Materials.painterly(am, "Moss");
        foliage = Materials.foliage(am);
        trees = IntStream.range(0, 6).parallel().mapToObj(TreeFactory::growTree).toList();
        bushes = IntStream.range(0, 3).parallel().mapToObj(TreeFactory::growBush).toList();
        hedges = IntStream.range(0, 3).parallel().mapToObj(TreeFactory::growHedge).toList();
        sapling = growSapling(1);
        shoots = growSapling(4);
    }

    /** A young tree, about two metres tall. @param fromStump several stems from one root, rather than one from a seed */
    Node young(boolean fromStump, Vector3f at, float yaw, float scale) {
        return plant("Sapling", fromStump ? shoots : sapling, at, yaw, scale);
    }

    /** A tree without a leaf on it. */
    Node bare(int kind, Vector3f at, float yaw, float scale) {
        Node tree = tree(kind, at, yaw, scale);
        tree.getChild("Leaves").removeFromParent();
        tree.setName("Dead tree");
        return tree;
    }

    Node tree(int kind, Vector3f at, float yaw, float scale) {
        return plant("Tree", trees.get(Math.floorMod(kind, trees.size())), at, yaw, scale);
    }

    Node bush(int kind, Vector3f at, float yaw, float scale) {
        return plant("Bush", bushes.get(Math.floorMod(kind, bushes.size())), at, yaw, scale);
    }

    Geometry hedge(int kind, Vector3f at, Quaternion rot, float scale) {
        Geometry g = new Geometry("Hedge", hedges.get(Math.floorMod(kind, hedges.size())));
        g.setMaterial(foliage);
        g.setLocalTranslation(at);
        g.setLocalRotation(rot);
        g.setLocalScale(scale);
        g.setShadowMode(RenderQueue.ShadowMode.CastAndReceive);
        return g;
    }

    private Node plant(String name, Kind kind, Vector3f at, float yaw, float scale) {
        Node node = new Node(name);
        if (kind.wood != null) {
            Geometry wood = new Geometry("Wood", kind.wood);
            wood.setMaterial(bark);
            node.attachChild(wood);
        }
        Geometry leaves = new Geometry("Leaves", kind.leaves);
        leaves.setMaterial(foliage);
        node.attachChild(leaves);
        node.setLocalTranslation(at);
        node.setLocalRotation(Shapes.yaw(yaw));
        node.setLocalScale(scale);
        node.setShadowMode(RenderQueue.ShadowMode.CastAndReceive);
        return node;
    }

    private static Kind growTree(int seed) {
        Random rnd = new Random(seed * 31L + 5);
        MeshBuilder wood = new MeshBuilder();
        List<Vector3f> tips = new ArrayList<>();
        Tint dark = Tint.hex(0x4A3928);
        Tint pale = Tint.hex(0x77634A);

        // Flared, twisting bole.
        List<Vector3f> bole = new ArrayList<>();
        float[] radii = new float[7];
        Vector3f p = new Vector3f(0, -0.35f, 0);
        Vector3f dir = new Vector3f(rnd.nextFloat() - 0.5f, 3.2f, rnd.nextFloat() - 0.5f).normalizeLocal();
        for (int k = 0; k < radii.length; k++) {
            bole.add(p.clone());
            radii[k] = 0.27f + 0.34f * FastMath.exp(-k * 1.1f) + 0.03f * rnd.nextFloat();
            dir.addLocal((rnd.nextFloat() - 0.5f) * 0.55f, 0.05f, (rnd.nextFloat() - 0.5f) * 0.55f).normalizeLocal();
            p = p.add(dir.mult(0.46f));
        }
        Shapes.tube(wood, bole, radii, 9, 1, dark, pale);
        for (int r = 0; r < 5; r++) { // roots gripping the turf
            float a = FastMath.TWO_PI * (r + rnd.nextFloat() * 0.6f) / 5;
            Vector3f out = new Vector3f(FastMath.cos(a), 0, FastMath.sin(a));
            Shapes.tube(wood, List.of(new Vector3f(out.x * 0.2f, 0.42f, out.z * 0.2f),
                            new Vector3f(out.x * 0.5f, 0.10f, out.z * 0.5f),
                            new Vector3f(out.x * 0.95f, -0.12f, out.z * 0.95f)),
                    new float[] {0.17f, 0.12f, 0.05f}, 6, 1, dark, dark);
        }

        int limbs = 5 + rnd.nextInt(2);
        for (int l = 0; l < limbs; l++) {
            float a = FastMath.TWO_PI * (l + rnd.nextFloat() * 0.5f) / limbs;
            Vector3f out = new Vector3f(FastMath.cos(a), 0.55f + 0.7f * rnd.nextFloat(), FastMath.sin(a)).normalizeLocal();
            Vector3f from = bole.get(4 + rnd.nextInt(3));
            limb(wood, rnd, from, out, 1.7f + rnd.nextFloat() * 0.8f, 0.17f, 1, tips, pale, dark);
        }
        limb(wood, rnd, bole.get(6), new Vector3f(dir.x, 1.2f, dir.z).normalizeLocal(), 1.7f, 0.18f, 1, tips, pale, dark);

        Vector3f heart = new Vector3f();
        tips.forEach(heart::addLocal);
        heart.divideLocal(tips.size());
        int[] pal = LEAF[seed % LEAF.length];
        Tint shade = Tint.hex(pal[0]);
        Tint light = Tint.hex(pal[1]);
        MeshBuilder leaves = new MeshBuilder();
        Vector3f core = heart.add(0, -0.5f, 0);
        for (Vector3f tip : tips) {
            float r = 0.78f + 0.50f * rnd.nextFloat();
            Vector3f radiiV = new Vector3f(r * 1.15f, r * 0.78f, r * 1.15f);
            Shapes.rock(leaves, tip, radiiV.mult(0.62f), Quaternion.IDENTITY, 1, 0.06f, 3,
                    rnd.nextInt(99), shade.scale(0.95f));
            Shapes.leaves(leaves, tip, radiiV, core, 3.6f, 270, 0.16f, shade, light, 0.55f, rnd);
        }
        return new Kind(wood.build(), leaves.build());
    }

    private static void limb(MeshBuilder wood, Random rnd, Vector3f from, Vector3f dir, float length,
                             float radius, int forks, List<Vector3f> tips, Tint a, Tint b) {
        List<Vector3f> path = new ArrayList<>();
        float[] radii = new float[5];
        Vector3f p = from.clone();
        Vector3f d = dir.clone();
        for (int k = 0; k < 5; k++) {
            path.add(p.clone());
            radii[k] = radius * (1 - 0.15f * k);
            d.addLocal((rnd.nextFloat() - 0.5f) * 0.75f, (rnd.nextFloat() - 0.35f) * 0.45f,
                    (rnd.nextFloat() - 0.5f) * 0.75f).normalizeLocal();
            p = p.add(d.mult(length / 4));
        }
        Shapes.tube(wood, path, radii, 6, 1, a, b);
        Vector3f end = path.get(4);
        if (forks == 0) {
            tips.add(end);
            return;
        }
        for (int f = 0; f < 2; f++) {
            Vector3f nd = d.add(Shapes.randomUnit(rnd).multLocal(0.9f)).addLocal(0, 0.15f, 0).normalizeLocal();
            limb(wood, rnd, end, nd, length * 0.55f, radius * 0.42f, forks - 1, tips, a, b);
        }
    }

    private static Kind growSapling(int stems) {
        Random rnd = new Random(71L + stems);
        MeshBuilder wood = new MeshBuilder();
        MeshBuilder leaves = new MeshBuilder();
        Tint bark = Tint.hex(0x6B5A3E);
        Tint shade = Tint.hex(0x3F6327);
        Tint light = Tint.hex(0xA9C04E);
        for (int s = 0; s < stems; s++) {
            float a = FastMath.TWO_PI * (s + 0.4f * rnd.nextFloat()) / stems;
            float lean = stems == 1 ? 0.10f : 0.34f + 0.12f * rnd.nextFloat();
            float tall = stems == 1 ? 1.9f : 1.35f + 0.5f * rnd.nextFloat();
            float root = stems == 1 ? 0 : 0.20f;
            List<Vector3f> stem = new ArrayList<>();
            for (int k = 0; k <= 4; k++) {
                float t = k / 4f;
                float out = root + lean * tall * t * t;
                stem.add(new Vector3f(FastMath.cos(a) * out + 0.03f * FastMath.sin(k * 2.3f + s), tall * t - 0.15f, FastMath.sin(a) * out));
            }
            Shapes.tube(wood, stem, new float[] {0.045f, 0.036f, 0.028f, 0.019f, 0.010f}, 6, 1, bark, bark.scale(1.15f));
            for (int k = 2; k <= 4; k++) { // open and airy: the sky shows through a tree this young
                float r = 0.40f - 0.06f * k + 0.08f * rnd.nextFloat();
                Vector3f c = stem.get(k).add((rnd.nextFloat() - 0.5f) * 0.22f, 0.06f, (rnd.nextFloat() - 0.5f) * 0.22f);
                Shapes.leaves(leaves, c, new Vector3f(r, r * 0.95f, r), new Vector3f(0, 0.9f, 0), 1.8f, 42, 0.085f, shade, light, 0.40f, rnd);
            }
        }
        return new Kind(wood.build(), leaves.build());
    }

    private static Kind growBush(int seed) {
        Random rnd = new Random(seed * 53L + 11);
        MeshBuilder mb = new MeshBuilder();
        Tint shade = Tint.hex(0x2A4520);
        Tint light = Tint.hex(seed == 1 ? 0xA8A447 : 0x7FA045);
        Vector3f core = new Vector3f(0, 0.2f, 0);
        for (int k = 0; k < 4; k++) {
            float a = FastMath.TWO_PI * k / 4 + rnd.nextFloat();
            float r = 0.55f + 0.25f * rnd.nextFloat();
            Vector3f c = new Vector3f(FastMath.cos(a) * 0.5f, r * 0.62f, FastMath.sin(a) * 0.5f);
            Vector3f radii = new Vector3f(r, r * 0.85f, r);
            Shapes.rock(mb, c, radii.mult(0.7f), Quaternion.IDENTITY, 1, 0.05f, 3, rnd.nextInt(99), shade.scale(1.1f));
            Shapes.leaves(mb, c, radii, core, 1.6f, 330, 0.092f, shade, light, 0.22f, rnd);
        }
        return new Kind(null, mb.build());
    }

    /** Four-metre run of hedge lying along local x. */
    private static Mesh growHedge(int seed) {
        Random rnd = new Random(seed * 97L + 3);
        MeshBuilder mb = new MeshBuilder();
        Tint shade = Tint.hex(0x2A431E);
        Tint light = Tint.hex(seed == 2 ? 0x9AA246 : 0x7A9A42);
        for (int k = 0; k < 4; k++) {
            float x = -1.6f + k * 1.07f;
            float hh = 0.80f + 0.28f * rnd.nextFloat();
            Vector3f c = new Vector3f(x, hh * 0.85f, (rnd.nextFloat() - 0.5f) * 0.3f);
            Vector3f radii = new Vector3f(0.95f, hh * 1.08f, 0.78f);
            Shapes.rock(mb, c, radii.mult(0.76f), Quaternion.IDENTITY, 0.85f, 0.05f, 3, rnd.nextInt(99), shade.scale(1.1f));
            Shapes.leaves(mb, c, radii, new Vector3f(x, 0.3f, 0), 2.3f, 200, 0.125f, shade, light, 0.14f, rnd);
        }
        return mb.build();
    }
}
