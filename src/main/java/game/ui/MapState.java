package game.ui;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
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
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import com.jme3.scene.Node;
import game.FindArrows;
import game.GameSession;
import game.ModeState;
import game.artefact.BuriedArtefact;
import game.artefact.FindLog;
import game.audio.AudioState;
import game.player.PlayerState;
import game.trench.Trench;
import game.trench.Trenches;
import game.world.Anomaly;
import game.world.TrenchSite;
import game.world.TrenchSites;
import game.world.Valley;
import game.world.WorldState;

import java.awt.Font;
import java.util.List;

/**
 * Unrolls the estate map, switches it to the aerial survey, and names whatever the cursor rests on. The wheel
 * looks closer and the right button slides the sheet. On the survey, dragging draws a trench: from then on it can
 * be moved, turned and paid for.
 */
public final class MapState extends BaseAppState implements ActionListener, AnalogListener {
    private static final String SURVEY = "map.survey";
    private static final String CLICK = "map.click";
    private static final String SLIDE = "map.slide";
    private static final String CLOSER = "map.closer";
    private static final String FURTHER = "map.further";
    private static final String TURN_LEFT = "map.turnleft";
    private static final String TURN_RIGHT = "map.turnright";
    /** How far outside a place a trench may lie, in metres, and still go by its name. */
    private static final float NEAR_ENOUGH = 3.5f;
    /** A trench drawn this close to another starts out in line with it. */
    private static final float NEIGHBOUR = 8;
    private static final float WHEEL = 1.35f;
    /** Design units the cursor must travel before a click becomes a drag. */
    private static final float DRAG = 4;
    private static final int SKETCH = 520;
    private static final float QUARTER = FastMath.HALF_PI;
    private static final int LABEL_W = 420;
    private static final int LABEL_H = 74;

    private final Node node = new Node("Estate map");
    private PaintedPanel sheet;
    private PaintedPanel label;
    private EstateMap map;
    private Valley valley;
    private ModeState mode;
    private GameSession session;
    private boolean open;
    private boolean surveyed;
    /** What the mouse is busy with. */
    private enum Drag {
        NONE, PRESSED, DRAWING, MOVING, TURNING, SLIDING
    }

    private Drag drag = Drag.NONE;
    private final Vector2f pressedAt = new Vector2f();
    /** Where on the land the drag began or, when moving, how far that was from the middle of the trench. */
    private Vector2f from;
    /** Which way the next trench is drawn, and how large it is if the player only clicks. */
    private float turn;
    private float sizeX = 4;
    private float sizeZ = 3;
    /** A trench drawn but not paid for, or null, and why it cannot go there, or null. */
    private TrenchSite drawn;
    private TrenchSites.Trouble trouble;
    /** An open trench picked out on the survey, or null. */
    private Trench picked;
    private PaintedPanel sketch;
    private String sketchPainted = "";
    /** Asked to open a trench there, and waiting to hear if that was meant. */
    private boolean asking;
    private boolean arrowsShown;
    private String labelPainted = "";
    private int width;
    private int height;
    private float scale;

    @Override
    protected void initialize(Application app) {
        mode = getState(ModeState.class);
        session = getState(GameSession.class);
        valley = getState(WorldState.class).valley();

        sheet = new PaintedPanel("Estate map", app.getAssetManager());
        label = new PaintedPanel("Map label", app.getAssetManager());
        label.setOpacity(0);
        sketch = new PaintedPanel("Trench sketch", app.getAssetManager());
        sketch.setOpacity(0);
        node.attachChild(sketch);
        node.attachChild(sheet);
        node.attachChild(label);
        session.finds().onClean(this::learn);

        InputManager in = app.getInputManager();
        in.addMapping(SURVEY, new KeyTrigger(KeyInput.KEY_L));
        in.addMapping(CLICK, new MouseButtonTrigger(MouseInput.BUTTON_LEFT));
        in.addMapping(SLIDE, new MouseButtonTrigger(MouseInput.BUTTON_RIGHT));
        in.addMapping(CLOSER, new MouseAxisTrigger(MouseInput.AXIS_WHEEL, false));
        in.addMapping(FURTHER, new MouseAxisTrigger(MouseInput.AXIS_WHEEL, true));
        in.addMapping(TURN_LEFT, new KeyTrigger(KeyInput.KEY_Q));
        in.addMapping(TURN_RIGHT, new KeyTrigger(KeyInput.KEY_E));
        in.addListener(this, SURVEY, CLICK, SLIDE, CLOSER, FURTHER, TURN_LEFT, TURN_RIGHT);
    }

