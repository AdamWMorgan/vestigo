package game;

import com.jme3.app.Application;
import com.jme3.app.state.BaseAppState;
import game.artefact.ArtefactCatalog;
import game.artefact.AssetRegistry;
import game.artefact.BurialField;
import game.artefact.BuriedArtefact;
import game.artefact.FindLog;
import game.artefact.Specimen;
import game.land.LandPlan;
import game.mystery.Casebook;
import game.notebook.Notebook;
import game.past.Age;
import game.people.Keepsake;
import game.people.Keepsakes;
import game.people.People;
import game.people.Voice;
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
    private final Notebook notebook;
    private final People people;
    private long season;
    private ArtefactCatalog catalog;
    private BurialField burials;
    private Keepsakes keepsakes;
    private List<BuriedArtefact> buried = List.of();
    private boolean remembered;
    private FindLog finds;
    private AssetRegistry registry;
    private LandPlan plan;
    private Trenches trenches;
    private Casebook casebook;
    private Kit kit;

    /** @param lastSeason start in somebody's last season, for test runs */
    GameSession(long seed, long season, boolean lastSeason) {
        this.seed = seed;
        this.season = season;
        this.people = new People(seed, season, lastSeason);
        this.notebook = new Notebook(people);
    }

    @Override
    protected void initialize(Application app) {
        WorldState world = getState(WorldState.class);
        catalog = new ArtefactCatalog();
        finds = new FindLog();
        keepsakes = new Keepsakes(world.valley(), world.obstacles(), catalog, seed);
        notebook.onChange(() -> {
            if (remembered != notebook.isFinished()) {
                gather();
            }
        });
        kit = new Kit(finds);
        registry = new AssetRegistry(app.getAssetManager(), catalog, Age.pieces());
        plan = new LandPlan(world.valley(), catalog, seed);
        trenches = new Trenches(plan, world.valley().zones(), world.trenchSites(), catalog, finds);
        casebook = new Casebook(plan, world.valley().zones(), finds, people); // listens first, so that every save has its notes
        bury();
    }

    private void bury() {
        WorldState world = getState(WorldState.class);
        burials = new BurialField(world.valley(), world.obstacles(), catalog, seed, season);
        gather();
        LOG.info(() -> "World ready (replay with --seed=" + seed + " --season=" + season + ")");
    }

    /** Everything there is to find just now: what the season buried, and whatever was left here long enough ago. */
    public void gather() {
        remembered = notebook.isFinished();
        List<BuriedArtefact> all = new ArrayList<>(burials.all());
        all.addAll(keepsakes.audible(season, remembered, finds));
        buried = List.copyOf(all);
        trenches.begin(season, buried);
    }

    /**
     * The player leaves something behind and somebody new comes through the gate, with a new season. Like any
     * other new season it all happens at once, and is told once.
     *
     * @param legacy what is left, and where
     * @param lines  what the notebook will say about the one who is leaving
     * @param last   the last thing they wrote, or nothing
     */
    public void handOn(Legacy legacy, List<String> lines, String last, Voice next) {
        if (legacy.find() != null) {
            finds.leave(legacy.find());
        }
        keepsakes.leave(legacy.specimen(), Keepsakes.spot(getState(WorldState.class).valley(), legacy.x(), legacy.z()),
                legacy.x(), legacy.z(), season, people.all().size() - 1);
        people.handOn(lines, last, next, season + 1);
        nextSeason();
    }

    /** Whether somebody had dug this up before it was left, rather than bringing it with them. */
    public boolean wasFound(Keepsake keepsake) {
        return finds.entries().stream().anyMatch(e -> e.isLeft() && e.definition().id().equals(keepsake.specimen().definition().id())
                && e.specimen().grain() == keepsake.specimen().grain());
    }

    /** @param find the find being left, or null for something of the player's own */
    public record Legacy(Specimen specimen, FindLog.Entry find, float x, float z) {
    }

    /**
     * The same land a year on: holes grown over, finished trenches filled in, everything that stands there a
     * little older, and new things turned up.
     * All of it happens between two frames, and only then is anyone told, so nobody ever sees or saves half of it.
     */
    public void nextSeason() {
        trenches.backfill();
        getState(WorldState.class).heal(); // after that, so the turf has the winter to knit
        season++;
        getState(WorldState.class).age(season);
        bury();
        seasonListeners.forEach(Runnable::run);
    }

    /** Told once a new season is in place. Whatever was read from {@link #buried} before is out of date. */
    public void onSeason(Runnable listener) {
        seasonListeners.add(listener);
    }

    public long seed() {
        return seed;
    }

    public long season() {
        return season;
    }

    /** What the season itself put in the ground. {@link #buried} has everything. */
    public BurialField burials() {
        return burials;
    }

    /** Ask again each time rather than keep it: every season has its own, and more can join them. */
    public List<BuriedArtefact> buried() {
        return buried;
    }

    public Keepsakes keepsakes() {
        return keepsakes;
    }

    public People people() {
        return people;
    }

    public ArtefactCatalog catalog() {
        return catalog;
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

    /** What anyone has wondered about this land, and what they made of it. */
    public Casebook casebook() {
        return casebook;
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
