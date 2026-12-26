package game.trench;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.input.InputManager;
import com.jme3.input.KeyInput;
import com.jme3.input.MouseInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.input.controls.MouseButtonTrigger;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Ray;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import game.GameSession;
import game.ModeState;
import game.artefact.Feature;
import game.artefact.Rarity;
import game.land.Part;
import game.audio.AudioState;
import game.player.DetectorState;
import game.player.ExcavationState;
import game.player.PlayerState;
import game.ui.HudState;
import game.ui.TrenchPanels;
import game.world.Noise;
import game.world.Shapes;
import game.world.TrenchSite;
import game.world.TrenchWorks;
import game.world.WorldState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Leaning over the edge of a trench and trowelling it down, one layer of soil at a time. */
public final class TrenchState extends BaseAppState implements ActionListener {
    /** Share of a layer that must be scraped away before the rest comes with it. */
    private static final float CLEAR_ENOUGH = 0.90f;
    private static final float TROWEL_RADIUS = 0.29f;
    /** Soil loosened per trowel-width of travel: about two passes over any one spot. */
    private static final float TROWEL_STRENGTH = 0.62f;
    private static final float LEAN_SECONDS = 0.9f;
    private static final float REACH = 3.2f;
    private static final float FOV = 58;
    /** Share of the top of something that must show before it is recognised. */
    private static final float PLAIN_TO_SEE = 0.72f;
    private static final float NEWS_SECONDS = 9;
    /** How long a question about filling in a trench stays open. */
    private static final float DOUBT_SECONDS = 9;
    /** How much higher a hearth or kiln stands on flagstones than on bare clay, in centimetres. */
    private static final int ON_FLOOR = 3;
    /** The same for a mosaic, so the flagstones round it never show through. */
    private static final int OVER_FLOOR = 2;

    private static final String USE = "trench.use";
    private static final String DIG = "trench.dig";

    /** A find on its way from the soil to the satchel. */
    private record Lift(Spatial model, Vector3f from, float size, float[] clock) {
    }

    private final Map<Trench, TrenchWorks> works = new LinkedHashMap<>();
    /** What each open trench cuts through, looked up once. */
    private final Map<Trench, List<Part>> cuts = new HashMap<>();
    private final List<Lift> lifts = new ArrayList<>();
    private final Vector2f lastCursor = new Vector2f();
    private ModeState mode;
    private PlayerState player;
    private DetectorState detector;
    private AudioState audio;
    private WorldState world;
    private GameSession session;
    private TrenchPanels panels;
    private Node root;
    private Node trowel;

    private Trench trench;
    private boolean leaning;
    private float lean; // 0 = in the field, 1 = over the trench
    private Vector3f eye;
    private boolean digging;
    private boolean clearing;
    private float scrapeLevel;
    private float crumbDebt;
    /** Something worth saying instead of the usual advice, for a while. */
    private String news = "";
    private float newsLeft;
    /** An unfinished trench the player may want filled in, and how long ago they were asked. */
    private Trench doubted;
    private float doubt;

    @Override
    protected void initialize(Application app) {
        mode = getState(ModeState.class);
        player = getState(PlayerState.class);
        detector = getState(DetectorState.class);
        audio = getState(AudioState.class);
        world = getState(WorldState.class);
        session = getState(GameSession.class);
        root = ((SimpleApplication) app).getRootNode();
        trowel = TrenchWorks.trowel(app.getAssetManager());
        panels = new TrenchPanels(app);
        session.trenches().onPegged(this::peg);
        session.trenches().onFilled(this::fill);

        InputManager in = app.getInputManager();
        in.addMapping(USE, new KeyTrigger(KeyInput.KEY_E));
        in.addMapping(DIG, new MouseButtonTrigger(MouseInput.BUTTON_LEFT));
        in.addListener(this, USE, DIG);
    }

    private void peg(Trench t) {
        TrenchWorks w = world.peg(t.site());
        works.put(t, w);
        if (t.isBegun()) {
            open(t, w);
        }
    }