    /** Back in the field, a word to say the map has something new on it. */
    private void learn(FindLog.Entry find) {
        List<FindLog.Entry> entries = session.finds().entries();
        List<FindLog.Entry> before = entries.stream().filter(e -> e != find).toList();
        String news = null;
        for (Anomaly place : valley.zones().all()) {
            if (EstateMap.certainty(place, entries) > EstateMap.certainty(place, before)) {
                if (EstateMap.certainty(place, entries) >= 1) {
                    news = "You can put a name to a corner of the estate map now. Press M to look";
                } else if (news == null) {
                    news = "Something is taking shape on the estate map. Press M to look";
                }
            }
        }
        if (news != null) {
            getState(HudState.class).hint(news);
        }
    }

    @Override
    public void onAction(String name, boolean pressed, float tpf) {
        if (!open) {
            return;
        }
        Vector2f at = cursor();
        if (!pressed) {
            if (name.equals(CLICK) || name.equals(SLIDE) && drag == Drag.SLIDING) {
                release();
            }
            return;
        }
        if (drag != Drag.NONE) {
            return; // one thing at a time
        }
        switch (name) {
            case CLOSER, FURTHER -> {
            }
            case SLIDE -> {
                if (EstateMap.onSheet(at.x, at.y)) {
                    drag = Drag.SLIDING;
                    pressedAt.set(at);
                }
            }
            case TURN_LEFT, TURN_RIGHT -> {
                if (drawn != null && !asking) {
                    turn(drawn.yaw() + (name.equals(TURN_LEFT) ? 1 : -1) * 5 * FastMath.DEG_TO_RAD);
                    paint();
                }
            }
            default -> {
                if (name.equals(SURVEY) || EstateMap.SURVEY_BUTTON.contains(at.x, at.y)) {
                    surveyed = !surveyed;
                    forget();
                    getState(AudioState.class).page();
                    paint();
                } else if (surveyed) {
                    press(at);
                }
            }
        }
    }

    @Override
    public void onAnalog(String name, float value, float tpf) {
        if (!open || drag != Drag.NONE) {
            return;
        }
        Vector2f at = cursor();
        if (map.zoom(at.x, at.y, name.equals(CLOSER) ? WHEEL : 1 / WHEEL)) {
            paint();
        }
    }

    private void forget() {
        drawn = null;
        trouble = null;
        picked = null;
        asking = false;
        drag = Drag.NONE;
    }

    // --- drawing a trench ----------------------------------------------------------------

    private void press(Vector2f at) {
        EstateMap.Enquiry enquiry = enquiry();
        if (asking) {
            asking = false;
            if (EstateMap.PAY_BUTTON.contains(at.x, at.y)) {
                Trench paid = session.trenches().open(drawn);
                if (paid != null) {
                    getState(AudioState.class).coins();
                    forget();
                    picked = paid;
                }
            }
            paint();
            return;
        }
        if (enquiry != null && enquiry.canOpen() && EstateMap.ASK_BUTTON.contains(at.x, at.y)) {
            asking = true;
            paint();
            return;
        }
        Vector2f spot = map.land(at.x, at.y);
        if (spot == null) {
            return;
        }
        pressedAt.set(at);
        from = spot;
        drag = Drag.PRESSED;
        if (drawn != null) {
            Vector2f knob = drawn.toWorld(drawn.halfX() + EstateMap.KNOB / map.metre(), 0);
            if (at.distance(new Vector2f(map.sheetX(knob.x), map.sheetY(knob.y))) < 13) {
                drag = Drag.TURNING;
            } else if (drawn.distance(spot.x, spot.y) < 3 / map.metre()) {
                drag = Drag.MOVING;
                from = spot.subtract(drawn.x(), drawn.z());
            }
        }
    }

    /** Follows the cursor for as long as the button is down. */
    private void follow() {
        Vector2f at = cursor();
        if (drag == Drag.SLIDING) {
            if (at.distance(pressedAt) > 0.5f) {
                map.slide(at.x - pressedAt.x, at.y - pressedAt.y);
                pressedAt.set(at);
                paint();
            }
            return;
        }
        Vector2f spot = map.land(at.x, at.y);
        if (drag == Drag.NONE || spot == null) {
            return;
        }
        if (drag == Drag.PRESSED && at.distance(pressedAt) > DRAG) {
            drag = Drag.DRAWING;
            picked = null;
            line(from);
        }
        switch (drag) {
            case DRAWING -> {
                Vector2f across = new TrenchSite("", from.x, from.y, turn).toLocal(spot.x, spot.y);
                float x = tenths(Math.abs(across.x), TrenchSites.LONGEST);
                float z = tenths(Math.abs(across.y), TrenchSites.LONGEST);
                if (x >= z) {
                    z = Math.min(z, TrenchSites.WIDEST);
                } else {
                    x = Math.min(x, TrenchSites.WIDEST);
                }
                sizeX = x;
                sizeZ = z;
                Vector2f middle = new TrenchSite("", from.x, from.y, turn)
                        .toWorld(Math.copySign(x / 2, across.x), Math.copySign(z / 2, across.y));
                propose(TrenchSite.drawn("", middle.x, middle.y, turn, x, z));
            }
            case MOVING -> propose(new TrenchSite("", spot.x - from.x, spot.y - from.y, drawn.yaw(), drawn.halfX(), drawn.halfZ()));
            case TURNING -> {
                if (spot.distance(new Vector2f(drawn.x(), drawn.z())) > 0.3f) {
                    turn(FastMath.atan2(drawn.z() - spot.y, spot.x - drawn.x()));
                }
            }
            default -> {
            }
        }
    }

