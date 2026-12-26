package game;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.app.state.AppStateManager;
import game.audio.AudioState;
import game.bench.BenchState;
import game.past.VisionState;
import game.player.DetectorState;
import game.player.ExcavationState;
import game.player.PlayerState;
import game.save.SaveSlot;
import game.save.SaveState;
import game.season.HandoverState;
import game.season.SeasonState;
import game.trench.TrenchState;
import game.ui.HudState;
import game.ui.JournalState;
import game.ui.MapState;
import game.ui.NotebookState;
import game.ui.PaintedPanel;
import game.ui.Style;
import game.world.WorldState;

/** Shows a title card for the moment it takes to raise the valley, then starts everything else. */
final class LoadingState extends BaseAppState {
    private final long seed;
    private final long season;
    private final boolean lastSeason;
    private final boolean headBob;
    private final boolean showFinds;
    private final SaveSlot slot;
    private PaintedPanel card;
    private int frames;

    /** @param slot where to restore from and save to, or null for a test run that does neither */
    LoadingState(long seed, long season, boolean lastSeason, boolean headBob, boolean showFinds, SaveSlot slot) {
        this.seed = seed;
        this.season = season;
        this.lastSeason = lastSeason;
        this.headBob = headBob;
        this.showFinds = showFinds;
        this.slot = slot;
    }

    @Override
    protected void initialize(Application app) {
        int w = app.getCamera().getWidth();
        int h = app.getCamera().getHeight();
        card = new PaintedPanel("Title", app.getAssetManager());
        card.paint(w, h, 1, g -> Style.titleCard(g, w, h));
        ((SimpleApplication) app).getGuiNode().attachChild(card);
    }

    @Override
    public void update(float tpf) {
        frames++;
        if (frames == 3) { // the card is definitely on screen by now
            AppStateManager states = getStateManager();
            // Order matters: each state may use the ones before it while initialising.
            states.attach(new ModeState());
            states.attach(new WorldState(seed, season));
            states.attach(new AudioState());
            states.attach(new GameSession(seed, season, lastSeason));
            states.attach(new PlayerState(headBob));
            states.attach(new DetectorState());
            states.attach(new ExcavationState());
            states.attach(new BenchState()); // after the player: it takes over the camera
            states.attach(new TrenchState()); // and so does this
            states.attach(new SeasonState());
            states.attach(new HandoverState());
            states.attach(new HudState());
            states.attach(new JournalState());
            states.attach(new MapState());
            states.attach(new VisionState()); // after the detector and the bench, which it puts out of sight
            states.attach(new NotebookState());
            if (showFinds) {
                states.attach(new FindArrows());
            }
            if (slot != null) {
                states.attach(new SaveState(slot));
            }
        } else if (frames > 8) {
            card.setOpacity(card.getOpacity() - Math.min(tpf, 0.05f) * 0.9f);
            if (card.getOpacity() <= 0) {
                getStateManager().detach(this);
            }
        }
    }

    @Override
    protected void cleanup(Application app) {
        card.removeFromParent();
    }

    @Override
    protected void onEnable() {
    }

    @Override
    protected void onDisable() {
    }
}
