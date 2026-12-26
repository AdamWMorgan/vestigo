package game.artefact;

import com.jme3.asset.AssetManager;
import com.jme3.material.MatParam;
import com.jme3.material.MatParamTexture;
import com.jme3.material.Material;
import com.jme3.material.MaterialDef;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Transform;
import com.jme3.math.Triangle;
import com.jme3.math.Vector3f;
import com.jme3.math.Vector4f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.VertexBuffer.Type;
import com.jme3.texture.image.ImageRaster;
import com.jme3.util.BufferUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Turns any model, however it was exported, into a tidy prototype: one flat node, centred on its
 * true bounding box, longest side 1, every part wearing the {@code Patina} material. Anything
 * else that came along (lights, cameras, rigs, helper lines) is left behind.
 */
final class ModelFitter {
    /** User data on a part whose surface differs from the rest of the object, e.g. a lead rivet. */
    static final String SURFACE = "surface";
    /** Where older or unlit materials keep what PBR calls something else. */
    private static final Map<String, String> ALIASES = Map.of(
            "ColorMap", "BaseColorMap", "Color", "BaseColor", "DiffuseMap", "BaseColorMap", "Diffuse", "BaseColor");
    /** A model file can't carry our user data, so a part made of something else is known by how its name ends. */
    private static final Map<String, Surface> PARTS = Map.of(
            "rivet", Surface.LEAD, "gem", Surface.INERT, "horn", Surface.INERT, "fittings", Surface.BRONZE, "pea", Surface.IRON);
    private static final String PBR = "Common/MatDefs/Light/PBRLighting.j3md";

    private final AssetManager assets;

    ModelFitter(AssetManager assets) {
        this.assets = assets;
    }

    /**
     * @param recast the model stands in for several metals, so take its colour from {@code surface}
     * @throws IllegalArgumentException if there is nothing usable in the model
     */
    Node fit(String name, Spatial raw, Surface surface, boolean recast) {
        raw.updateGeometricState();
        List<Geometry> parts = new ArrayList<>();
        Vector3f min = new Vector3f(Vector3f.POSITIVE_INFINITY);
        Vector3f max = new Vector3f(Vector3f.NEGATIVE_INFINITY);
        raw.depthFirstTraversal(s -> {
            if (s instanceof Geometry g && isSolid(g.getMesh())) {
                parts.add(g);
                measure(g, min, max);
            }
        });
        if (parts.isEmpty()) {
            throw new IllegalArgumentException("it contains no triangles");
        }
        Vector3f size = max.subtract(min);
        float longest = Math.max(size.x, Math.max(size.y, size.z));
        if (!Vector3f.isValidVector(size) || longest < 1e-9f) {
            throw new IllegalArgumentException("it has no measurable size");
        }
        Vector3f centre = min.add(max).multLocal(0.5f);
        Node fitted = new Node(name);
        for (Geometry part : parts) {
            Transform at = part.getWorldTransform().clone();
            at.setTranslation(at.getTranslation().subtract(centre).divideLocal(longest));
            at.setScale(at.getScale().divide(longest));
            Geometry copy = new Geometry(part.getName(), withNormals(part.getMesh()));
            copy.setLocalTransform(at);
            Surface own = surfaceOf(part, surface);
            copy.setMaterial(patina(part, copy.getMesh(), own, recast));
            copy.getMaterial().setMatrix4("ToUnit", at.toTransformMatrix());
            if (own != surface) {
                copy.setUserData(SURFACE, own.name());
            }
            fitted.attachChild(copy);
        }
        return fitted;
    }

    /** Gives a fresh clone of a prototype its own history. */
    static void weather(Spatial model, Specimen specimen) {
        ConditionGrade c = specimen.condition();
        Vector3f grain = new Vector3f(specimen.grain() & 63, specimen.grain() >> 6 & 63, specimen.grain() >> 12 & 63);
        model.depthFirstTraversal(s -> {
            if (s instanceof Geometry g) {
                Surface surface = surfaceOf(g, specimen.definition().surface());
                Material m = g.getMaterial();
                m.setColor("Dulled", surface.dulled);
                m.setColor("Growth", surface.growth);
                m.setColor("OldGrowth", surface.oldGrowth);
                m.setVector4("Condition", new Vector4f(
                        c.wear * Math.min(1, surface.hold * 1.5f), Math.min(0.9f, c.cover * surface.hold),
                        c.dull * (c.dull < 0 ? 1 : surface.hold), c.pitting * surface.hold));
                m.setVector3("Grain", grain);
            }
        });
    }

    private static Surface surfaceOf(Geometry g, Surface usual) {
        String own = g.getUserData(SURFACE);
        if (own != null) {
            return Surface.valueOf(own);
        }
        for (Spatial s = g; s != null; s = s.getParent()) {
            String name = s.getName() == null ? "" : s.getName().toLowerCase(Locale.ROOT);
            for (Map.Entry<String, Surface> part : PARTS.entrySet()) {
                if (name.endsWith(part.getKey())) {
                    return part.getValue();
                }
            }
        }
        return usual;
    }

    // --- shape ---------------------------------------------------------------------------

    private static boolean isSolid(Mesh mesh) {
        return switch (mesh.getMode()) {
            case Triangles, TriangleStrip, TriangleFan -> mesh.getBuffer(Type.Position) != null && mesh.getTriangleCount() > 0;
            default -> false;
        };
    }

