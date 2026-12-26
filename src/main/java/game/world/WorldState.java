package game.world;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.asset.AssetManager;
import com.jme3.environment.EnvironmentProbeControl;
import com.jme3.light.DirectionalLight;
import com.jme3.light.LightProbe;
import com.jme3.material.MatParamOverride;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.post.FilterPostProcessor;
import com.jme3.post.filters.BloomFilter;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.shader.VarType;
import com.jme3.shadow.DirectionalLightShadowFilter;
import com.jme3.shadow.EdgeFilteringMode;

/** Raises the valley: terrain, flora, props, sky, sunlight and atmosphere. */
public final class WorldState extends BaseAppState {
    private static final float SHADOW_RANGE = 95;
    private static final int SHADOW_SOFTNESS = 7;
    private static final float SHADOW = 0.52f;
    private static final float PAST_SHADOW = 0.34f;
    /** The present is gone altogether by this point of the blend. */
    private static final float GONE = 0.85f;

    private final Valley valley;
    private final long seed;
    private final long season;
    private final Obstacles obstacles = new Obstacles();
    private final Node world = new Node("World");
    private final Trodden trodden = new Trodden();
    private Node recent;
    private Node past;
    private DirectionalLight sun;
    private HazeFilter haze;
    private GradeFilter grade;
    /** What the whole world is told while it shows another age. Switched off, they cost nothing. */
    private final MatParamOverride[] air = {
        new MatParamOverride(VarType.Float, "Past", 0f), new MatParamOverride(VarType.Vector4, "PastMist", null),
        new MatParamOverride(VarType.Vector4, "PastGlow", null)};
    /** And while the light is not the ordinary light, for either reason. */
    private final MatParamOverride[] light = {
        new MatParamOverride(VarType.Vector4, "SunColor", null), new MatParamOverride(VarType.Vector4, "SkyAmbient", null),
        new MatParamOverride(VarType.Vector4, "GroundAmbient", null), new MatParamOverride(VarType.Vector3, "SunDir", null)};
    private boolean evening;
    private final MatParamOverride going = new MatParamOverride(VarType.Vector2, "Fade", null);
    private final MatParamOverride coming = new MatParamOverride(VarType.Vector2, "Fade", null);
    private final Vector3f coil = new Vector3f(0, -100, 0);

    private Heightfield ground;
    private GrassBuilder grass;
    private DigMap digs;
    private TrenchSites trenchSites;
    private Excavations excavations;
    private CoilGlow coilGlow;
    private Workbench workbench;
    private PropBuilder props;
    private Years years;
    private EnvironmentProbeControl skyProbe;
    private DirectionalLightShadowFilter shadows;
    private boolean closeUp;
    private FilterPostProcessor atmosphere;

    /** @param season how old the valley looks to begin with */
    public WorldState(long seed, long season) {
        this.seed = seed;
        this.season = season;
        valley = new Valley(seed);
    }

    /** Lets the valley grow as old as it is in this season: trees, wall, gate, hedge and bench. Nothing buried minds. */
    public void age(long season) {
        years = new Years(valley, props.bushes(), seed, season);
        props.age(years);
        workbench.age(years.bench());
    }

    /** What has changed in the valley by now. */
    public Years years() {
        return years;
    }

