package game.ui;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.input.InputManager;
import com.jme3.input.KeyInput;
import com.jme3.input.MouseInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.input.controls.MouseButtonTrigger;
import com.jme3.math.Vector2f;
import com.jme3.renderer.Camera;
import com.jme3.scene.Node;
import game.FindArrows;
import game.GameSession;
import game.ModeState;
import game.artefact.BuriedArtefact;
import game.artefact.FindLog;
import game.audio.AudioState;
import game.player.PlayerState;
import game.trench.Trenches;
import game.world.Anomaly;
import game.world.Valley;
import game.world.WorldState;

import java.awt.Font;
import java.util.List;

/**
 * Unrolls the estate map, switches it to the aerial survey, and names whatever the cursor rests on. On the
 * survey, a click on something promising asks about a trench there.
 */
public final class MapState extends BaseAppState implements ActionListener {
    private static final String SURVEY = "map.survey";
    private static final String CLICK = "map.click";
    /** How far from a smudge a click may land, in metres: they are drawn vaguely, after all. */
    private static final float NEAR_ENOUGH = 3.5f;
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
    /** Picked out on the survey, or null. */
    private Anomaly picked;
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
        node.attachChild(sheet);
        node.attachChild(label);
        session.finds().onClean(this::learn);

        InputManager in = app.getInputManager();
        in.addMapping(SURVEY, new KeyTrigger(KeyInput.KEY_L));
        in.addMapping(CLICK, new MouseButtonTrigger(MouseInput.BUTTON_LEFT));
        in.addListener(this, SURVEY, CLICK);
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
        if (!pressed || !open) {
            return;
        }
        Vector2f at = cursor();
        if (name.equals(SURVEY) || EstateMap.SURVEY_BUTTON.contains(at.x, at.y)) {
            surveyed = !surveyed;
            picked = null;
            asking = false;
            getState(AudioState.class).page();
            paint();
        } else if (surveyed) {
            enquire(at);
        }
    }

    private void enquire(Vector2f at) {
        EstateMap.Enquiry enquiry = enquiry();
        if (asking) {
            asking = false;
            if (EstateMap.PAY_BUTTON.contains(at.x, at.y) && session.trenches().open(picked)) {
                getState(AudioState.class).coins();
            }
        } else if (enquiry != null && enquiry.canOpen() && EstateMap.ASK_BUTTON.contains(at.x, at.y)) {
            asking = true;
        } else {
            Vector2f spot = EstateMap.land(at.x, at.y);
            if (spot == null) {
                return;
            }
            Anomaly before = picked;
            picked = null;
            float nearest = NEAR_ENOUGH;
            for (Anomaly place : valley.zones().all()) {
                float away = place.distance(spot.x, spot.y);
                if (away < nearest) {
                    nearest = away;
                    picked = place;
                }
            }
            if (picked == before) {
                return;
            }
        }
        paint();
    }

    /** What the margin should say about the picked place. It has a name only once finds have given it one. */
    private EstateMap.Enquiry enquiry() {
        if (picked == null) {
            return null;
        }
        boolean known = EstateMap.certainty(picked, session.finds().entries()) >= 1;
        return new EstateMap.Enquiry(session.trenches().siteOf(picked), known ? picked.name() : null, session.trenches().in(picked),
                Trenches.PRICE, session.finds().purse(), asking);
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
            map = new EstateMap(valley, session.plan());
        }
        boolean wanted = mode.mode() == ModeState.Mode.MAP;
        if (wanted != open) {
            open = wanted;
            picked = null;
            asking = false;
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
            updateLabel();
        }
    }

    private boolean showsBuried() {
        FindArrows arrows = getState(FindArrows.class);
        return arrows != null && arrows.isShown();
    }

    private List<BuriedArtefact> buried() {
        return !arrowsShown ? List.of() : session.burials().all().stream().filter(b -> !b.isRecovered()).toList();
    }

    private void paint() {
        Camera cam = getApplication().getCamera();
        width = cam.getWidth();
        height = cam.getHeight();
        scale = Math.min(Style.scale(cam), Math.min(width / (EstateMap.W + 40f), height / (EstateMap.H + 40f)));
        arrowsShown = showsBuried();
        PlayerState player = getState(PlayerState.class);
        EstateMap.Enquiry enquiry = enquiry();
        sheet.paint(EstateMap.W, EstateMap.H, scale, g -> map.paint(g, surveyed, enquiry, session.trenches().all(), session.finds().discoveries(),
                session.finds().entries(), buried(), arrowsShown,
                getState(FindArrows.class) != null, player.feet(), player.yaw()));
        sheet.at((width - sheet.pixelWidth()) / 2f, (height - sheet.pixelHeight()) / 2f, 10);
    }

    private void updateLabel() {
        Vector2f at = cursor();
        float nearest = 14;
        String title = "";
        String detail = "";
        for (FindLog.Entry e : session.finds().entries()) {
            float away = at.distance(new Vector2f(EstateMap.mapX(e.x()), EstateMap.mapY(e.z()) - 11));
            if (e.isCleaned() && away < nearest) {
                nearest = away;
                title = e.definition().name();
                detail = e.specimen().condition().label + "  \u00b7  " + e.definition().era().label
                        + (e.isSold() ? "  \u00b7  Sold for " + Style.pounds(e.soldFor()) : "");
            }
        }
        for (EstateMap.Mark m : EstateMap.marks(session.finds().discoveries())) {
            float away = at.distance(new Vector2f(m.x(), m.y()));
            if (away < nearest) {
                nearest = away;
                title = m.feature().label;
                detail = "Uncovered in your trench, and left in the ground";
            }
        }
        for (BuriedArtefact b : buried()) {
            float away = at.distance(new Vector2f(EstateMap.mapX(b.x), EstateMap.mapY(b.z) - 9));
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