    private void fill(Trench t) {
        TrenchWorks w = works.remove(t);
        if (t.isBackfilled()) {
            world.backfill(t.site(), w, t.filled() == session.season());
        } else {
            world.unpeg(t.site(), w);
        }
        cuts.remove(t);
        if (t == trench) {
            trench = null;
        }
    }

    private void open(Trench t, TrenchWorks w) {
        cuts.put(t, session.trenches().cuts(t));
        for (Part part : cuts.get(t)) {
            int top = part.depthCm();
            if (part.feature() == Feature.HEARTH || part.feature() == Feature.KILN || part.feature() == Feature.MOSAIC) { // on top of a floor, if there is one
                TrenchSite middle = part.frame();
                boolean floored = cuts.get(t).stream().anyMatch(p -> p.feature() == Feature.FLOOR && p.covers(middle.x(), middle.z()));
                top -= !floored ? 0 : part.feature() == Feature.MOSAIC ? OVER_FLOOR : ON_FLOOR;
            }
            w.mark(part.id(), make(part.feature()), part::distance, part.heading(t.site().x(), t.site().z()), top, part.baseCm());
            if (!part.feature().meshKey.isEmpty()) {
                int courses = part.feature() == Feature.ROAD ? 1 : w.courses(part.id(), part.feature().rise);
                for (TrenchSite stretch : part.stretches()) {
                    for (int course = 0; course < courses; course++) {
                        lay(part, stretch, course, t.site(), w);
                    }
                }
            }
        }
        w.open(t.layers());
    }

    private static TrenchWorks.Make make(Feature f) {
        return switch (f) {
            case RAMPART -> TrenchWorks.Make.BANK;
            case RUBBLE -> TrenchWorks.Make.SPILL;
            case DITCH -> TrenchWorks.Make.CUT;
            case MOSAIC, HEARTH, KILN, FLOOR -> TrenchWorks.Make.LAID;
            case WALL, FACING, ROAD -> TrenchWorks.Make.BUILT;
        };
    }

    /**
     * Fills a stretch of something with as many copies of its model as it takes, but only where this trench could show them.
     *
     * @param course counted from the top down
     */
    private void lay(Part part, TrenchSite axes, int course, TrenchSite site, TrenchWorks w) {
        Feature f = part.feature();
        float halfX = axes.halfX();
        int along = Math.max(1, Math.round(halfX / f.halfX));
        int across = Math.max(1, Math.round(part.half() / f.halfZ));
        float hx = halfX / along;
        float hz = part.half() / across;
        for (int i = 0; i < along; i++) {
            for (int j = 0; j < across; j++) {
                Vector2f p = axes.toWorld((2 * i + 1) * hx - halfX, (2 * j + 1) * hz - part.half());
                if (site.distance(p.x, p.y) > FastMath.sqrt(hx * hx + hz * hz)) {
                    continue;
                }
                Node model = new Node(part.id());
                model.attachChild(session.registry().feature(f));
                model.setLocalScale(hx / f.halfX, 1, hz / f.halfZ);
                boolean about = along * across > 1 && Noise.hash(i, j + 7 * course, part.id().hashCode()) < 0.5f; // so that no pattern repeats
                boolean turned = f != Feature.FACING && (about != (course % 2 == 1)); // the front of a rampart has only one good side
                w.plant(part.id(), model, site.toLocal(p.x, p.y), axes.yaw() - site.yaw() + (turned ? FastMath.PI : 0), course * f.rise);
            }
        }
    }

    /** The unfinished trench the player is standing at and looking into, or null. */
    public Trench withinReach() {
        Trench here = beside();
        return here == null || here.isFinished() ? null : here;
    }

    /** The open trench the player is standing at and looking into, finished or not, or null. */
    public Trench beside() {
        if (works.isEmpty() || !mode.isPlaying() || lean > 0.3f || !getState(ExcavationState.class).isIdle()) {
            return null;
        }
        Vector3f gaze = getState(ExcavationState.class).gazeOnGround(REACH);
        Vector3f feet = player.feet();
        for (Trench t : works.keySet()) {
            if (gaze != null && t.site().distance(gaze.x, gaze.z) < 0.25f && t.site().distance(feet.x, feet.z) < 1.8f) {
                return t;
            }
        }
        return null;
    }

