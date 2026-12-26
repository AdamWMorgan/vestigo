package game.past;

import com.jme3.app.Application;
import com.jme3.app.state.BaseAppState;
import com.jme3.input.KeyInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import game.GameSession;
import game.ModeState;
import game.artefact.FindLog;
import game.audio.AudioState;
import game.mystery.Casebook;
import game.player.DetectorState;
import game.player.ExcavationState;
import game.ui.HudState;
import game.world.WorldState;

/**
 * Hold V, and the present slips away. What appears is worked out from the journal whenever that has grown, while
 * nobody is looking, so holding the key never waits for anything and nothing about it needs saving.
 */
public final class VisionState extends BaseAppState implements ActionListener {
    private static final String REMEMBER = "past.remember";
    /** Seconds to fade in, and out again. */
    private static final float SLIPPING = 1.9f;
    private static final float RETURNING = 1.2f;
    private static final Vector3f NOWHERE = new Vector3f(0, -100, 0);

    private final Age age = RomanAge.AGE;
    private ModeState mode;
    private DetectorState detector;
    private WorldState world;
    private GameSession session;
    private AudioState audio;
    private PastScene scene;
    private Glimpse glimpse;
    private Vision vision;
    private Node warmUp;
    private boolean held;
    private boolean told;
    private boolean away;
    private int known;
    private int discoveries = -1;
    private float along; // 0 = today, 1 = long ago

    @Override
    protected void initialize(Application app) {
        mode = getState(ModeState.class);
        detector = getState(DetectorState.class);
        world = getState(WorldState.class);
        session = getState(GameSession.class);
        audio = getState(AudioState.class);
        scene = new PastScene(app.getAssetManager(), session.registry(), world);
        glimpse = new Glimpse(session.registry(), age.figure(), world.ground(), world.past());
        app.getInputManager().addMapping(REMEMBER, new KeyTrigger(KeyInput.KEY_V));
        app.getInputManager().addListener(this, REMEMBER);
    }

    @Override
    public void onAction(String name, boolean pressed, float tpf) {
        held = pressed;
    }

    @Override
    public void update(float tpf) {
        if (along <= 0) {
            catchUp();
        }
        if (warmUp()) {
            return;
        }
        boolean dreaming = held && mode.isPlaying() && (along > 0 || getState(ExcavationState.class).isIdle());
        along = Math.clamp(along + (dreaming ? tpf / SLIPPING : -tpf / RETURNING), 0f, 1f);
        float blend = along * along * (3 - 2 * along);
        boolean gone = along > 0;
        if (gone || away) {
            world.setPast(blend, age.air());
            audio.past(blend, vision.sounds(), tpf);
            scene.update(tpf, blend, getApplication().getCamera().getLocation());
        }
        glimpse.update(tpf, dreaming && along >= 1, getApplication().getCamera(), vision);
        if (gone != away) {
            away = gone;
            mode.setDreaming(gone);
            detector.setStowed(gone);
            told |= gone;
        }
        if (along > 0.22f) {
            detector.setOutOfSight(true);
            world.setCoilPosition(NOWHERE);
        } else if (gone && !mode.isHandsFull()) {
            detector.setOutOfSight(false);
        }
    }

    /** Works the vision out again if the journal has grown since. */
    private void catchUp() {
        FindLog finds = session.finds();
        int now = 31 * finds.discoveries().hashCode() + finds.entries().size() - finds.uncleaned().size();
        for (Casebook.Case c : session.casebook().cases()) {
            now = 31 * now + (c.answer() == null ? 0 : (c.place() + c.answer().id()).hashCode());
        }
        if (vision != null && now == known) {
            return;
        }
        known = now;
        vision = new Vision(age, session.plan(), session.trenches(), finds, session.casebook(), world.ground(), world.valley());
        scene.show(vision);
        if (discoveries >= 0 && finds.discoveries().size() > discoveries && !told) {
            told = true;
            getState(HudState.class).hint("Hold V in the meadow, and let the present slip away", 9);
        }
        discoveries = finds.discoveries().size();
    }

    /** Shows everything once behind the title card, too faint to see, so that the first time costs nothing. */
    private boolean warmUp() {
        if (warmUp == null) {
            warmUp = new Node("Warm-up");
            Vector3f ahead = getApplication().getCamera().getLocation().add(getApplication().getCamera().getDirection().mult(3));
            Spatial wall = PastScene.stand(session.registry(), age.raisings().get(0).run().get(0), -9, 10, 1, 1);
            Spatial fire = scene.fire();
            warmUp.attachChild(wall);
            warmUp.attachChild(fire);
            warmUp.setLocalTranslation(ahead);
            world.past().attachChild(warmUp);
            world.setPast(0.002f, age.air());
            getApplication().getRenderManager().preloadScene(world.today());
            getApplication().getRenderManager().preloadScene(world.past());
            return true;
        }
        if (warmUp.getParent() != null) {
            warmUp.removeFromParent();
            world.setPast(0, null);
            return true;
        }
        return false;
    }

    @Override
    protected void cleanup(Application app) {
        app.getInputManager().removeListener(this);
        app.getInputManager().deleteMapping(REMEMBER);
        scene.dispose();
    }

    @Override
    protected void onEnable() {
    }

    @Override
    protected void onDisable() {
    }
}
