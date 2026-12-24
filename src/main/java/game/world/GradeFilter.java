package game.world;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.post.Filter;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.ViewPort;

/** Final storybook grade: soft highlight shoulder, warm lights, cool shadows, umber vignette. */
final class GradeFilter extends Filter {
    GradeFilter() {
        super("Golden grade");
    }

    @Override
    protected void initFilter(AssetManager am, RenderManager rm, ViewPort vp, int w, int h) {
        material = new Material(am, "Shaders/Grade.j3md");
    }

    @Override
    protected Material getMaterial() {
        return material;
    }
}
