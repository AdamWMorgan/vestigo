package game.world;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.post.Filter;
import com.jme3.renderer.Camera;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.ViewPort;

/** Distance haze that turns gold towards the sun, with a breath of mist lying along the stream. */
final class HazeFilter extends Filter {
    static final float CLEAR = 0.0036f;

    private Camera camera;
    private Vector3f towards = Daylight.SUN_DIR;

    HazeFilter() {
        super("Valley haze");
    }

    @Override
    protected void initFilter(AssetManager am, RenderManager rm, ViewPort vp, int w, int h) {
        camera = vp.getCamera();
        material = Daylight.light(new Material(am, "Shaders/Haze.j3md"));
        sun(towards);
        past(0, null);
    }

    /** Where the sun stands, so the far hills glow on the right side. */
    void sun(Vector3f towards) {
        this.towards = towards;
        if (material != null) {
            material.setVector3("SunDir", towards);
        }
    }

    /** @param blend 0 for today's air, 1 for the other */
    void past(float blend, Air air) {
        if (material == null) {
            return; // not up yet, and it starts out as today
        }
        boolean today = blend <= 0;
        material.setFloat("Past", today ? 0 : blend);
        material.setFloat("Density", today ? CLEAR : FastMath.interpolateLinear(blend, CLEAR, air.thickness()));
        material.setFloat("Lying", today ? 0 : blend * air.lying());
        if (!today) {
            material.setColor("PastMist", air.mist());
            material.setColor("PastGlow", air.glow());
        }
    }

    @Override
    protected void preFrame(float tpf) {
        material.setMatrix4("ViewProjectionInverse", camera.getViewProjectionMatrix().invert());
        material.setVector3("Eye", camera.getLocation());
    }

    @Override
    protected boolean isRequiresDepthTexture() {
        return true;
    }

    @Override
    protected Material getMaterial() {
        return material;
    }
}
