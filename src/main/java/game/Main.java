package game;

import com.jme3.app.LostFocusBehavior;
import com.jme3.app.SimpleApplication;
import com.jme3.audio.AudioListenerState;
import com.jme3.material.TechniqueDef;
import com.jme3.math.ColorRGBA;
import com.jme3.system.AppSettings;
import game.save.SaveSlot;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWVidMode;

import java.util.Arrays;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Vestigo: a cosy metal-detecting afternoon beside a Roman earthwork.
 *
 * <p>Options (pass with {@code gradlew run --args="..."}): {@code --fullscreen}, {@code --no-headbob} to
 * start with a steady view, {@code --new} to leave the saved land behind and start again. For test runs,
 * which never touch the save: {@code --seed=1234} for the same land every time, {@code --season=2} for
 * another year's finds in it, {@code --last-season} to start in the season the detector is handed on,
 * {@code --show-finds} to mark every find.
 */
public class Main extends SimpleApplication {
    private static final Logger LOG = Logger.getLogger(Main.class.getName());
    private static final Logger ENGINE_LOG = Logger.getLogger("com.jme3");
    private static final Logger ASSET_CONFIG_LOG = Logger.getLogger("com.jme3.asset.AssetConfig");

    private final long seed;
    private final long season;
    private final boolean lastSeason;
    private final boolean headBob;
    private final boolean showFinds;
    private final SaveSlot slot;

    /** @param slot where to restore from and save to, or null for a test run that does neither */
    public Main(long seed, long season, boolean lastSeason, boolean headBob, boolean showFinds, SaveSlot slot) {
        super(new AudioListenerState());
        this.seed = seed;
        this.season = season;
        this.lastSeason = lastSeason;
        this.headBob = headBob;
        this.showFinds = showFinds;
        this.slot = slot;
    }

    public static void main(String[] args) {
        // Java2D only paints UI images in memory, so AWT never needs a display of its own.
        System.setProperty("java.awt.headless", "true");
        ENGINE_LOG.setLevel(Level.WARNING);
        ASSET_CONFIG_LOG.setLevel(Level.SEVERE); // would mention the OGG loader we have no use for

        List<String> options = Arrays.asList(args);
        long seed = number(args, "--seed", System.nanoTime());
        long season = number(args, "--season", 1);
        boolean showFinds = options.contains("--show-finds");
        SaveSlot slot = null;
        boolean lastSeason = options.contains("--last-season");
        if (showFinds || lastSeason || options.stream().anyMatch(o -> o.startsWith("--seed") || o.startsWith("--season"))) {
            LOG.info("Test run: nothing will be loaded or saved");
        } else {
            slot = SaveSlot.open(options.contains("--new"));
            if (slot.saved() != null) {
                seed = slot.saved().seed();
                season = slot.saved().season();
            }
        }
        Main app = new Main(seed, season, lastSeason, !options.contains("--no-headbob"), showFinds, slot);
        app.setSettings(windowSettings(options.contains("--fullscreen")));
        app.setShowSettings(false);
        app.start();
    }

    private static long number(String[] args, String option, long otherwise) {
        for (String arg : args) {
            if (arg.startsWith(option + "=")) {
                try {
                    return Long.parseLong(arg.substring(option.length() + 1));
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException(option + " needs a whole number, got: " + arg);
                }
            }
        }
        return otherwise;
    }

    private static AppSettings windowSettings(boolean fullscreen) {
        AppSettings s = new AppSettings(true);
        s.setTitle("Vestigo");
        s.setRenderer(AppSettings.LWJGL_OPENGL32);
        s.setVSync(true);
        s.setGammaCorrection(true);
        s.setResizable(true);
        s.setUseJoysticks(false);
        int width = 1600;
        int height = 900;
        if (GLFW.glfwInit()) {
            GLFWVidMode screen = GLFW.glfwGetVideoMode(GLFW.glfwGetPrimaryMonitor());
            if (screen != null) {
                if (fullscreen) {
                    width = screen.width();
                    height = screen.height();
                    s.setFrequency(screen.refreshRate());
                } else {
                    height = Math.min(1080, Math.round(screen.height() * 0.80f));
                    width = Math.min(Math.round(height * 16 / 9f), Math.round(screen.width() * 0.92f));
                }
            }
        }
        s.setResolution(width, height);
        s.setWindowSize(width, height);
        s.setFullscreen(fullscreen);
        return s;
    }

    @Override
    public void simpleInitApp() {
        inputManager.deleteMapping(INPUT_MAPPING_EXIT); // Esc frees the cursor instead
        setLostFocusBehavior(LostFocusBehavior.Disabled);
        renderManager.setPreferredLightMode(TechniqueDef.LightMode.SinglePass);
        renderManager.setSinglePassLightBatchSize(4);
        viewPort.setBackgroundColor(ColorRGBA.Black);
        stateManager.attach(new LoadingState(seed, season, lastSeason, headBob, showFinds, slot));
    }

    @Override
    public void loseFocus() {
        super.loseFocus();
        ModeState mode = stateManager.getState(ModeState.class);
        if (mode != null && mode.isInitialized()) {
            mode.pause();
        }
    }
}
