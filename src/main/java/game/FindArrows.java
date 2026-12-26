package game;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.input.KeyInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.material.Material;
import com.jme3.material.RenderState;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.VertexBuffer;
import com.jme3.scene.control.BillboardControl;
import com.jme3.util.BufferUtils;
import game.artefact.BuriedArtefact;
import game.world.Tint;
import game.world.WorldState;

import java.nio.FloatBuffer;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Testing aid, only started with {@code --show-finds}: an arrow over everything still buried, here and
 * on the estate map. F3 hides them.
 */
public final class FindArrows extends BaseAppState implements ActionListener {
    private static final String TOGGLE = "arrows.toggle";
    private static final float HOVER = 0.75f;
    /** Life-size between these distances in metres; smaller at your feet, and never a speck far away. */
    private static final float NEAR = 4;
    private static final float FAR = 14;

    private final Node node = new Node("Find arrows");
    private final Map<BuriedArtefact, Spatial> arrows = new LinkedHashMap<>();
    private List<BuriedArtefact> pointedAt;
    private boolean wanted = true;
    private float clock;

    @Override
    protected void initialize(Application app) {

        // Drawn after the haze and colour grading, over anything in the way.
        node.setQueueBucket(RenderQueue.Bucket.Translucent);
        node.setShadowMode(RenderQueue.ShadowMode.Off);
        ((SimpleApplication) app).getRootNode().attachChild(node);
        app.getInputManager().addMapping(TOGGLE, new KeyTrigger(KeyInput.KEY_F3));
        app.getInputManager().addListener(this, TOGGLE);
    }

    /** Starts afresh over whatever there is to find now. */
    private void point() {
        pointedAt = getState(GameSession.class).buried();
        node.detachAllChildren();
        arrows.clear();
        WorldState world = getState(WorldState.class);
        for (BuriedArtefact b : pointedAt) {
            Geometry arrow = arrow(getApplication(), Tint.linear(b.definition.material().accent));
            arrow.setLocalTranslation(b.x, world.ground().height(b.x, b.z) + HOVER, b.z);
            arrow.addControl(new BillboardControl());
            arrows.put(b, arrow);
            node.attachChild(arrow);
        }
    }

    /** A flat arrow with its tip at the origin: a dark one first, then the metal's colour laid on top. */
    private static Geometry arrow(Application app, ColorRGBA metal) {
        FloatBuffer points = BufferUtils.createFloatBuffer(2 * 9 * 3);
        FloatBuffer colours = BufferUtils.createFloatBuffer(2 * 9 * 4);
        ColorRGBA dark = Tint.linear(0x2A2018);
        for (float rim : new float[]{0.03f, 0}) {
            float head = 0.17f + rim * 2;
            float shaft = 0.065f + rim;
            float neck = 0.22f + rim;
            float top = 0.46f + rim;
            float tip = -rim * 1.6f;
            points.put(new float[]{
                    0, tip, 0, head, neck, 0, -head, neck, 0,
                    -shaft, neck, 0, shaft, neck, 0, shaft, top, 0,
                    -shaft, neck, 0, shaft, top, 0, -shaft, top, 0});
            ColorRGBA c = rim > 0 ? dark : metal;
            for (int i = 0; i < 9; i++) {
                colours.put(c.r).put(c.g).put(c.b).put(1);
            }
        }
        Mesh mesh = new Mesh();
        mesh.setBuffer(VertexBuffer.Type.Position, 3, points);
        mesh.setBuffer(VertexBuffer.Type.Color, 4, colours);
        mesh.updateCounts();
        mesh.updateBound();
        Material look = new Material(app.getAssetManager(), "Common/MatDefs/Misc/Unshaded.j3md");
        look.setBoolean("VertexColor", true);
        look.getAdditionalRenderState().setDepthTest(false);
        look.getAdditionalRenderState().setDepthWrite(false);
        look.getAdditionalRenderState().setFaceCullMode(RenderState.FaceCullMode.Off);
        Geometry g = new Geometry("Arrow", mesh);
        g.setMaterial(look);
        return g;
    }

    @Override
    public void onAction(String name, boolean pressed, float tpf) {
        if (pressed) {
            wanted = !wanted;
        }
    }

    FindArrows() {
    }

    public boolean isShown() {
        return wanted;
    }

    @Override
    public void update(float tpf) {
        clock += tpf;
        if (pointedAt != getState(GameSession.class).buried()) {
            point();
        }
        arrows.entrySet().removeIf(e -> e.getKey().isRecovered() && e.getValue().removeFromParent());
        ModeState.Mode mode = getState(ModeState.class).mode();
        boolean shown = wanted && mode != ModeState.Mode.BENCH && mode != ModeState.Mode.TRENCH && mode != ModeState.Mode.SEASON
                && !getState(ModeState.class).isDreaming();
        node.setCullHint(shown ? Spatial.CullHint.Inherit : Spatial.CullHint.Always);
        Vector3f eye = getApplication().getCamera().getLocation();
        float bob = 0.04f * FastMath.sin(clock * 3);
        for (Map.Entry<BuriedArtefact, Spatial> e : arrows.entrySet()) {
            Spatial arrow = e.getValue();
            float away = eye.distance(arrow.getLocalTranslation());
            float size = Math.max(FastMath.clamp(away / NEAR, 0.35f, 1), away / FAR);
            arrow.setLocalScale(size, size * (1 + bob), size);
        }
    }

    @Override
    protected void cleanup(Application app) {
        app.getInputManager().removeListener(this);
        app.getInputManager().deleteMapping(TOGGLE);
        node.removeFromParent();
    }

    @Override
    protected void onEnable() {
    }

    @Override
    protected void onDisable() {
    }
}
