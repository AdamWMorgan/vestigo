package game.world;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.material.RenderState;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.SceneGraphVisitorAdapter;
import com.jme3.scene.Spatial;

/** Factory for the two looks in the game: painterly vertex-tinted scenery and PBR handled objects. */
public final class Materials {
    private Materials() {
    }

    public static Material painterly(AssetManager am, String... features) {
        Material m = Daylight.light(new Material(am, "Shaders/Painterly.j3md"));
        for (String feature : features) {
            m.setBoolean(feature, true);
        }
        return m;
    }

    public static Material foliage(AssetManager am) {
        Material m = painterly(am, "Foliage");
        m.getAdditionalRenderState().setFaceCullMode(RenderState.FaceCullMode.Off);
        return m;
    }

    /** Moves the key light on any soil in this model, for scenes that do not share the valley's sun. */
    public static void relight(Spatial model, Vector3f towardsLight, ColorRGBA colour) {
        model.depthFirstTraversal(new SceneGraphVisitorAdapter() {
            @Override
            public void visit(Geometry g) {
                if (g.getMaterial().getMaterialDef().getMaterialParam("SunDir") != null) {
                    g.getMaterial().setVector3("SunDir", towardsLight);
                    g.getMaterial().setColor("SunColor", colour);
                }
            }
        });
    }

    /** Lit by the sun plus the baked sky probe, exactly as an imported glTF model would be. */
    public static Material pbr(AssetManager am, ColorRGBA base, float metallic, float roughness) {
        Material m = new Material(am, "Common/MatDefs/Light/PBRLighting.j3md");
        m.setColor("BaseColor", base);
        m.setFloat("Metallic", metallic);
        m.setFloat("Roughness", roughness);
        return m;
    }
}