    private void release() {
        if (drag == Drag.PRESSED) { // only a click: look at what is there, or lay one out ready made
            Trench there = session.trenches().at(from.x, from.y);
            picked = there;
            drawn = null;
            if (there == null) {
                line(from);
                propose(TrenchSite.drawn("", from.x, from.y, turn, sizeX, sizeZ));
            }
        }
        if (drag != Drag.NONE) {
            drag = Drag.NONE;
            paint();
        }
    }

    /** Lines the next trench up with the nearest one, so that two side by side meet squarely. */
    private void line(Vector2f spot) {
        float nearest = NEIGHBOUR;
        for (Trench t : session.trenches().all()) {
            float away = t.site().distance(spot.x, spot.y);
            if (away < nearest) {
                nearest = away;
                turn = t.site().yaw();
            }
        }
        // Of the four ways round that look alike, the one closest to level, so that sideways on the sheet stays sideways.
        turn -= Math.round(turn / QUARTER) * QUARTER;
    }

    private void turn(float yaw) {
        turn = yaw;
        if (sizeX < sizeZ) { // it is drawn from here on with its long side first
            float swap = sizeX;
            sizeX = sizeZ;
            sizeZ = swap;
        }
        propose(new TrenchSite("", drawn.x(), drawn.z(), yaw, drawn.halfX(), drawn.halfZ()));
    }

    private void propose(TrenchSite site) {
        drawn = site;
        trouble = session.trenches().trouble(site);
    }

    /** Whole tenths of a metre, and never too small to dig in. */
    private static float tenths(float metres, float most) {
        return Math.clamp(Math.round(metres * 10) / 10f, TrenchSites.SMALLEST, most);
    }

    /** Keeps the drawn trench on the map up to date, without painting the whole sheet again. */
    private void updateSketch() {
        float x = drawn == null ? 0 : map.sheetX(drawn.x());
        float y = drawn == null ? 0 : map.sheetY(drawn.z());
        boolean shown = drawn != null && EstateMap.onSheet(x, y);
        sketch.setOpacity(shown ? 1 : 0);
        if (!shown) {
            return;
        }
        String cost = Style.pounds(Trenches.price(drawn));
        String refused = trouble == null ? "" : trouble.brief;
        boolean knob = drag != Drag.DRAWING;
        float metre = map.metre();
        TrenchSite site = drawn;
        String state = site.yaw() + "/" + site.halfX() + "/" + site.halfZ() + "/" + refused + "/" + knob + "/" + metre + "/" + scale;
        if (!state.equals(sketchPainted)) {
            sketchPainted = state;
            sketch.paint(SKETCH, SKETCH, scale, g -> EstateMap.proposal(g, SKETCH, site, metre, cost, refused, knob));
        }
        Vector3f corner = sheet.getLocalTranslation();
        sketch.at(corner.x + (x - SKETCH / 2f) * scale, corner.y + (EstateMap.H - y - SKETCH / 2f) * scale, 12);
    }

    /** What the margin should say about the picked place. It has a name only once finds have given it one. */
    private EstateMap.Enquiry enquiry() {
        TrenchSite site = picked != null ? picked.site() : drawn;
        if (site == null) {
            return null;
        }
        String known = null;
        float nearest = NEAR_ENOUGH;
        for (Anomaly place : valley.zones().all()) {
            float away = place.distance(site.x(), site.z());
            if (away < nearest && EstateMap.certainty(place, session.finds().entries()) >= 1) {
                nearest = away;
                known = place.name();
            }
        }
        return new EstateMap.Enquiry(site, trouble, known, picked, session.trenches().isFamiliar(site), Trenches.price(site),
                session.finds().purse(), asking);
    }

    /** Mouse position in the sheet's own design units, from its top left corner. */
    private Vector2f cursor() {
        Vector2f c = getApplication().getInputManager().getCursorPosition();
        return new Vector2f((c.x - sheet.getLocalTranslation().x) / scale,
                EstateMap.H - (c.y - sheet.getLocalTranslation().y) / scale);
    }

