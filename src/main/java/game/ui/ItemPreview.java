package game.ui;

import com.jme3.app.Application;
import com.jme3.asset.AssetManager;
import com.jme3.light.DirectionalLight;
import com.jme3.light.LightProbe;
import com.jme3.material.Material;
import com.jme3.material.RenderState;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.ViewPort;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.shape.Quad;
import com.jme3.texture.FrameBuffer;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import game.world.Materials;

/** A slowly turning 3D portrait of one artefact, rendered off-screen for use inside a panel. */
final class ItemPreview {
    private static final int SIZE = 768;
    private static final Vector3f KEY_LIGHT = new Vector3f(-0.6f, -0.9f, -0.75f).normalizeLocal();

    private final RenderManager renderer;
    private final ViewPort viewPort;
    private final Node scene = new Node("Preview scene");
    private final Node turntable = new Node("Turntable");
    private final Geometry picture;
    private final Material look;
    private float angle;

    ItemPreview(String name, Application app, LightProbe skyProbe) {
        AssetManager am = app.getAssetManager();
        renderer = app.getRenderManager();
        Camera cam = new Camera(SIZE, SIZE);
        cam.setFrustumPerspective(28, 1, 0.1f, 20);
        cam.setLocation(new Vector3f(0, 0.55f, 2.75f));
        cam.lookAt(Vector3f.ZERO, Vector3f.UNIT_Y);

        Texture2D target = new Texture2D(SIZE, SIZE, Image.Format.RGBA16F);
        target.setMinFilter(Texture.MinFilter.BilinearNoMipMaps);
        target.setMagFilter(Texture.MagFilter.Bilinear);
        FrameBuffer buffer = new FrameBuffer(SIZE, SIZE, 1);
        buffer.setDepthTarget(FrameBuffer.FrameBufferTarget.newTarget(Image.Format.Depth));
        buffer.addColorTarget(FrameBuffer.FrameBufferTarget.newTarget(target));

        viewPort = renderer.createPreView(name, cam);
        viewPort.setClearFlags(true, true, true);
        viewPort.setBackgroundColor(new ColorRGBA(0, 0, 0, 0));
        viewPort.setOutputFrameBuffer(buffer);
        viewPort.attachScene(scene);
        viewPort.setEnabled(false);

        scene.attachChild(turntable);
        scene.addLight(new DirectionalLight(KEY_LIGHT, new ColorRGBA(1.45f, 1.25f, 0.95f, 1)));
        scene.addLight(new DirectionalLight(new Vector3f(0.9f, 0.1f, -0.35f).normalizeLocal(), new ColorRGBA(0.25f, 0.32f, 0.45f, 1)));
        scene.addLight(skyProbe);

        look = new Material(am, "Common/MatDefs/Misc/Unshaded.j3md");
        look.setTexture("ColorMap", target);
        look.setColor("Color", ColorRGBA.White.clone());
        look.getAdditionalRenderState().setBlendMode(RenderState.BlendMode.PremultAlpha);
        picture = new Geometry(name, new Quad(1, 1));
        picture.setMaterial(look);
        picture.setQueueBucket(RenderQueue.Bucket.Gui);
        picture.setCullHint(Spatial.CullHint.Always);
    }

    Geometry picture() {
        return picture;
    }

    void show(Spatial model) {
        Materials.relight(model, KEY_LIGHT.negate(), new ColorRGBA(1.9f, 1.55f, 1.1f, 1));
        turntable.detachAllChildren();
        turntable.attachChild(model);
        angle = -0.5f;
        scene.updateGeometricState();
        setVisible(true);
    }

    void setVisible(boolean visible) {
        viewPort.setEnabled(visible);
        picture.setCullHint(visible ? Spatial.CullHint.Never : Spatial.CullHint.Always);
    }

    void setOpacity(float opacity) {
        look.setColor("Color", new ColorRGBA(opacity, opacity, opacity, opacity)); // premultiplied
    }

    void place(float x, float y, float z, float size) {
        picture.setLocalTranslation(x, y, z);
        picture.setLocalScale(size, size, 1);
    }

    /** Must run every frame while visible; off-screen scenes are not updated by the engine. */
    void update(float tpf) {
        if (!viewPort.isEnabled()) {
            return;
        }
        angle += tpf * 0.8f;
        // Sway instead of a full spin keeps thin things like coins mostly face-on.
        turntable.setLocalRotation(new Quaternion().fromAngles(0, FastMath.sin(angle) * 0.95f, 0));
        scene.updateLogicalState(tpf);
        scene.updateGeometricState();
    }

    void dispose() {
        renderer.removePreView(viewPort);
        picture.removeFromParent();
    }
}
