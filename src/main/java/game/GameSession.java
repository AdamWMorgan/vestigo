package game;

import com.jme3.app.Application;
import com.jme3.app.state.BaseAppState;
import game.artefact.ArtefactCatalog;
import game.artefact.AssetRegistry;
import game.artefact.BurialField;
import game.artefact.FindLog;
import game.world.WorldState;

import java.util.logging.Logger;

/** What this particular afternoon holds: the buried finds, the journal, the models. */
public final class GameSession extends BaseAppState {
    private static final Logger LOG = Logger.getLogger(GameSession.class.getName());

    private final long seed;
    private BurialField burials;
    private FindLog finds;
    private AssetRegistry registry;

    GameSession(long seed) {
        this.seed = seed;
    }

    @Override
    protected void initialize(Application app) {
        WorldState world = getState(WorldState.class);
        ArtefactCatalog catalog = new ArtefactCatalog();
        burials = new BurialField(world.valley(), world.obstacles(), catalog, seed);
        finds = new FindLog(burials.all().size());
        registry = new AssetRegistry(app.getAssetManager(), catalog);
        LOG.info(() -> "Buried " + finds.total() + " finds (replay with --seed=" + seed + ")");
    }

    public BurialField burials() {
        return burials;
    }

    public FindLog finds() {
        return finds;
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
