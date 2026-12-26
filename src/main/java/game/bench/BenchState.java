package game.bench;

import com.jme3.app.Application;
import com.jme3.app.state.BaseAppState;
import com.jme3.input.InputManager;
import com.jme3.input.KeyInput;
import com.jme3.input.MouseInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.AnalogListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.input.controls.MouseAxisTrigger;
import com.jme3.input.controls.MouseButtonTrigger;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Ray;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import com.jme3.scene.Geometry;
import game.GameSession;
import game.ModeState;
import game.artefact.FindLog;
import game.artefact.Rarity;
import game.audio.AudioState;
import game.audio.Memory;
import game.player.DetectorState;
import game.player.ExcavationState;
import game.player.PlayerState;
import game.ui.BenchPanels;
import game.ui.HudState;
import game.world.DirtSpray;
import game.world.Workbench;
import game.world.WorldState;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Sitting down at the restoration bench: pick a muddy find, brush it clean, learn what it is. */
public final class BenchState extends BaseAppState implements ActionListener, AnalogListener {
    /** Share of the reachable surface that must be bare before the rest falls away. */
    private static final float CLEAN_ENOUGH = 0.90f;
    private static final float BRUSH_RADIUS = 0.19f;
    /** How far beside the cursor the bristles still catch, as a share of the window's height. */
    private static final float BRISTLE_SPREAD = 0.032f;
    /** Soil loosened per brush-width of travel: about two passes over any one spot. */
    private static final float BRUSH_STRENGTH = 0.36f;
    private static final float SIT_DOWN_SECONDS = 0.85f;
    private static final float FOV = 44;

    private static final String USE = "bench.use";
    private static final String BRUSH = "bench.brush";
    private static final String TURN = "bench.turn";
    private static final String LEFT = "bench.left";
    private static final String RIGHT = "bench.right";
    private static final String NEXT = "bench.next";
    private static final String CLOSER = "bench.closer";
    private static final String FURTHER = "bench.further";

    private final Map<FindLog.Entry, CleaningJob> jobs = new HashMap<>();
    private final Set<String> held = new HashSet<>();
    private final Vector2f lastCursor = new Vector2f();
    private ModeState mode;
    private PlayerState player;
    private DetectorState detector;
    private AudioState audio;
    private GameSession session;
    private Workbench bench;
    private DirtSpray dust;
    private BenchPanels panels;

    private boolean seated;
    private float sitting; // 0 = in the field, 1 = at the bench
    private CleaningJob job;
    private float settle; // time since the find was set down
    private float height;
    private float zoom = 1;
    private float zoomGoal = 1;
    private float sinceFinish;
    private boolean presenting;
    private boolean turnedOnce;
    private float scrubLevel;
    private float scrubClock;
    private float dustDebt;
    private float glow = 1;

    @Override
    protected void initialize(Application app) {
        mode = getState(ModeState.class);
        player = getState(PlayerState.class);
        detector = getState(DetectorState.class);
        audio = getState(AudioState.class);
        session = getState(GameSession.class);
        bench = getState(WorldState.class).workbench();
        dust = DirtSpray.fine(app.getAssetManager(), bench.surface());
        panels = new BenchPanels(app);

        InputManager in = app.getInputManager();
        in.addMapping(USE, new KeyTrigger(KeyInput.KEY_E));
        in.addMapping(BRUSH, new MouseButtonTrigger(MouseInput.BUTTON_LEFT));
        in.addMapping(TURN, new MouseButtonTrigger(MouseInput.BUTTON_RIGHT));
        in.addMapping(LEFT, new KeyTrigger(KeyInput.KEY_Q));
        in.addMapping(RIGHT, new KeyTrigger(KeyInput.KEY_E));
        in.addMapping(NEXT, new KeyTrigger(KeyInput.KEY_SPACE), new KeyTrigger(KeyInput.KEY_RETURN));
        in.addMapping(CLOSER, new MouseAxisTrigger(MouseInput.AXIS_WHEEL, false));
        in.addMapping(FURTHER, new MouseAxisTrigger(MouseInput.AXIS_WHEEL, true));
        in.addListener(this, USE, BRUSH, TURN, LEFT, RIGHT, NEXT, CLOSER, FURTHER);
    }

    /** True when the player is close to the bench, looking at it, with nothing else in hand. */
    public boolean isWithinReach() {
        Camera cam = getApplication().getCamera();
        return mode.isPlaying() && sitting < 0.3f && getState(ExcavationState.class).isIdle()
                && bench.isRegarded(cam.getLocation(), cam.getDirection());
    }

    // --- input -------------------------------------------------------------------------

