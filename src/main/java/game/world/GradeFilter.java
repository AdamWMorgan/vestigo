package game.world;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.FastMath;
import com.jme3.post.Filter;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.ViewPort;

/** Final storybook grade: soft highlight shoulder, warm lights, cool shadows, umber vignette. */
final class GradeFilter extends Filter {
    static final float STORYBOOK = 1.03f;

    private float evening;

    GradeFilter() {
        super("Golden grade");
    }

    @Override
    protected void initFilter(AssetManager am, RenderManager rm, ViewPort vp, int w, int h) {
        material = new Material(am, "Shaders/Grade.j3md");
        evening(evening);
        past(0, null);
    }

    /** @param amount 0 for an ordinary evening, 1 for the last ones */
    void evening(float amount) {
        evening = amount;
        if (material != null) {
            material.setFloat("Evening", amount);
        }
    }

    /** @param blend 0 for today's colours, 1 for the other's */
    void past(float blend, Air air) {
        if (material == null) {
            return; // not up yet, and it starts out as today
        }
        material.setFloat("Past", blend);
        material.setFloat("Colour", blend <= 0 ? STORYBOOK : FastMath.interpolateLinear(blend, STORYBOOK, air.colour()));
    }

    @Override
    protected Material getMaterial() {
        return material;
    }
}
