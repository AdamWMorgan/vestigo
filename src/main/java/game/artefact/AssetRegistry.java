package game.artefact;

import com.jme3.asset.AssetManager;
import com.jme3.asset.plugins.FileLocator;
import com.jme3.bounding.BoundingBox;
import com.jme3.material.Material;
import com.jme3.material.RenderState;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.math.Vector4f;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.VertexBuffer;
import com.jme3.util.BufferUtils;
import game.past.Form;
import game.past.Piece;
import game.past.StandIns;
import game.world.Daylight;
import game.world.Materials;
import game.world.MeshBuilder;
import game.world.Shapes;
import game.world.Tint;

import java.io.IOException;
import java.lang.ref.Reference;
import java.nio.FloatBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Supplier;
import java.util.logging.Logger;
import java.util.stream.Stream;

/**
 * The single place that knows what an artefact looks like.
 *
 * <p>For mesh key {@code bow_brooch} it uses the first of {@code assets/models/bow_brooch.glb},
 * {@code .gltf} or {@code .j3o} that exists and works, and otherwise a procedural stand-in.
 * Whatever the source, models come back centred, with their longest side equal to the size asked
 * for and the specimen's {@link ConditionGrade} showing on their surface, so dropping in a real
 * model needs no scaling and no code changes.
 */
public final class AssetRegistry {
    private static final Logger LOG = Logger.getLogger(AssetRegistry.class.getName());
    private static final String[] EXTENSIONS = {"glb", "gltf", "j3o"};

    /** One look per mesh key and surface: a coin model serves bronze, silver and gold. */
    private record Look(String meshKey, Surface surface) {
        static Look of(ArtefactDefinition d) {
            return new Look(d.meshKey(), d.surface());
        }
    }

    private final AssetManager assets;
    private final Path root;
    private final ModelFitter fitter;
    private final ProceduralModels standIns;
    private final Map<Look, Node> prototypes = new HashMap<>();
    /** Pots mended from particular pieces, built when first looked at. */
    private final Map<String, Node> mended = new HashMap<>();
    private final Map<String, Mesh> coats = new HashMap<>();
    private final Geometry clod;

    /**
     * Loads everything up front, so a broken file shows up in the log at once and not mid-game.
     *
     * @param past what buildings and props of other ages are made of
     */
    public AssetRegistry(AssetManager assets, ArtefactCatalog catalog, List<Piece> past) {
        this.assets = assets;
        this.root = Path.of(System.getProperty("vestigo.assets", "assets")).toAbsolutePath();
        if (Files.isDirectory(root)) {
            assets.registerLocator(root.toString(), FileLocator.class);
        }
        this.fitter = new ModelFitter(assets);
        this.standIns = new ProceduralModels(assets);

        Map<String, Set<Surface>> wanted = new TreeMap<>();
        for (ArtefactDefinition d : catalog.all()) {
            wanted.computeIfAbsent(d.meshKey(), k -> EnumSet.noneOf(Surface.class)).add(d.surface());
        }
        for (ArtefactDefinition d : catalog.keepsakes()) {
            wanted.put(d.meshKey(), EnumSet.of(d.surface()));
        }
        Map<String, Supplier<Spatial>> others = new HashMap<>();
        for (Vessel v : catalog.vessels()) {
            wanted.put(v.id(), EnumSet.of(v.surface()));
            others.put(v.id(), () -> null); // depends on which pieces turned up: see reassembled()
            for (int i = 0; i < Vessel.PIECES; i++) {
                int piece = i;
                wanted.put(v.sherdKey(i), EnumSet.of(v.surface()));
                others.put(v.sherdKey(i), () -> standIns.sherd(v, piece));
            }
        }
        for (Feature f : Feature.values()) {
            if (f.meshKey.isEmpty()) {
                continue;
            }
            wanted.put(f.meshKey, EnumSet.of(Surface.MASONRY));
            others.put(f.meshKey, () -> standIns.feature(f));
        }
        for (Piece p : past) {
            if (p.form() != Form.AS_FOUND) {
                wanted.put(p.meshKey(), EnumSet.of(Surface.MASONRY));
                others.put(p.meshKey(), () -> StandIns.build(assets, p));
            }
        }
        Set<String> files = modelFiles();
        List<Spatial> ready = loadTogether(files);
        List<String> imported = new ArrayList<>();
        wanted.forEach((key, surfaces) -> {
            if (importModel(key, surfaces, files)) {
                imported.add(key);
                return;
            }
            for (Surface s : surfaces) {
                Spatial standIn = others.containsKey(key) ? others.get(key).get() : standIns.build(key, s);
                if (standIn != null) {
                    prototypes.put(new Look(key, s), fitter.fit(key, standIn, s, false));
                }
            }
        });
        LOG.info(() -> "Artefact models: " + imported.size() + " loaded from assets/models"
                + (imported.isEmpty() ? "" : " (" + String.join(", ", imported) + ")")
                + ", " + (wanted.size() - imported.size()) + " procedural");
        Reference.reachabilityFence(ready); // the asset manager forgets what nobody holds
        // A misspelt file name would otherwise be ignored without a word.
        files.removeIf(f -> wanted.containsKey(f.substring(0, f.lastIndexOf('.'))));
        if (!files.isEmpty()) {
            LOG.warning("Not used in assets/models: " + String.join(", ", files) + ". Names must match one of these exactly: "
                    + String.join(", ", wanted.keySet()));
        }

        MeshBuilder mb = new MeshBuilder();
        Shapes.rock(mb, Vector3f.ZERO, new Vector3f(1, 0.8f, 0.9f), Quaternion.IDENTITY, 0.9f, 0.13f, 5, 7, Tint.hex(0xFFFFFF));
        clod = new Geometry("Mud", mb.build());
    }