    @Override
    public void onAction(String name, boolean pressed, float tpf) {
        if (!pressed) {
            held.remove(name);
            return;
        }
        if (name.equals(USE) && mode.acceptsActions() && isWithinReach()) {
            mode.enterBench();
            return;
        }
        if (!seated) {
            return;
        }
        Vector2f cursor = getApplication().getInputManager().getCursorPosition();
        if (name.equals(BRUSH) && panels.covers(cursor)) {
            press(panels.click(cursor));
        } else if (name.equals(NEXT)) {
            if (job != null && job.isFinished()) {
                press(session.finds().uncleaned().isEmpty() ? BenchPanels.Action.LEAVE : BenchPanels.Action.NEXT);
            }
        } else if (!name.equals(USE)) {
            held.add(name);
            lastCursor.set(cursor);
        }
    }

    @Override
    public void onAnalog(String name, float value, float tpf) {
        if (!seated || !(name.equals(CLOSER) || name.equals(FURTHER))) {
            return;
        }
        int step = name.equals(CLOSER) ? -1 : 1;
        if (panels.covers(getApplication().getInputManager().getCursorPosition())) {
            panels.scroll(step);
        } else {
            zoomGoal = FastMath.clamp(zoomGoal + step * 0.09f, 0.58f, 1.2f);
        }
    }

    private void press(BenchPanels.Action action) {
        List<FindLog.Entry> waiting = session.finds().uncleaned();
        switch (action) {
            case PICK -> {
                if (job == null || panels.picked() != job.entry) {
                    place(panels.picked());
                }
            }
            case NEXT -> {
                if (!waiting.isEmpty()) {
                    place(waiting.get(0));
                }
            }
            case LEAVE -> mode.leaveBench();
            case SHOP -> audio.page();
            case BUY -> {
                if (session.kit().buy(panels.chosen())) {
                    audio.coins();
                }
            }
            default -> {
            }
        }
    }

    // --- sitting down and getting up ---------------------------------------------------

    @Override
    public void update(float tpf) {
        float dt = Math.min(tpf, 0.05f);
        boolean wanted = mode.mode() == ModeState.Mode.BENCH;
        if (wanted != seated) {
            seated = wanted;
            if (seated) {
                sitDown();
            } else {
                getUp();
            }
        }
        sitting = FastMath.clamp(sitting + (seated ? dt : -dt) / SIT_DOWN_SECONDS, 0, 1);
        float eased = sitting * sitting * (3 - 2 * sitting);
        detector.setOutOfSight(sitting > 0.12f);
        getState(WorldState.class).setCloseUp(sitting > 0.35f);
        moveCamera(eased, dt);

        if (job != null) {
            settle += dt;
            if (seated) {
                turn(dt);
            }
            if (job.isFinished()) {
                present(dt);
            }
            rest(dt);
        }
        scrub(dt);
        float swell = job != null && job.isFinished() ? 0.75f * FastMath.exp(-sinceFinish * 0.9f) : 0;
        glow = FastMath.interpolateLinear(1 - FastMath.exp(-5 * dt), glow, 1 + 0.35f * eased + swell);
        bench.setGlow(glow);
        panels.update(tpf, eased, getApplication().getInputManager().getCursorPosition(), session.finds(), session.kit(),
                job == null ? null : job.entry, job == null ? 0 : job.cleaned(), this::percent, advice());
    }

    private void sitDown() {
        held.clear();
        zoomGoal = 1;
        detector.setStowed(true);
        List<FindLog.Entry> waiting = session.finds().uncleaned();
        if (job == null && !waiting.isEmpty()) {
            place(waiting.get(0));
        }
    }

    private void getUp() {
        held.clear();
        detector.setStowed(false);
        if (job != null && job.isFinished()) {
            putAway(); // cleaned finds go into the journal; half-done ones stay on the mat
        }
    }

    private void moveCamera(float eased, float dt) {
        if (eased <= 0) {
            return;
        }
        zoom = FastMath.interpolateLinear(1 - FastMath.exp(-9 * dt), zoom, zoomGoal);
        Camera cam = getApplication().getCamera();
        Vector3f mat = bench.matCentre();
        Vector3f eye = bench.toWorld(mat.add(0, 0.04f + 0.60f * zoom, 0.33f * zoom));
        Vector3f focus = bench.toWorld(mat.add(0, 0.055f, 0.005f));
        Quaternion down = new Quaternion().lookAt(focus.subtract(eye), Vector3f.UNIT_Y);
        Quaternion look = cam.getRotation().clone();
        look.slerp(down, eased);
        cam.setLocation(cam.getLocation().clone().interpolateLocal(eye, eased));
        cam.setRotation(look);
        player.setLens(FastMath.interpolateLinear(eased, PlayerState.FOV, FOV));
    }

    // --- the find on the mat -----------------------------------------------------------

