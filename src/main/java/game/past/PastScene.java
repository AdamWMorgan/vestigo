package game.past;

import com.jme3.asset.AssetManager;
import com.jme3.light.PointLight;
import com.jme3.material.MatParamOverride;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.math.Vector4f;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.shader.VarType;
import game.artefact.AssetRegistry;
import game.world.MeshBuilder;
import game.world.Tint;
import game.world.Trodden;
import game.world.WorldState;

import java.util.ArrayList;
import java.util.List;

/** Puts models where a {@link Vision} says they stood, and lights the fires. */
final class PastScene {
    /** Seen less firmly than this, a thing casts no shadow and no fire burns in it. */
    private static final float FIRM = 0.45f;
    /** Only the nearest fires throw light. The rest still burn. */
    private static final int LIT = 3;
    private static final float FIRELIGHT = 7.5f;
    private static final ColorRGBA AMBER = new ColorRGBA(3.4f, 1.55f, 0.50f, 1);

    private final AssetRegistry registry;
    private final WorldState world;
    private final Node node = new Node("Vision");
    private final Material flame;
    private final Mesh leaves;
    private final List<Vector3f> fires = new ArrayList<>();
    private final List<PointLight> lights = new ArrayList<>();
    private float clock;

    PastScene(AssetManager assets, AssetRegistry registry, WorldState world) {
        this.registry = registry;
        this.world = world;
        this.flame = new Material(assets, "Shaders/Flame.j3md");
        this.leaves = leaves();
        for (int i = 0; i < LIT; i++) {
            PointLight light = new PointLight();
            light.setRadius(FIRELIGHT);
            light.setColor(ColorRGBA.Black);
            light.setEnabled(false);
            lights.add(light);
            world.past().addLight(light);
        }
        world.past().attachChild(node);
    }

    void show(Vision vision) {
        node.detachAllChildren();
        fires.clear();
        for (Vision.Standing s : vision.standing()) {
            Spatial model = stand(registry, s.piece(), s.from(), s.to(), s.solid(), 1);
            model.setLocalTranslation(s.at());
            model.setLocalRotation(s.turn());
            model.setLocalScale(s.scale());
            node.attachChild(model);
            if (s.piece().fire() != null && s.solid() >= FIRM) {
                Vector3f at = s.turn().mult(s.piece().fire()).addLocal(s.at());
                fires.add(at);
                Geometry g = fire();
                g.setLocalTranslation(at);
                node.attachChild(g);
            }
        }
        Trodden grass = world.trodden();
        grass.clear();
        vision.trodden().forEach(w -> grass.tread(w.area(), w.solid()));
    }

    /** A model that shows only as much of itself as has been seen. @param broken 1 for ruins in the mist, 0 for something whole but faint */
    static Spatial stand(AssetRegistry registry, Piece piece, float from, float to, float solid, float broken) {
        Spatial model = registry.piece(piece);
        model.addMatParamOverride(new MatParamOverride(VarType.Vector4, "Ghost", new Vector4f(from, to, solid, broken)));
        boolean whole = from <= 0 && to >= 1; // a shadow would show the full length of it
        model.setShadowMode(solid >= FIRM && whole && broken > 0 ? RenderQueue.ShadowMode.CastAndReceive : RenderQueue.ShadowMode.Receive);
        return model;
    }

    Geometry fire() {
        Geometry g = new Geometry("Fire", leaves);
        g.setMaterial(flame);
        g.setQueueBucket(RenderQueue.Bucket.Transparent);
        g.setShadowMode(RenderQueue.ShadowMode.Off);
        return g;
    }

    /** Seven leaves of flame, tallest in the middle. The shader does the rest. */
    private static Mesh leaves() {
        MeshBuilder mb = new MeshBuilder(false);
        for (int i = 0; i < 7; i++) {
            float a = i * 2.4f;
            float r = i == 0 ? 0 : 0.13f + 0.02f * (i % 3);
            Tint look = new Tint(i == 0 ? 0.52f : 0.24f + 0.07f * (i % 3), i / 7f, 0);
            int[] c = new int[4];
            for (int k = 0; k < 4; k++) {
                c[k] = mb.vertex(r * FastMath.cos(a), 0, r * FastMath.sin(a), 0, 0, 0, look, 1, k == 0 || k == 3 ? -1 : 1, k >= 2 ? 1 : 0);
            }
            mb.quad(c[0], c[1], c[2], c[3]);
        }
        Mesh mesh = mb.build();
        mesh.setBound(new com.jme3.bounding.BoundingBox(new Vector3f(0, 0.35f, 0), 0.6f, 0.6f, 0.6f));
        return mesh;
    }

    void update(float tpf, float blend, Vector3f eye) {
        clock += tpf;
        List<Vector3f> near = blend <= 0 ? List.of() : fires.stream().sorted((a, b) -> Float.compare(a.distanceSquared(eye), b.distanceSquared(eye))).limit(LIT).toList();
        float glow = Math.max(0, 2 * blend - 1);
        for (int i = 0; i < LIT; i++) {
            PointLight light = lights.get(i);
            light.setEnabled(i < near.size() && glow > 0);
            if (light.isEnabled()) {
                float flicker = 0.88f + 0.08f * FastMath.sin(clock * 9.1f + i * 2) * FastMath.sin(clock * 4.3f + i) + 0.04f * FastMath.sin(clock * 21 + i);
                light.setPosition(near.get(i).add(0, 0.55f, 0));
                light.setColor(AMBER.mult(glow * flicker));
            }
        }
        world.workbench().lendLight(near.isEmpty() ? null : lights.get(0).getPosition().clone(), lights.get(0).getColor().mult(0.35f));
    }

    boolean isEmpty() {
        return node.getQuantity() == 0;
    }

    void dispose() {
        node.removeFromParent();
        lights.forEach(world.past()::removeLight);
        world.workbench().lendLight(null, ColorRGBA.Black);
    }
}
