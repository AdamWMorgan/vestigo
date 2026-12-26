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
    private static final float SHADOW_RANGE = 95;
    private static final int SHADOW_SOFTNESS = 7;

    private final Valley valley;
    private final Obstacles obstacles = new Obstacles();
    private final Node world = new Node("World");
    private final Vector3f coil = new Vector3f(0, -100, 0);

    private Heightfield ground;
    private GrassBuilder grass;
    private DigMap digs;
    private TrenchSites trenchSites;
    private Excavations excavations;
    private CoilGlow coilGlow;
    private Workbench workbench;
    private EnvironmentProbeControl skyProbe;
    private DirectionalLightShadowFilter shadows;
    private boolean closeUp;
    private FilterPostProcessor atmosphere;

    public WorldState(long seed) {
        valley = new Valley(seed);
    }

    @Override
    protected void initialize(Application app) {
        AssetManager am = app.getAssetManager();
        Node root = ((SimpleApplication) app).getRootNode();
        ground = new Heightfield(valley);
        digs = new DigMap();

        TerrainBuilder terrain = new TerrainBuilder(valley, ground);
        world.attachChild(terrain.build(am, digs));
        world.attachChild(new PropBuilder(valley, ground, obstacles, am, digs).build(new TreeFactory(am)));
        world.attachChild(SkyAndWater.stream(am, valley, ground));
        world.attachChild(SkyAndWater.motes(am));
        grass = new GrassBuilder(valley, ground);
        world.attachChild(grass.build(am, digs));
        excavations = new Excavations(am, ground, digs);
        world.attachChild(excavations.node());
        coilGlow = new CoilGlow(terrain.turf(), grass.material(), excavations.earth());
        workbench = new Workbench(am, ground, obstacles, terrain.turf(), grass.material());
        world.attachChild(workbench.node());
        trenchSites = new TrenchSites(valley, ground, obstacles);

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
        shadows = new DirectionalLightShadowFilter(am, 2048, 3);
        shadows.setLight(sun);
        shadows.setLambda(0.72f);
        shadows.setShadowIntensity(0.52f);
        shadows.setShadowZExtend(SHADOW_RANGE);
        shadows.setShadowZFadeLength(25);
        shadows.setEdgeFilteringMode(EdgeFilteringMode.PCF8);
        shadows.setEdgesThickness(SHADOW_SOFTNESS);
        shadows.setRenderBackFacesShadows(false); // surfaces facing away are dark already; testing them only adds speckle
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
        workbench.update(tpf);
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

    public Workbench workbench() {
        return workbench;
    }

    /** Where the ground allows a trench. */
    public TrenchSites trenchSites() {
        return trenchSites;
    }

    /** Sets out a trench with pegs and string. Nobody walks across it from now on. */
    public TrenchWorks peg(TrenchSite site) {
        TrenchWorks works = new TrenchWorks(getApplication().getAssetManager(), ground, digs, excavations, site);
        obstacles.trench(site);
        world.attachChild(works.node());
        return works;
    }

    /**
     * Fills a trench in and lays the turf back, scuffed until next spring and with a faint scar after that.
     *
     * @param works its pegs and soil, if they were ever set out
     * @param fresh whether that happened this season
     */
    public void backfill(TrenchSite site, TrenchWorks works, boolean fresh) {
        if (works != null) {
            works.node().removeFromParent();
        }
        obstacles.fill(site);
        digs.fill(site, fresh);
    }

    /** Takes up the pegs and string of a trench nobody ever started. */
    public void unpeg(TrenchSite site, TrenchWorks works) {
        works.node().removeFromParent();
        obstacles.fill(site);
    }

    /** Lets every hole and patch in the meadow grow over. Open trenches stay open. */
    public void heal() {
        excavations.heal();
    }

    public CoilGlow coilGlow() {
        return coilGlow;
    }

    /** Baked image of the sky, shared with any other scene that wants matching reflections. */
    public LightProbe skyProbe() {
        return skyProbe;
    }

    /** Spends all the shadow detail within arm's reach, for looking closely at small things. */
    public void setCloseUp(boolean closeUp) {
        if (closeUp != this.closeUp) {
            this.closeUp = closeUp;
            shadows.setShadowZExtend(closeUp ? 2.4f : SHADOW_RANGE);
            shadows.setShadowZFadeLength(closeUp ? 0.6f : 25);
            shadows.setEdgesThickness(closeUp ? 5 : SHADOW_SOFTNESS);
            // Stabilising rounds the shadow map up to 20 m across: fine for a field, far too coarse for a coin.
            shadows.setEnabledStabilization(!closeUp);
        }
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