    // --- filling in --------------------------------------------------------------------

    /**
     * Asks to fill in the trench the player is looking at. One that is not finished takes a second word, though
     * nothing is said of whether more lies in it. {@link ExcavationState} does the work.
     *
     * @return the trench to fill in now, or null
     */
    public Trench askToFill() {
        Trench here = beside();
        if (here == null || here.isFinished()) {
            return here;
        }
        if (here != doubted) {
            doubted = here;
            doubt = 0;
            getState(HudState.class).hint(here.isBegun()
                    ? "You haven't dug this one to the bottom. Fill it in anyway? Whatever soil is left stays as it is"
                    : "Take up the pegs? The turf is untouched, so your money comes back", DOUBT_SECONDS);
            return null;
        }
        if (doubt < 0.5f) { // the same tap twice is not an answer
            return null;
        }
        doubted = null;
        getState(HudState.class).hint("", 0);
        if (here.isBegun()) {
            return here;
        }
        session.trenches().takeUp(here);
        audio.coins();
        return null;
    }

    /** What the keys would do at the trench the player is looking at, or nothing. */
    public String prompt() {
        Trench here = beside();
        if (here == null) {
            return "";
        }
        if (here == doubted) {
            return here.isBegun() ? "[R] Yes, fill it in" : "[R] Yes, take them up";
        }
        return here.isFinished() ? "[R] Fill in the trench"
                : here.isBegun() ? "[E] Carry on digging   \u00b7   [R] Fill it in" : "[E] Start digging   \u00b7   [R] Take up the pegs";
    }

    public TrenchWorks works(Trench t) {
        return works.get(t);
    }

    @Override
    public void onAction(String name, boolean pressed, float tpf) {
        if (name.equals(USE)) {
            Trench here = pressed && mode.acceptsActions() ? withinReach() : null;
            if (here != null) {
                trench = here;
                mode.enterTrench();
            }
            return;
        }
        Vector2f cursor = getApplication().getInputManager().getCursorPosition();
        if (pressed && leaning && panels.overLeave(cursor)) {
            mode.leaveTrench();
            return;
        }
        digging = pressed && leaning;
        lastCursor.set(cursor);
    }

    @Override
    public void update(float tpf) {
        float dt = Math.min(tpf, 0.05f);
        doubt += dt;
        if (doubted != null && (doubt > DOUBT_SECONDS || beside() != doubted)) {
            doubted = null;
        }
        boolean wanted = mode.mode() == ModeState.Mode.TRENCH;
        if (wanted != leaning) {
            leaning = wanted;
            digging = false;
            detector.setStowed(leaning);
            if (leaning) {
                eye = works.get(trench).viewpoint(player.feet());
            }
        }
        float before = lean;
        lean = FastMath.clamp(lean + (leaning ? dt : -dt) / LEAN_SECONDS, 0, 1);
        if (lean > 0.12f) { // the bench decides otherwise
            detector.setOutOfSight(true);
        }
        float eased = lean * lean * (3 - 2 * lean);
        if (lean > 0) {
            moveCamera(eased);
        } else if (before > 0) {
            player.setLens(PlayerState.FOV);
        }
        carry(dt);
        if (trench == null) {
            return;
        }

        TrenchWorks here = works.get(trench);
        if (leaning && lean > 0.6f && !trench.isBegun()) {
            open(trench, here);
            here.burst();
            audio.dig(1);
            session.trenches().begin(trench);
        }
        if (clearing) {
            bare(here, dt);
        }
        newsLeft = leaning ? newsLeft - dt : 0;
        dig(here, dt);
        panels.update(tpf, eased, getApplication().getInputManager().getCursorPosition(),
                here.layer() < TrenchWorks.LAYERS ? Layer.values()[here.layer()] : null, here.isOpen() ? here.cleared() : 0, advice(here));
    }

