package game.world;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.post.Filter;
import com.jme3.renderer.Camera;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.ViewPort;

/** Distance haze that turns gold towards the sun, with a breath of mist lying along the stream. */
final class HazeFilter extends Filter {
    private Camera camera;

    HazeFilter() {
        super("Valley haze");
    }

    @Override
    protected void initFilter(AssetManager am, RenderManager rm, ViewPort vp, int w, int h) {
        camera = vp.getCamera();
        material = Daylight.light(new Material(am, "Shaders/Haze.j3md"));
        material.setFloat("Density", 0.0036f);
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