    /** The clean object in its own condition, longest side = {@code size}. */
    public Spatial model(Specimen specimen, float size) {
        Spatial copy = prototypes.get(Look.of(specimen.definition())).clone();
        ModelFitter.weather(copy, specimen);
        Node holder = new Node(specimen.definition().id());
        holder.attachChild(copy);
        holder.setLocalScale(size);
        holder.setShadowMode(RenderQueue.ShadowMode.CastAndReceive);
        return holder;
    }

    /** A pot put back together from the given pieces of it, longest side 1. */
    public Spatial reassembled(Vessel vessel, List<Specimen> sherds) {
        Node whole = prototypes.get(new Look(vessel.id(), vessel.surface()));
        if (whole == null) {
            Set<Integer> pieces = new TreeSet<>();
            sherds.forEach(s -> pieces.add(Integer.parseInt(s.definition().id().substring(vessel.id().length() + 1))));
            whole = mended.computeIfAbsent(vessel.id() + pieces, k -> fitter.fit(k, standIns.mended(vessel, pieces), vessel.surface(), false));
        }
        Spatial copy = whole.clone();
        ModelFitter.weather(copy, sherds.get(0));
        Node holder = new Node(vessel.id());
        holder.attachChild(copy);
        return holder;
    }

    /** Something that stays in the ground, true to size and centred on its own middle. */
    public Spatial feature(Feature feature) {
        Node holder = new Node(feature.meshKey);
        holder.attachChild(prototypes.get(new Look(feature.meshKey, Surface.MASONRY)).clone());
        holder.setLocalScale(2 * feature.halfX);
        holder.setShadowMode(RenderQueue.ShadowMode.Receive); // so low that casting would only speckle it
        return holder;
    }

    /**
     * Something from another age, true to size, standing on its origin. Copies share one material, which is
     * told through overrides how much of each copy to show: see {@code Patina.frag}.
     */
    public Spatial piece(Piece piece) {
        Node prototype = prototypes.get(new Look(piece.meshKey(), Surface.MASONRY));
        prototype.updateGeometricState();
        Vector3f size = ((BoundingBox) prototype.getWorldBound()).getExtent(new Vector3f()).multLocal(2);
        float longest = Math.max(piece.length(), Math.max(piece.height(), piece.depth()));
        if (piece.form() == Form.AS_FOUND) {
            longest = piece.length();
        }
        Spatial copy = prototype.clone(false);
        if (piece.fitted()) {
            copy.setLocalScale(piece.length() / size.x, piece.height() / size.y, piece.depth() / size.z);
        } else {
            copy.setLocalScale(longest);
        }
        copy.setLocalTranslation(0, size.y * copy.getLocalScale().y / 2, 0);
        Vector4f span = new Vector4f(size.x, size.y, size.z, copy.getLocalScale().x);
        copy.depthFirstTraversal(s -> {
            if (s instanceof Geometry g) {
                g.getMaterial().setVector4("Span", span);
            }
        });
        Node holder = new Node(piece.meshKey());
        holder.attachChild(copy);
        return holder;
    }

    /** The object as it leaves the ground: same model, hidden under clinging soil. */
    public Spatial encrusted(Specimen specimen, float size) {
        Node node = crusted(specimen).node();
        node.setLocalScale(size);
        return node;
    }

