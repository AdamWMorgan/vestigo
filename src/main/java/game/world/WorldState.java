package game.world;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.asset.AssetManager;
import com.jme3.environment.EnvironmentProbeControl;
import com.jme3.light.DirectionalLight;
import com.jme3.light.LightProbe;
import com.jme3.math.Vector3f;
import com.jme3.post.FilterPostProcessor;
import com.jme3.post.filters.BloomFilter;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.shadow.DirectionalLightShadowFilter;
import com.jme3.shadow.EdgeFilteringMode;

/** Raises the valley: terrain, flora, props, sky, sunlight and atmosphere. */
public final class WorldState extends BaseAppState {
    private final Valley valley = new Valley();
    private final Obstacles obstacles = new Obstacles();
    private final Node world = new Node("World");
    private final Vector3f coil = new Vector3f(0, -100, 0);

    private Heightfield ground;
    private GrassBuilder grass;
    private Excavations excavations;
    private CoilGlow coilGlow;
    private EnvironmentProbeControl skyProbe;
    private FilterPostProcessor atmosphere;

    @Override
    protected void initialize(Application app) {
        AssetManager am = app.getAssetManager();
        Node root = ((SimpleApplication) app).getRootNode();
        ground = new Heightfield(valley);
        DigMap digs = new DigMap();

        TerrainBuilder terrain = new TerrainBuilder(valley, ground);
        world.attachChild(terrain.build(am, digs));
        world.attachChild(new PropBuilder(valley, ground, obstacles, am).build(new TreeFactory(am)));
        world.attachChild(SkyAndWater.stream(am, valley, ground));
        world.attachChild(SkyAndWater.motes(am));
        grass = new GrassBuilder(valley, ground);
        world.attachChild(grass.build(am, digs));
        excavations = new Excavations(am, ground, digs);
        world.attachChild(excavations.node());
        coilGlow = new CoilGlow(terrain.turf(), grass.material(), excavations.earth());

        Geometry sky = SkyAndWater.sky(am);
        world.attachChild(sky);
        root.attachChild(world);

        // PBR objects (detector, finds, future .glb models) see the same sun plus a baked sky probe.
        DirectionalLight sun = new DirectionalLight(Daylight.SUN_DIR.negate(), Daylight.SUN);
        root.addLight(sun);
        EnvironmentProbeControl.tagGlobal(sky);
        skyProbe = new EnvironmentProbeControl(am, 128);
        root.addControl(skyProbe);

        atmosphere = new FilterPostProcessor(am);
        atmosphere.setNumSamples(4);
        DirectionalLightShadowFilter shadows = new DirectionalLightShadowFilter(am, 2048, 3);
        shadows.setLight(sun);
        shadows.setLambda(0.72f);
        shadows.setShadowIntensity(0.52f);
        shadows.setShadowZExtend(95);
        shadows.setShadowZFadeLength(25);
        shadows.setEdgeFilteringMode(EdgeFilteringMode.PCF8);
        shadows.setEdgesThickness(7);
        atmosphere.addFilter(shadows);
        atmosphere.addFilter(new HazeFilter());
        BloomFilter bloom = new BloomFilter(BloomFilter.GlowMode.Scene);
        bloom.setDownSamplingFactor(2);
        bloom.setExposurePower(3.2f);
        bloom.setExposureCutOff(0.45f);
        bloom.setBlurScale(1.8f);
        bloom.setBloomIntensity(0.55f);
        atmosphere.addFilter(bloom);
        atmosphere.addFilter(new GradeFilter());
        app.getViewPort().addProcessor(atmosphere);
    }

    @Override
    public void update(float tpf) {
        grass.update(getApplication().getCamera().getLocation(), coil);
    }

    public Valley valley() {
        return valley;
    }

    public Heightfield ground() {
        return ground;
    }

    public Obstacles obstacles() {
        return obstacles;
    }

    public Excavations excavations() {
        return excavations;
    }

    public CoilGlow coilGlow() {
        return coilGlow;
    }

    /** Baked image of the sky, shared with any other scene that wants matching reflections. */
    public LightProbe skyProbe() {
        return skyProbe;
    }

    /** The grass parts around this point. */
    public void setCoilPosition(Vector3f position) {
        coil.set(position);
    }

    @Override
    protected void cleanup(Application app) {
        app.getViewPort().removeProcessor(atmosphere);
        world.removeFromParent();
    }

    @Override
    protected void onEnable() {
    }

    @Override
    protected void onDisable() {
    }
}