    /** Vertex by vertex: the engine's own boxes grow loose when a part is turned. */
    private static void measure(Geometry g, Vector3f min, Vector3f max) {
        Triangle t = new Triangle();
        Vector3f p = new Vector3f();
        for (int i = 0; i < g.getTriangleCount(); i++) {
            g.getMesh().getTriangle(i, t);
            for (int corner = 0; corner < 3; corner++) {
                g.localToWorld(t.get(corner), p);
                min.minLocal(p);
                max.maxLocal(p);
            }
        }
    }

    /** Some exporters leave normals out, which would light the model black. */
    private static Mesh withNormals(Mesh mesh) {
        if (mesh.getBuffer(Type.Normal) != null) {
            return mesh;
        }
        Vector3f[] normals = new Vector3f[mesh.getVertexCount()];
        for (int i = 0; i < normals.length; i++) {
            normals[i] = new Vector3f();
        }
        Triangle t = new Triangle();
        int[] corners = new int[3];
        for (int i = 0; i < mesh.getTriangleCount(); i++) {
            mesh.getTriangle(i, t);
            mesh.getTriangle(i, corners);
            Vector3f facing = t.get2().subtract(t.get1()).crossLocal(t.get3().subtract(t.get1()));
            for (int c : corners) {
                normals[c].addLocal(facing);
            }
        }
        for (Vector3f n : normals) {
            n.normalizeLocal();
        }
        Mesh lit = mesh.clone();
        lit.setBuffer(Type.Normal, 3, BufferUtils.createFloatBuffer(normals));
        return lit;
    }

    // --- finish --------------------------------------------------------------------------

    private Material patina(Geometry part, Mesh mesh, Surface surface, boolean recast) {
        Material m = new Material(assets, "Shaders/Patina.j3md");
        m.setColor("BaseColor", surface.base);
        m.setFloat("Metallic", surface.metallic);
        m.setFloat("Roughness", surface.roughness);
        Material source = part.getMaterial();
        if (source != null) {
            adopt(m, source, mesh, surface);
            m.getAdditionalRenderState().setFaceCullMode(source.getAdditionalRenderState().getFaceCullMode());
        }
        if (recast) {
            m.setColor("Cast", new ColorRGBA(surface.base.r, surface.base.g, surface.base.b, 0.9f));
            m.setFloat("CastMetallic", surface.metallic);
            m.setFloat("CastLevel", brightness(m));
        }
        return m;
    }

    /** Takes over every value and map that makes sense here, and skips the ones that cannot work. */
    private static void adopt(Material m, Material source, Mesh mesh, Surface surface) {
        MaterialDef known = m.getMaterialDef();
        boolean mapped = mesh.getBuffer(Type.TexCoord) != null;
        boolean bumpy = mapped && mesh.getBuffer(Type.Tangent) != null;
        boolean pbr = PBR.equals(source.getMaterialDef().getAssetName());
        for (MatParam param : source.getParams()) {
            String name = pbr ? param.getName() : ALIASES.get(param.getName());
            if (name == null || param.getValue() == null || known.getMaterialParam(name) == null) {
                continue;
            }
            if (param instanceof MatParamTexture map) {
                if (name.equals("NormalMap") ? bumpy : mapped) {
                    m.setTexture(name, map.getTextureValue());
                }
            } else {
                m.setParam(name, known.getMaterialParam(name).getVarType(), param.getValue());
            }
        }
        // glTF calls anything left unsaid "rough bare metal": better to go by what the find is made of.
        boolean unsaid = m.getTextureParam("MetallicRoughnessMap") == null && m.getTextureParam("MetallicMap") == null
                && value(m, "Metallic") == 1 && value(m, "Roughness") == 1;
        if (unsaid || !pbr) {
            m.setFloat("Metallic", surface.metallic);
            m.setFloat("Roughness", surface.roughness);
        }
        if (mesh.getBuffer(Type.Color) == null) {
            m.clearParam("UseVertexColor");
            // Plain white with no texture is what a file with no material at all turns into.
            if (m.getTextureParam("BaseColorMap") == null && m.getParam("BaseColor").getValue().equals(ColorRGBA.White)) {
                m.setColor("BaseColor", surface.base);
                m.setFloat("Metallic", surface.metallic);
                m.setFloat("Roughness", surface.roughness);
            }
        }
    }

    private static float value(Material m, String name) {
        return ((Number) m.getParam(name).getValue()).floatValue();
    }

    /** Average brightness of the model's own colours, from a coarse grid over its texture. */
    private static float brightness(Material m) {
        ColorRGBA tint = (ColorRGBA) m.getParam("BaseColor").getValue();
        MatParamTexture map = m.getTextureParam("BaseColorMap");
        float sum = 0;
        int count = 0;
        if (map != null) {
            try {
                ImageRaster pixels = ImageRaster.create(map.getTextureValue().getImage(), 0, 0, true);
                ColorRGBA c = new ColorRGBA();
                for (int y = 0; y < 24; y++) {
                    for (int x = 0; x < 24; x++) {
                        pixels.getPixel((x * 2 + 1) * pixels.getWidth() / 48, (y * 2 + 1) * pixels.getHeight() / 48, c);
                        float light = luminance(c.mult(tint));
                        if (light > 0.004f) { // the empty space between texture islands is usually black
                            sum += light;
                            count++;
                        }
                    }
                }
            } catch (RuntimeException e) { // a compressed format, say
                return 0.3f * Math.max(0.05f, luminance(tint));
            }
        }
        return Math.max(0.02f, count > 0 ? sum / count : luminance(tint));
    }

    private static float luminance(ColorRGBA c) {
        return 0.2126f * c.r + 0.7152f * c.g + 0.0722f * c.b;
    }
}
