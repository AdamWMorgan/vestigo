package game;

import com.jme3.app.Application;
import com.jme3.app.state.BaseAppState;
import game.artefact.ArtefactCatalog;
import game.artefact.AssetRegistry;
import game.artefact.BurialField;
import game.artefact.FindLog;
import game.land.LandPlan;
import game.notebook.Notebook;
import game.past.Age;
import game.player.Kit;
import game.trench.Trenches;
import game.world.WorldState;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

/** What this particular afternoon holds: the buried finds, the journal, the models, the detector's fittings. */
public final class GameSession extends BaseAppState {
    private static final Logger LOG = Logger.getLogger(GameSession.class.getName());

    private final long seed;
    private final List<Runnable> seasonListeners = new ArrayList<>();
    private final Notebook notebook = new Notebook();
    private long season;
    private ArtefactCatalog catalog;
    private BurialField burials;
    private FindLog finds;
    private AssetRegistry registry;
    private LandPlan plan;
    private Trenches trenches;
    private Kit kit;

    GameSession(long seed, long season) {
        this.seed = seed;
        this.season = season;
    }

    @Override
    protected void initialize(Application app) {
        WorldState world = getState(WorldState.class);
        catalog = new ArtefactCatalog();
        finds = new FindLog();
        kit = new Kit(finds);
        registry = new AssetRegistry(app.getAssetManager(), catalog, Age.pieces());
        plan = new LandPlan(world.valley(), catalog, seed);
        trenches = new Trenches(plan, world.valley().zones(), world.trenchSites(), catalog, finds);
        bury();
    }

    private void bury() {
        WorldState world = getState(WorldState.class);
        burials = new BurialField(world.valley(), world.obstacles(), catalog, seed, season);
        trenches.begin(season, burials);
        LOG.info(() -> "World ready (replay with --seed=" + seed + " --season=" + season + ")");
    }

    /**
     * The same land a year on: holes grown over, finished trenches filled in, and new things turned up.
     * All of it happens between two frames, and only then is anyone told, so nobody ever sees or saves half of it.
     */
    public void nextSeason() {
        trenches.backfill();
        getState(WorldState.class).heal(); // after that, so the turf has the winter to knit
        season++;
        bury();
        seasonListeners.forEach(Runnable::run);
    }

    /** Told once a new season is in place. Whatever was read from {@link #burials} before is out of date. */
    public void onSeason(Runnable listener) {
        seasonListeners.add(listener);
    }

    public long seed() {
        return seed;
    }

    public long season() {
        return season;
    }

    /** Ask again each time rather than keep it: every season has its own. */
    public BurialField burials() {
        return burials;
    }

    public FindLog finds() {
        return finds;
    }

    /** What lies buried for good, whatever the season. */
    public LandPlan plan() {
        return plan;
    }

    public Trenches trenches() {
        return trenches;
    }

    public Kit kit() {
        return kit;
    }

    /** Somebody else's, from before. */
    public Notebook notebook() {
        return notebook;
    }

    public AssetRegistry registry() {
        return registry;
    }

    @Override
    protected void cleanup(Application app) {
    }

    @Override
    protected void onEnable() {
    }

    @Override
    protected void onDisable() {
    }
}