    private void moveCamera(float eased) {
        Camera cam = getApplication().getCamera();
        Vector3f focus = works.get(trench).centre();
        Quaternion down = new Quaternion().lookAt(focus.subtract(eye), Vector3f.UNIT_Y);
        Quaternion look = cam.getRotation().clone();
        look.slerp(down, eased);
        cam.setLocation(cam.getLocation().clone().interpolateLocal(eye, eased));
        cam.setRotation(look);
        player.setLens(FastMath.interpolateLinear(eased, PlayerState.FOV, FOV));
    }

    // --- trowelling --------------------------------------------------------------------

    private void dig(TrenchWorks here, float dt) {
        Vector2f cursor = getApplication().getInputManager().getCursorPosition().clone();
        boolean ready = leaning && lean > 0.85f && !clearing && here.isOpen() && here.layer() < TrenchWorks.LAYERS && !panels.overLeave(cursor);
        Vector2f at = ready ? here.touch(rayThrough(cursor)) : null;
        boolean busy = digging && at != null && stroke(here, cursor);
        lastCursor.set(cursor);
        scrapeLevel = FastMath.interpolateLinear(1 - FastMath.exp((busy ? -20 : -9) * dt), scrapeLevel, busy ? 1 : 0);
        audio.trowel(Math.min(here.layer(), TrenchWorks.LAYERS - 1), scrapeLevel, dt);
        hold(here, at);
        if (ready && here.cleared() >= CLEAR_ENOUGH) {
            clearing = true;
            digging = false;
            // Settled before the last crumbs have fallen, so leaving now loses nothing.
            session.trenches().waiting(trench).forEach(l -> lift(here, l));
            int down = TrenchWorks.bottom(here.layer());
            uncover(cuts.get(trench).stream().filter(p -> p.depthCm() < down).toList());
            int pots = session.trenches().fitted();
            session.trenches().finishLayer(trench);
            audio.crumble();
            if (session.trenches().fitted() > pots) {
                tell("The broken edges fit! There is a pot in your journal");
            }
        } else if (busy) {
            uncover(cuts.get(trench).stream().filter(p -> here.bared(p.id()) >= PLAIN_TO_SEE).toList());
        }
    }

    private void uncover(List<Part> parts) {
        List<String> found = new ArrayList<>();
        for (Part p : parts) {
            String phrase = (session.trenches().isKnown(p) ? "more of " : "") + p.feature().phrase;
            if (session.trenches().uncover(trench, p) && !found.contains(phrase)) {
                found.add(phrase);
            }
        }
        if (!found.isEmpty()) {
            audio.reveal(Rarity.TREASURE);
            String things = found.size() == 1 ? found.get(0)
                    : String.join(", ", found.subList(0, found.size() - 1)) + " and " + found.get(found.size() - 1);
            tell("You have uncovered " + things + (found.stream().allMatch(f -> f.endsWith(Feature.RUBBLE.phrase)) ? ". Drawn in your journal, then lifted out of the way"
                    : ". Drawn in your journal, and left where it lies"));
        }
    }

    private void tell(String line) {
        news = line;
        newsLeft = NEWS_SECONDS;
    }

    /** Scrapes along the cursor's path since last frame, so quick strokes leave no gaps. */
    private boolean stroke(TrenchWorks here, Vector2f cursor) {
        if (cursor.distance(lastCursor) < 0.5f) {
            return false;
        }
        Vector2f from = here.touch(rayThrough(lastCursor));
        Vector2f to = here.touch(rayThrough(cursor));
        if (from == null || to == null) {
            return false;
        }
        float travelled = from.distance(to);
        int dabs = 1 + (int) (travelled / (TROWEL_RADIUS * 0.4f));
        float freed = 0;
        for (int i = 1; i <= dabs; i++) {
            freed += here.scrape(new Vector2f().interpolateLocal(from, to, i / (float) dabs), TROWEL_RADIUS,
                    TROWEL_STRENGTH * travelled / dabs / TROWEL_RADIUS);
        }
        here.show();
        crumbDebt += freed * 9;
        int crumbs = (int) Math.min(7, crumbDebt);
        crumbDebt -= crumbs;
        if (crumbs > 0) {
            here.crumbs(to, crumbs);
        }
        for (Trenches.Loose loose : session.trenches().waiting(trench)) {
            if (here.covering(loose.at()) < 0.30f) {
                lift(here, loose);
            }
        }
        return true;
    }

