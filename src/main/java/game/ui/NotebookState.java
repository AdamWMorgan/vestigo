package game.ui;

import com.jme3.app.Application;
import com.jme3.app.state.BaseAppState;
import game.GameSession;
import game.ModeState;
import game.artefact.FindLog;
import game.audio.AudioState;
import game.notebook.Notebook;
import game.trench.Trench;
import game.trench.Trenches;
import game.world.Excavations;
import game.world.WorldState;

/**
 * Notices the quiet firsts that loosen a page of the old notebook, and picks a calm moment to say so. It works from
 * what has already happened, so an old save gets the pages it has earned, one at a time like any other.
 */
public final class NotebookState extends BaseAppState {
    /** Seconds of walking about between one page and the next, however many are ready. */
    private static final float BETWEEN = 120;
    /** And before the first page of a visit. */
    private static final float SETTLING = 60;

    private Notebook notebook;
    private GameSession session;
    private ModeState mode;
    private float untilPage = SETTLING;
    private float untilLook;

    @Override
    protected void initialize(Application app) {
        session = getState(GameSession.class);
        notebook = session.notebook();
        mode = getState(ModeState.class);
    }

    @Override
    public void update(float tpf) {
        if (mode.isDreaming()) {
            notebook.happened(Notebook.Moment.REMEMBERED);
        }
        if (!mode.acceptsActions()) {
            return;
        }
        untilPage -= tpf;
        untilLook -= tpf;
        if (untilLook > 0) {
            return;
        }
        untilLook = 1;
        look();
        HudState hud = getState(HudState.class);
        if (!hud.isQuiet()) {
            return;
        }
        if (!notebook.isNoticed()) {
            notebook.notice();
            hud.hint("There's an old notebook in the bag with the detector. It isn't yours.", 7);
        } else if (untilPage < 0 && notebook.isLoosening()) {
            untilPage = BETWEEN;
            notebook.loosen();
            getState(AudioState.class).page();
            hud.hint("Another page of the old notebook has come unstuck.", 6);
        }
    }

    private void look() {
        FindLog finds = session.finds();
        Trenches trenches = session.trenches();
        when(finds.entries().stream().anyMatch(FindLog.Entry::isCleaned), Notebook.Moment.CLEANED);
        when(finds.entries().stream().anyMatch(FindLog.Entry::isSold), Notebook.Moment.SOLD);
        when(finds.entries().stream().anyMatch(FindLog.Entry::isReturned), Notebook.Moment.RETURNED);
        when(getState(WorldState.class).excavations().dug().stream().anyMatch(Excavations.Pit::isRefilled)
                || trenches.all().stream().anyMatch(Trench::isBackfilled), Notebook.Moment.REFILLED);
        when(trenches.all().stream().anyMatch(this::wasEmpty), Notebook.Moment.EMPTY_TRENCH);
        when(!finds.discoveries().isEmpty(), Notebook.Moment.UNCOVERED);
        when(!trenches.pots().isEmpty(), Notebook.Moment.MENDED);
        when(getState(WorldState.class).valley().zones().all().stream()
                .anyMatch(place -> EstateMap.certainty(place, finds.entries()) >= 1), Notebook.Moment.NAMED);
        notebook.turned(session.season());
    }

    private void when(boolean happened, Notebook.Moment moment) {
        if (happened) {
            notebook.happened(moment);
        }
    }

    /** Dug to the bottom, and nothing to show for it. */
    private boolean wasEmpty(Trench trench) {
        return trench.isFinished()
                && session.finds().entries().stream().noneMatch(e -> !e.layer().isEmpty() && trench.site().distance(e.x(), e.z()) <= 0.5f)
                && session.finds().discoveries().stream().noneMatch(d -> d.trenches().contains(trench.site().name()));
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