    /**
     * The same, taken apart so the bench can brush it clean. Works on whatever {@link #model}
     * returns, so a real scan is cleaned exactly like a stand-in.
     */
    public CrustedModel crusted(Specimen specimen) {
        Node holder = (Node) model(specimen, 1);
        holder.updateGeometricState();
        BoundingBox box = (BoundingBox) holder.getWorldBound();
        Vector3f half = box.getExtent(new Vector3f());
        List<Geometry> parts = holder.descendantMatches(Geometry.class);
        Random rnd = new Random(specimen.grain());
        float[] sides = {half.x, half.y, half.z};
        Arrays.sort(sides);
        float slimness = Math.max(0.32f, Math.min(1, sides[1] * 2.2f)); // a nail gets crumbs, not boulders

        Geometry coat = new Geometry("Soil", coats.computeIfAbsent(specimen.definition().meshKey(), k -> CoatMesh.bake(parts)));
        coat.setMaterial(soil(0.012f + 0.016f * slimness));
        coat.getMaterial().getAdditionalRenderState().setFaceCullMode(RenderState.FaceCullMode.Off);
        Material lumps = soil(0.22f);
        lumps.setFloat("Glint", 2); // solid all through
        List<Geometry> clods = new ArrayList<>();
        Vector3f spot = new Vector3f();
        Vector3f outward = new Vector3f();
        for (int i = 0; i < specimen.condition().clods; i++) {
            pickSurfacePoint(parts, rnd, spot, outward);
            float s = slimness * (0.07f + 0.11f * rnd.nextFloat() * rnd.nextFloat());
            Geometry mud = clod.clone(false);
            mud.setMaterial(lumps);
            mud.setLocalTranslation(spot);
            mud.setLocalScale(s * (0.8f + 0.4f * rnd.nextFloat()), s, s * 0.46f);
            Quaternion lie = new Quaternion();
            lie.lookAt(outward, Shapes.randomUnit(rnd));
            mud.setLocalRotation(lie);
            holder.attachChild(mud);
            clods.add(mud);
        }
        holder.attachChild(coat);
        holder.setShadowMode(RenderQueue.ShadowMode.CastAndReceive);
        return new CrustedModel(holder, coat, clods, List.of(coat.getMaterial(), lumps));
    }

    private Material soil(float thickness) {
        Material m = Daylight.light(new Material(assets, "Shaders/Crust.j3md"));
        m.setFloat("Thickness", thickness);
        return m;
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

    /** Unpacking big textures is most of the wait at the start, so every core helps. Problems are left for {@link #importModel}. */
    private List<Spatial> loadTogether(Set<String> files) {
        return files.parallelStream().map(f -> {
            try {
                return assets.loadModel("models/" + f);
            } catch (RuntimeException | LinkageError | OutOfMemoryError e) {
                return null;
            }
        }).toList();
    }

    /** Tries every file for this key; a broken one is reported and passed over. */
    private boolean importModel(String key, Set<Surface> surfaces, Set<String> files) {
        for (String ext : EXTENSIONS) {
            if (!files.contains(key + "." + ext)) {
                continue;
            }
            String name = "models/" + key + "." + ext;
            try {
                Map<Look, Node> looks = new HashMap<>();
                for (Surface s : surfaces) {
                    looks.put(new Look(key, s), fitter.fit(key, assets.loadModel(name), s, surfaces.size() > 1));
                }
                Node any = looks.values().iterator().next();
                any.updateGeometricState();
                coats.put(key, CoatMesh.bake(any.descendantMatches(Geometry.class))); // proves the bench can clean it
                prototypes.putAll(looks);
                return true;
            } catch (RuntimeException | LinkageError | OutOfMemoryError e) {
                LOG.warning("Skipping assets/" + name + ": " + reason(e));
            }
        }
        return false;
    }

    /** Loaders wrap the interesting message in several duller ones. */
    private static String reason(Throwable e) {
        Throwable root = e;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        return root.getMessage() == null ? root.toString() : root.getMessage();
    }

    /** Exact names as they are on disk, so a wrong capital fails here as it would on Linux. */
    private Set<String> modelFiles() {
        Set<String> names = new TreeSet<>();
        Path folder = root.resolve("models");
        if (Files.isDirectory(folder)) {
            try (Stream<Path> files = Files.list(folder)) {
                files.map(f -> f.getFileName().toString()).filter(f -> f.matches("(?i).+\\.(glb|gltf|j3o)")).forEach(names::add);
            } catch (IOException e) {
                LOG.warning("Could not list " + folder + ": " + e.getMessage());
            }
        }
        return names;
    }
}