    private void place(FindLog.Entry entry) {
        putAway();
        job = jobs.computeIfAbsent(entry, e -> new CleaningJob(e, session.registry().crusted(e.specimen())));
        job.model.soils().forEach(bench::lit);
        bench.surface().attachChild(job.node());
        settle = 0;
        sinceFinish = 0;
        presenting = false;
        height = job.restingHeight();
        zoomGoal = 1;
        audio.pat(1);
        rest(0);
    }

    private void putAway() {
        if (job == null) {
            return;
        }
        job.node().removeFromParent();
        job.model.soils().forEach(bench::unlit);
        if (job.isFinished()) {
            jobs.remove(job.entry);
        }
        job = null;
    }

    private int percent(FindLog.Entry entry) {
        CleaningJob j = jobs.get(entry);
        return j == null ? 0 : (int) (j.cleaned() * 100);
    }

    /** Right-drag rolls the find under the hand; Q and E spin it for those without a steady one. */
    private void turn(float dt) {
        Vector2f cursor = getApplication().getInputManager().getCursorPosition().clone();
        float right = 0;
        float down = 0;
        if (held.contains(TURN)) {
            right = (cursor.x - lastCursor.x) / getApplication().getCamera().getHeight() * 5.2f;
            down = -(cursor.y - lastCursor.y) / getApplication().getCamera().getHeight() * 5.2f;
        }
        right += ((held.contains(RIGHT) ? 1 : 0) - (held.contains(LEFT) ? 1 : 0)) * 2.4f * dt;
        if (right != 0 || down != 0) {
            presenting = false;
            turnedOnce |= Math.abs(right) + Math.abs(down) > 0.002f;
            Quaternion home = bench.facing().inverse();
            Camera cam = getApplication().getCamera();
            Quaternion roll = new Quaternion().fromAngleAxis(right, home.mult(cam.getUp()))
                    .mult(new Quaternion().fromAngleAxis(-down, home.mult(cam.getLeft())));
            job.pose.set(roll.mult(job.pose));
            job.pose.normalizeLocal();
        }
        if (!held.contains(BRUSH)) {
            lastCursor.set(cursor);
        }
    }

    /** Keeps the lowest point on the canvas however the find is turned; new finds are set down gently. */
    private void rest(float dt) {
        height = FastMath.interpolateLinear(1 - FastMath.exp(-14 * dt), height, job.restingHeight());
        float drop = Math.max(0, 1 - settle / 0.4f);
        Vector3f at = bench.matCentre().addLocal(0, height + 0.003f + 0.10f * drop * drop, 0);
        job.node().setLocalTranslation(at);
        job.node().setLocalRotation(job.pose);
    }

    /** Turned face up and swayed so the light runs over it, until the player takes hold again. */
    private void present(float dt) {
        sinceFinish += dt;
        if (sinceFinish < 0.7f) {
            job.mask.shake(dt * 2.4f);
            for (Geometry clod : job.looseClods()) {
                dust.pop(job.node().localToWorld(clod.getLocalTranslation(), null));
            }
            job.mask.flush();
        } else if (job.model.coat().getParent() != null) {
            job.model.coat().removeFromParent();
        }
        if (presenting) {
            Quaternion sway = Quaternion.IDENTITY.clone().fromAngleAxis(FastMath.sin(sinceFinish * 1.1f) * 0.32f, Vector3f.UNIT_Y);
            job.pose.slerp(CleaningJob.PRESENTED.mult(sway), 1 - FastMath.exp(-3.5f * dt));
        }
    }

    // --- brushing ----------------------------------------------------------------------

    private void scrub(float dt) {
        Vector2f cursor = getApplication().getInputManager().getCursorPosition().clone();
        CleaningJob.Contact contact = null;
        boolean busy = false;
        if (seated && sitting > 0.8f && job != null && !job.isFinished() && !panels.covers(cursor) && !held.contains(TURN)) {
            contact = touch(cursor);
            if (held.contains(BRUSH)) {
                busy = stroke(cursor, dt);
            }
        }
        if (held.contains(BRUSH)) {
            lastCursor.set(cursor);
        }
        scrubLevel = FastMath.interpolateLinear(1 - FastMath.exp((busy ? -22 : -9) * dt), scrubLevel, busy ? 1 : 0);
        audio.brush(scrubLevel, dt);
        moveBrush(contact, dt);
    }

    /** What the bristles meet at the cursor or, failing that, just beside it: thin pins need no steady aim. */
    private CleaningJob.Contact touch(Vector2f cursor) {
        CleaningJob.Contact hit = job.touch(rayThrough(cursor));
        float spread = BRISTLE_SPREAD * getApplication().getCamera().getHeight();
        for (int i = 0; hit == null && i < 12; i++) {
            float r = spread * (i < 4 ? 0.5f : 1);
            float a = FastMath.TWO_PI * i / (i < 4 ? 4 : 8);
            hit = job.touch(rayThrough(cursor.add(new Vector2f(r * FastMath.cos(a), r * FastMath.sin(a)))));
        }
        return hit;
    }