    /** The rest of the layer falls away, and the next one lies there in its own colour. */
    private void bare(TrenchWorks here, float dt) {
        if (here.settle(dt * 1.5f)) {
            clearing = false;
            here.nextLayer();
            audio.pat(here.layer());
        }
    }

    private Ray rayThrough(Vector2f cursor) {
        Camera cam = getApplication().getCamera();
        Vector3f near = cam.getWorldCoordinates(cursor, 0);
        return new Ray(near, cam.getWorldCoordinates(cursor, 0.9f).subtractLocal(near).normalizeLocal());
    }

    /** The trowel follows the cursor over the soil, handle towards the player. */
    private void hold(TrenchWorks here, Vector2f at) {
        if (at == null) {
            trowel.removeFromParent();
            return;
        }
        if (trowel.getParent() == null) {
            root.attachChild(trowel);
        }
        Vector3f tip = here.surface(at).addLocal(0, digging ? 0.004f : 0.05f, 0);
        Vector3f towards = eye.subtract(tip).setY(0).normalizeLocal().addLocal(getApplication().getCamera().getLeft().mult(-0.45f));
        towards.y = 0.42f;
        trowel.setLocalTranslation(tip);
        trowel.setLocalRotation(new Quaternion().lookAt(towards.normalizeLocal(), Vector3f.UNIT_Y));
    }

    // --- finds -------------------------------------------------------------------------

    /** Into the log at once; what follows is only for show. */
    private void lift(TrenchWorks here, Trenches.Loose loose) {
        float size = loose.specimen().definition().displaySize();
        Spatial model = session.registry().encrusted(loose.specimen(), size);
        Vector3f from = here.surface(loose.at());
        model.setLocalTranslation(from);
        root.attachChild(model);
        here.crumbs(loose.at(), 8);
        lifts.add(new Lift(model, from, size, new float[] {-0.7f * lifts.size()}));
        audio.pickup();
        session.trenches().take(trench, loose);
    }

    /** Up into the light one after another, a turn for a look, and away. */
    private void carry(float dt) {
        Camera cam = getApplication().getCamera();
        for (Lift lift : List.copyOf(lifts)) {
            float t = lift.clock[0] += dt;
            float rise = 1 - (float) Math.pow(1 - FastMath.clamp(t / 0.9f, 0, 1), 3);
            float away = FastMath.clamp((t - 1.9f) / 0.4f, 0, 1);
            Vector3f held = cam.getLocation().add(cam.getDirection().mult(0.20f + 2.6f * lift.size));
            Vector3f show = lift.from.clone().interpolateLocal(held, rise);
            show.interpolateLocal(cam.getLocation().add(cam.getLeft().mult(-0.3f)).addLocal(cam.getUp().mult(-0.5f)), away * away);
            lift.model.setLocalTranslation(show);
            lift.model.setLocalRotation(Shapes.yaw(player.yaw() + 0.6f + t * 2));
            lift.model.setLocalScale(lift.size * (1 - 0.8f * away));
            if (away >= 1) {
                lift.model.removeFromParent();
                lifts.remove(lift);
            }
        }
    }

    private String advice(TrenchWorks here) {
        if (newsLeft > 0) {
            return news;
        }
        if (here.layer() >= TrenchWorks.LAYERS) {
            return "Clean yellow clay. Nobody has ever set foot below this";
        }
        if (clearing) {
            return "The colour changes underfoot";
        }
        return "Hold the left button and trowel the soil away   \u00b7   Esc to leave";
    }

    @Override
    protected void cleanup(Application app) {
        app.getInputManager().removeListener(this);
        panels.dispose();
        trowel.removeFromParent();
    }

    @Override
    protected void onEnable() {
    }

    @Override
    protected void onDisable() {
    }
}
