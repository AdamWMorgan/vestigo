package game.artefact;

import com.jme3.asset.AssetManager;
import com.jme3.asset.plugins.FileLocator;
import com.jme3.bounding.BoundingBox;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.VertexBuffer;
import com.jme3.util.BufferUtils;
import game.world.Materials;
import game.world.MeshBuilder;
import game.world.Shapes;
import game.world.Tint;

import java.nio.FloatBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The single place that knows what an artefact looks like.
 *
 * <p>For mesh key {@code brooch} it uses the first of {@code assets/models/brooch.glb},
 * {@code .gltf} or {@code .j3o} that exists, and otherwise a procedural stand-in. Whatever the
 * source, models come back centred with their longest side equal to the size asked for, so
 * dropping in a real model needs no scaling and no code changes.
 */
public final class AssetRegistry {
    private static final Logger LOG = Logger.getLogger(AssetRegistry.class.getName());
    private static final String[] EXTENSIONS = {"glb", "gltf", "j3o"};

    private final AssetManager assets;
    private final Path root;
    private final ProceduralModels fallback;
    private final Map<String, Spatial> prototypes = new HashMap<>();
    private final Geometry clod;

    public AssetRegistry(AssetManager assets) {
        this.assets = assets;
        this.root = Path.of(System.getProperty("vestigo.assets", "assets")).toAbsolutePath();
        if (Files.isDirectory(root)) {
            assets.registerLocator(root.toString(), FileLocator.class);
        }
        this.fallback = new ProceduralModels(assets);

        MeshBuilder mb = new MeshBuilder();
        Shapes.rock(mb, Vector3f.ZERO, new Vector3f(1, 0.8f, 0.9f), Quaternion.IDENTITY, 0.9f, 0.13f, 5, 7, Tint.hex(0xFFFFFF));
        clod = new Geometry("Mud", mb.build());
        clod.setMaterial(Materials.pbr(assets, Tint.linear(0x5A4028), 0, 0.92f));
    }

    /** The clean object, longest side = {@code size}. */
    public Spatial model(ArtefactDefinition definition, float size) {
        String key = definition.meshKey();
        // Imported models carry their own look; stand-ins are tinted by material class.
        String cacheKey = key + "/" + definition.material();
        Spatial prototype = prototypes.computeIfAbsent(cacheKey, k -> {
            Spatial real = loadExternal(key);
            return normalise(real != null ? real : fallback.build(key, definition.material()));
        });
        Node holder = new Node(definition.id());
        holder.attachChild(prototype.clone());
        holder.setLocalScale(size);
        holder.setShadowMode(RenderQueue.ShadowMode.CastAndReceive);
        return holder;
    }

    /** The object as it leaves the ground: same model, half hidden under clinging mud. */
    public Spatial encrusted(ArtefactDefinition definition, float size) {
        Node holder = (Node) model(definition, 1);
        holder.updateGeometricState();
        BoundingBox box = (BoundingBox) holder.getWorldBound();
        Vector3f half = box.getExtent(new Vector3f());
        List<Geometry> parts = holder.descendantMatches(Geometry.class);
        Random rnd = new Random(definition.id().hashCode());
        float[] sides = {half.x, half.y, half.z};
        Arrays.sort(sides);
        float slimness = Math.max(0.32f, Math.min(1, sides[1] * 2.2f)); // a nail gets crumbs, not boulders
        Vector3f spot = new Vector3f();
        Vector3f outward = new Vector3f();
        for (int i = 0; i < 16; i++) {
            pickSurfacePoint(parts, rnd, spot, outward);
            float s = slimness * (0.07f + 0.11f * rnd.nextFloat() * rnd.nextFloat());
            Geometry mud = clod.clone();
            mud.setLocalTranslation(spot);
            mud.setLocalScale(s * (0.8f + 0.7f * rnd.nextFloat()), s, s * 0.42f);
            Quaternion lie = new Quaternion();
            lie.lookAt(outward, Shapes.randomUnit(rnd));
            mud.setLocalRotation(lie);
            holder.attachChild(mud);
        }
        holder.setLocalScale(size);
        holder.setShadowMode(RenderQueue.ShadowMode.CastAndReceive);
        return holder;
    }

    /** Any vertex of the model will do: mud then touches the real surface whatever its shape. */
    private static void pickSurfacePoint(List<Geometry> parts, Random rnd, Vector3f spot, Vector3f outward) {
        Geometry part = parts.get(rnd.nextInt(parts.size()));
        Mesh mesh = part.getMesh();
        int vertex = rnd.nextInt(mesh.getVertexCount());
        BufferUtils.populateFromBuffer(spot, mesh.getFloatBuffer(VertexBuffer.Type.Position), vertex);
        FloatBuffer normals = mesh.getFloatBuffer(VertexBuffer.Type.Normal);
        if (normals != null) {
            BufferUtils.populateFromBuffer(outward, normals, vertex);
        } else {
            outward.set(spot).subtractLocal(mesh.getBound().getCenter());
        }
        part.getWorldRotation().mult(outward, outward);
        part.localToWorld(spot, spot);
    }

    private Spatial loadExternal(String key) {
        for (String ext : EXTENSIONS) {
            String name = "models/" + key + "." + ext;
            if (!Files.isRegularFile(root.resolve(name))) {
                continue;
            }
            try {
                Spatial model = assets.loadModel(name);
                LOG.log(Level.INFO, "Using {0} for mesh key ''{1}''", new Object[] {name, key});
                return model;
            } catch (RuntimeException e) {
                LOG.log(Level.WARNING, "Could not load " + name + ", using the procedural stand-in", e);
            }
        }
        return null;
    }

    private static Spatial normalise(Spatial model) {
        Node pivot = new Node("Model");
        pivot.attachChild(model);
        pivot.updateGeometricState();
        if (pivot.getWorldBound() instanceof BoundingBox box) {
            Vector3f half = box.getExtent(new Vector3f());
            float longest = 2 * Math.max(half.x, Math.max(half.y, half.z));
            if (longest > 0) {
                Vector3f centre = box.getCenter().clone();
                Node centred = new Node("Centred");
                centred.attachChild(model);
                centred.setLocalScale(1 / longest);
                centred.setLocalTranslation(centre.mult(-1 / longest));
                pivot.attachChild(centred);
            }
        }
        return pivot;
    }
}