    @Override
    protected void initialize(Application app) {
        AssetManager am = app.getAssetManager();
        Node root = ((SimpleApplication) app).getRootNode();
        ground = new Heightfield(valley);
        digs = new DigMap();

        TerrainBuilder terrain = new TerrainBuilder(valley, ground);
        world.attachChild(terrain.build(am, digs));
        props = new PropBuilder(valley, ground, obstacles, am, digs);
        TreeFactory flora = new TreeFactory(am);
        world.attachChild(props.build(flora));
        recent = props.recent();
        world.attachChild(recent);
        past = new Node("Past");
        Node oldWood = props.oldWood(flora);
        past.attachChild(oldWood);
        world.attachChild(past);
        world.attachChild(SkyAndWater.stream(am, valley, ground));
        world.attachChild(SkyAndWater.motes(am));
        grass = new GrassBuilder(valley, ground);
        world.attachChild(grass.build(am, digs));
        excavations = new Excavations(am, ground, digs);
        recent.attachChild(excavations.node());
        terrain.turf().setTexture("Trodden", trodden.texture());
        grass.material().setTexture("Trodden", trodden.texture());
        var oldTurf = OldTurf.of(valley);
        terrain.turf().setTexture("OldTurf", oldTurf);
        grass.material().setTexture("OldTurf", oldTurf);
        coilGlow = new CoilGlow(terrain.turf(), grass.material(), excavations.earth());
        workbench = new Workbench(am, ground, obstacles, terrain.turf(), grass.material());
        recent.attachChild(workbench.node());
        obstacles.settle();
        age(season);
        trenchSites = new TrenchSites(valley, ground, obstacles, this::years);

        Geometry sky = SkyAndWater.sky(am);
        world.attachChild(sky);
        root.attachChild(world);

        // PBR objects (detector, finds, future .glb models) see the same sun plus a baked sky probe.
        sun = new DirectionalLight(Daylight.SUN_DIR.negate(), Daylight.SUN.clone());
        root.addLight(sun);
        EnvironmentProbeControl.tagGlobal(sky);
        skyProbe = new EnvironmentProbeControl(am, 128);
        root.addControl(skyProbe);

        atmosphere = new FilterPostProcessor(am);
        atmosphere.setNumSamples(4);
        shadows = new DirectionalLightShadowFilter(am, 2048, 3);
        shadows.setLight(sun);
        shadows.setLambda(0.72f);
        shadows.setShadowIntensity(SHADOW);
        shadows.setShadowZExtend(SHADOW_RANGE);
        shadows.setShadowZFadeLength(25);
        shadows.setEdgeFilteringMode(EdgeFilteringMode.PCF8);
        shadows.setEdgesThickness(SHADOW_SOFTNESS);
        shadows.setRenderBackFacesShadows(false); // surfaces facing away are dark already; testing them only adds speckle
        atmosphere.addFilter(shadows);
        haze = new HazeFilter();
        atmosphere.addFilter(haze);
        BloomFilter bloom = new BloomFilter(BloomFilter.GlowMode.Scene);
        bloom.setDownSamplingFactor(2);
        bloom.setExposurePower(3.2f);
        bloom.setExposureCutOff(0.45f);
        bloom.setBlurScale(1.8f);
        bloom.setBloomIntensity(0.55f);
        atmosphere.addFilter(bloom);
        grade = new GradeFilter();
        atmosphere.addFilter(grade);
        app.getViewPort().addProcessor(atmosphere);

        for (MatParamOverride o : air) {
            world.addMatParamOverride(o);
        }
        for (MatParamOverride o : light) {
            world.addMatParamOverride(o);
        }
        recent.addMatParamOverride(going);
        oldWood.addMatParamOverride(coming);
        setPast(0, null);
    }

    /**
     * Lets the present slip away. The ground keeps its shape and everything solid stays solid.
     *
     * @param blend 0 for today, 1 for the other age
     */
    public void setPast(float blend, Air then) {
        boolean today = blend <= 0;
        for (MatParamOverride o : air) {
            o.setEnabled(!today);
        }
        going.setEnabled(!today);
        coming.setEnabled(!today && blend < 1);
        past.setCullHint(today ? Spatial.CullHint.Always : Spatial.CullHint.Inherit);
        recent.setCullHint(blend < GONE ? Spatial.CullHint.Inherit : Spatial.CullHint.Always);
        haze.past(blend, then);
        grade.past(blend, then);
        // Shadows can't dissolve, so they thin out while everything changes places.
        float changing = 4 * blend * (1 - blend);
        shadows.setShadowIntensity(FastMath.interpolateLinear(blend, SHADOW, PAST_SHADOW) * (1 - 0.75f * changing));
        light(blend, then);
        workbench.setPresence(1 - blend);
        if (!today) {
            Object[] values = {blend, then.mist(), then.glow()};
            for (int i = 0; i < air.length; i++) {
                air[i].setValue(values[i]);
            }
            going.setValue(new Vector2f(blend / GONE, 1));
            coming.setValue(new Vector2f(blend, -1));
        }
    }

    /** The present may be in its last evening. The past has a light of its own, the same for everyone. */
    private void light(float blend, Air then) {
        ColorRGBA shine = evening ? Daylight.EVENING_SUN : Daylight.SUN;
        ColorRGBA sky = evening ? Daylight.EVENING_SKY : Daylight.SKY_AMBIENT;
        ColorRGBA below = evening ? Daylight.EVENING_GROUND : Daylight.GROUND_AMBIENT;
        Vector3f towards = evening ? Daylight.EVENING_DIR : Daylight.SUN_DIR;
        if (blend > 0) {
            shine = between(shine, then.sun(), blend);
            sky = between(sky, then.sky(), blend);
            below = between(below, then.ground(), blend);
            towards = new Vector3f().interpolateLocal(towards, Daylight.SUN_DIR, blend).normalizeLocal();
        }
        Object[] values = {shine, sky, below, towards};
        for (int i = 0; i < light.length; i++) {
            light[i].setEnabled(evening || blend > 0);
            light[i].setValue(values[i]);
        }
        sun.setColor(shine.clone());
        sun.setDirection(towards.negate());
        haze.sun(towards);
        grade.evening(evening ? 1 - blend : 0);
    }

    /** Lower, longer light, for as long as somebody's last season runs. */
    public void setEvening(boolean evening) {
        if (evening != this.evening) {
            this.evening = evening;
            setPast(0, null);
        }
    }

    private static ColorRGBA between(ColorRGBA a, ColorRGBA b, float blend) {
        return new ColorRGBA().interpolateLocal(a, b, blend);
    }

    /** Whatever stood here long ago goes under this node. It is only drawn while the past shows. */
    public Node past() {
        return past;
    }

    /** Everything that goes when the past comes. */
    public Node today() {
        return recent;
    }

    public Trodden trodden() {
        return trodden;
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
        recent.attachChild(works.node());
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