    @Override
    public void update(float tpf) {
        if (map == null) { // by now any save has been restored
            map = new EstateMap(valley, session.plan(), getState(WorldState.class).years());
        }
        map.age(getState(WorldState.class).years());
        boolean wanted = mode.mode() == ModeState.Mode.MAP;
        if (wanted != open) {
            open = wanted;
            forget();
            map.wholeSheet();
            getState(AudioState.class).page();
            if (open) {
                ((SimpleApplication) getApplication()).getGuiNode().attachChild(node);
                paint();
            } else {
                node.removeFromParent();
            }
        }
        if (open) {
            Camera cam = getApplication().getCamera();
            if (cam.getWidth() != width || cam.getHeight() != height || arrowsShown != showsBuried()) {
                paint();
            }
            follow();
            updateSketch();
            updateLabel();
        }
    }

    private boolean showsBuried() {
        FindArrows arrows = getState(FindArrows.class);
        return arrows != null && arrows.isShown();
    }

    private List<BuriedArtefact> buried() {
        return !arrowsShown ? List.of() : session.buried().stream().filter(b -> !b.isRecovered()).toList();
    }

    private void paint() {
        Camera cam = getApplication().getCamera();
        width = cam.getWidth();
        height = cam.getHeight();
        scale = Math.min(Style.scale(cam), Math.min(width / (EstateMap.W + 40f), height / (EstateMap.H + 40f)));
        arrowsShown = showsBuried();
        PlayerState player = getState(PlayerState.class);
        EstateMap.Enquiry enquiry = enquiry();
        sheet.paint(EstateMap.W, EstateMap.H, scale, g -> map.paint(g, surveyed, session.people(), enquiry, session.trenches().all(), session.finds().discoveries(),
                session.finds().entries(), session.casebook().cases(), buried(), arrowsShown,
                getState(FindArrows.class) != null, player.feet(), player.yaw()));
        sheet.at((width - sheet.pixelWidth()) / 2f, (height - sheet.pixelHeight()) / 2f, 10);
    }

    private void updateLabel() {
        Vector2f at = cursor();
        float nearest = 14;
        String title = "";
        String detail = "";
        if (drag != Drag.NONE || !EstateMap.onSheet(at.x, at.y)) {
            nearest = 0; // hands full
        }
        for (FindLog.Entry e : session.finds().entries()) {
            float away = at.distance(new Vector2f(map.sheetX(e.x()), map.sheetY(e.z()) - 11));
            if (e.isCleaned() && away < nearest) {
                nearest = away;
                title = e.definition().name();
                detail = e.specimen().condition().label + "  \u00b7  " + e.definition().era().label
                        + (e.isSold() ? "  \u00b7  Sold for " + Style.pounds(e.soldFor()) : e.isReturned() ? "  \u00b7  Returned"
                        : e.isLeft() ? "  \u00b7  Left behind" : e.isKeepsake() ? "  \u00b7  Not for sale" : "");
            }
        }
        for (EstateMap.Mark m : map.marks(session.trenches().all(), session.finds().discoveries())) {
            float away = at.distance(new Vector2f(m.x(), m.y()));
            if (away < nearest) {
                nearest = away;
                title = m.feature().label;
                detail = "Uncovered in your trench, and left in the ground";
            }
        }
        for (BuriedArtefact b : buried()) {
            float away = at.distance(new Vector2f(map.sheetX(b.x), map.sheetY(b.z) - 9));
            if (away < nearest) {
                nearest = away;
                title = b.definition.name();
                detail = "Still buried, " + Math.round(b.depth * 100) + " cm down";
            }
        }
        label.setOpacity(title.isEmpty() ? 0 : 1);
        if (title.isEmpty()) {
            return;
        }
        String state = title + "/" + detail + "/" + scale;
        if (!state.equals(labelPainted)) {
            labelPainted = state;
            String name = title;
            String line = detail;
            label.paint(LABEL_W, LABEL_H, scale, g -> {
                Font bold = Style.snug(g, name, Style.font(Font.BOLD, 20), LABEL_W - 48);
                Style.card(g, LABEL_W, LABEL_H, 0.98f);
                Style.centred(g, Style.fit(g, name, bold, LABEL_W - 48), LABEL_W / 2f, 34, bold, Style.INK);
                Style.centred(g, line, LABEL_W / 2f, 55, Style.font(Font.ITALIC, 16), Style.FADED);
            });
        }
        Vector2f c = getApplication().getInputManager().getCursorPosition();
        float x = Math.max(0, Math.min(width - label.pixelWidth(), c.x - label.pixelWidth() / 2f));
        boolean below = c.y + 26 * scale + label.pixelHeight() > height;
        label.at(x, below ? c.y - 26 * scale - label.pixelHeight() : c.y + 26 * scale, 14);
    }

    @Override
    protected void cleanup(Application app) {
        app.getInputManager().removeListener(this);
        node.removeFromParent();
    }

    @Override
    protected void onEnable() {
    }

    @Override
    protected void onDisable() {
    }
}