    private Ray rayThrough(Vector2f cursor) {
        Camera cam = getApplication().getCamera();
        Vector3f near = cam.getWorldCoordinates(cursor, 0);
        return new Ray(near, cam.getWorldCoordinates(cursor, 0.9f).subtractLocal(near).normalizeLocal());
    }

    /** Brushes along the cursor's path since last frame, so quick strokes leave no gaps. */
    private boolean stroke(Vector2f cursor, float dt) {
        float travelled = cursor.distance(lastCursor) / getApplication().getCamera().getHeight();
        if (travelled < 1e-4f) {
            return false;
        }
        int dabs = Math.min(10, 1 + (int) (travelled / 0.018f));
        float freed = 0;
        boolean touching = false;
        CleaningJob.Contact before = null;
        CleaningJob.Contact last = null;
        for (int i = 0; i <= dabs; i++) {
            CleaningJob.Contact c = touch(new Vector2f().interpolateLocal(lastCursor, cursor, i / (float) dabs));
            if (c != null) {
                touching = true;
                last = c;
                if (before != null) {
                    float widths = Math.min(1.5f, c.point().distance(before.point()) / BRUSH_RADIUS);
                    freed += job.brush(c, BRUSH_RADIUS, BRUSH_STRENGTH * widths);
                }
            }
            before = c;
        }
        job.mask.flush();
        if (last != null && freed > 0) {
            dustDebt += 1.2f + freed * 160;
            int flecks = (int) Math.min(9, dustDebt);
            dustDebt -= flecks;
            dust.brushed(job.node().localToWorld(last.point(), null), flecks);
        }
        for (Geometry clod : job.looseClods()) {
            dust.pop(job.node().localToWorld(clod.getLocalTranslation(), null));
            audio.crumble();
        }
        if (job.cleaned() >= CLEAN_ENOUGH) {
            reveal();
        }
        return touching;
    }

    private void reveal() {
        for (int i = 0; i < 14; i++) {
            Vector3f spot = job.mask.dirtySpot();
            if (spot != null) {
                dust.pop(job.node().localToWorld(spot, null));
            }
        }
        job.finish();
        presenting = true;
        sinceFinish = 0;
        held.remove(BRUSH);
        int pots = session.trenches().fitted();
        session.finds().clean(job.entry);
        boolean mended = session.trenches().fitted() > pots;
        audio.reveal(mended ? Rarity.RARE : job.entry.definition().rarity());
        Memory past = Memory.of(job.entry.definition().id());
        if (past != null) {
            audio.remember(past);
        }
        if (mended) {
            getState(HudState.class).hint("Those broken edges fit together. There is a pot in your journal");
        }
    }

    /** The brush follows the cursor over the find and otherwise lies in its corner. */
    private void moveBrush(CleaningJob.Contact contact, float dt) {
        if (contact == null) {
            bench.restBrush(1 - FastMath.exp(-6 * dt));
            return;
        }
        scrubClock += dt * scrubLevel;
        Quaternion home = bench.facing().inverse();
        Vector3f tip = job.node().getLocalRotation().mult(contact.point().mult(CleaningJob.SIZE)).addLocal(job.node().getLocalTranslation());
        Vector3f normal = job.node().getLocalRotation().mult(contact.normal());
        Vector3f towardsEye = home.mult(getApplication().getCamera().getDirection()).negateLocal();
        if (normal.dot(towardsEye) < 0) {
            normal.negateLocal();
        }
        Vector3f handle = normal.mult(0.7f).addLocal(0.75f + 0.16f * FastMath.sin(scrubClock * 24), 0.35f, 0.55f).normalizeLocal();
        Quaternion hold = new Quaternion();
        hold.lookAt(handle, towardsEye);
        hold.multLocal(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X)); // the handle is modelled along +y
        float lift = held.contains(BRUSH) ? 0.001f : 0.018f;
        bench.moveBrush(tip.addLocal(normal.mult(lift)), hold, 1 - FastMath.exp(-26 * dt));
    }

    private String advice() {
        if (job == null) {
            return session.finds().entries().isEmpty()
                    ? "Nothing to clean yet. Dig something up and bring it back."
                    : "All clean. Dig something up and bring it back.";
        }
        if (job.isFinished()) {
            return "";
        }
        if (!turnedOnce && job.cleaned() > 0.30f) {
            return "Drag with the right mouse button, or hold Q or E, to turn it over";
        }
        return "Hold the left button and brush   \u00b7   right-drag to turn   \u00b7   wheel to look closer   \u00b7   Esc to leave";
    }

    @Override
    protected void cleanup(Application app) {
        app.getInputManager().removeListener(this);
        panels.dispose();
    }

    @Override
    protected void onEnable() {
    }

    @Override
    protected void onDisable() {
    }
}
