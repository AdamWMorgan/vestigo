package game.ui;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.asset.AssetManager;
import com.jme3.renderer.Camera;
import com.jme3.scene.Node;
import game.GameSession;
import game.ModeState;
import game.artefact.ArtefactDefinition;
import game.artefact.FindLog;
import game.artefact.MaterialClass;
import game.bench.BenchState;
import game.player.DetectorState;
import game.player.ExcavationState;
import game.player.PlayerState;
import game.season.HandoverState;
import game.season.SeasonState;
import game.trench.Layer;
import game.trench.TrenchState;
import game.world.WorldState;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/** Everything drawn over the meadow while walking: detector plate, crosshair, hints, find cards. */
public final class HudState extends BaseAppState {
    private static final int PLATE_W = 500;
    private static final int PLATE_H = 134;
    private static final int CARD_W = 470;
    private static final int CARD_H = 214;
    private static final int HINT_W = 860;
    private static final int HINT_H = 62;
    private static final int PROMPT_W = 480;
    private static final int PROMPT_H = 44;
    private static final float CARD_SECONDS = 6.5f;
    private static final String WELCOME = "WASD to walk   \u00b7   mouse to look   \u00b7   follow the beeps, then press E or click to dig";

    private final Node node = new Node("HUD");
    private PaintedPanel plate;
    private PaintedPanel tally;
    private PaintedPanel dot;
    private PaintedPanel ring;
    private PaintedPanel hint;
    private PaintedPanel prompt;
    private PaintedPanel card;
    private PaintedPanel pause;
    private ItemPreview portrait;
    private ModeState mode;
    private DetectorState detector;
    private PlayerState player;
    private GameSession session;
    private int width;
    private int height;
    private float scale;
    private String platePainted = "";
    private String hintPainted = "";
    private String promptPainted = "";
    private String tallyPainted;
    private String hintText = WELCOME;
    private float hintTime = 14;
    private float cardAge = 99;
    private boolean taughtPinpoint;
    private boolean taughtJournal;
    private FindLog.Entry cardEntry;

    @Override
    protected void initialize(Application app) {
        mode = getState(ModeState.class);
        detector = getState(DetectorState.class);
        player = getState(PlayerState.class);
        session = getState(GameSession.class);
        AssetManager am = app.getAssetManager();
        plate = add(new PaintedPanel("Detector plate", am));
        tally = add(new PaintedPanel("Tally", am));
        dot = add(new PaintedPanel("Crosshair", am));
        ring = add(new PaintedPanel("Pinpoint ring", am));
        hint = add(new PaintedPanel("Hint", am));
        card = add(new PaintedPanel("Find card", am));
        pause = add(new PaintedPanel("Pause", am));
        prompt = add(new PaintedPanel("Prompt", am));
        prompt.setOpacity(0);
        hint.setOpacity(0);
        card.setOpacity(0);
        portrait = new ItemPreview("Find portrait", app, getState(WorldState.class).skyProbe());
        node.attachChild(portrait.picture());
        ((SimpleApplication) app).getGuiNode().attachChild(node);
        session.finds().onFind(this::present);
        session.finds().onClean(entry -> {
            taughtJournal = true; // they have found the bench by themselves
            if (entry == cardEntry) {
                cardAge = CARD_SECONDS + 1;
            }
        });
        layout(app.getCamera());
    }

    private PaintedPanel add(PaintedPanel p) {
        node.attachChild(p);
        return p;
    }

    /** Shows a short line of advice for a few seconds. */
    public void hint(String text) {
        hint(text, 4.5f);
    }

    public void hint(String text, float seconds) {
        hintText = text;
        hintTime = seconds;
    }

    /** Nothing on screen asking to be read or dug: a good moment to mention something else. */
    public boolean isQuiet() {
        return hintTime < -2 && cardAge > CARD_SECONDS && detector.diggable() == null;
    }

    private void present(FindLog.Entry entry) {
        cardEntry = entry;
        taughtJournal |= session.finds().kinds() > 0; // an old hand, perhaps from an earlier visit
        hintTime = 0;
        cardAge = 0;
        paintCard();
        portrait.show(session.registry().encrusted(entry.specimen(), 1));
    }

    private void layout(Camera cam) {
        width = cam.getWidth();
        height = cam.getHeight();
        scale = Style.scale(cam);
        platePainted = "";
        hintPainted = "";
        tallyPainted = null;
        dot.paint(14, 14, scale, g -> {
            g.setColor(new Color(40, 25, 10, 90));
            g.fill(new Ellipse2D.Float(2, 2, 10, 10));
            g.setColor(Style.CREAM);
            g.fill(new Ellipse2D.Float(4, 4, 6, 6));
        });
        dot.at((width - dot.pixelWidth()) / 2f, (height - dot.pixelHeight()) / 2f, 1);
        ring.paint(220, 220, scale, g -> {
            g.setStroke(new BasicStroke(5));
            g.setColor(new Color(40, 25, 10, 60));
            g.draw(new Ellipse2D.Float(6, 6, 208, 208));
            g.setStroke(new BasicStroke(2.6f));
            g.setColor(Style.CREAM);
            g.draw(new Ellipse2D.Float(6, 6, 208, 208));
        });
        promptPainted = "";
        pause.paint(520, 310, scale, g -> {
            Style.card(g, 520, 310, 0.96f);
            Style.centred(g, "Resting on the wall", 260, 78, Style.font(Font.PLAIN, 38), Style.INK);
            Style.rule(g, 130, 390, 98);
            Style.centred(g, "Click or press Esc to carry on", 260, 140, Style.font(Font.PLAIN, 23), Style.INK);
            Style.centred(g, "Tab opens your journal", 260, 172, Style.font(Font.PLAIN, 21), Style.FADED);
            Style.centred(g, "M unrolls the estate map", 260, 202, Style.font(Font.PLAIN, 21), Style.FADED);
            Style.centred(g, "Hold V in the meadow to see it long ago", 260, 232, Style.font(Font.PLAIN, 21), Style.FADED);
            Style.centred(g, "Q packs up and goes home", 260, 262, Style.font(Font.PLAIN, 21), Style.FADED);
        });
        pause.at((width - pause.pixelWidth()) / 2f, (height - pause.pixelHeight()) / 2f, 20);
        if (cardEntry != null) {
            paintCard();
        }
    }

    @Override
    public void update(float tpf) {
        Camera cam = getApplication().getCamera();
        if (cam.getWidth() != width || cam.getHeight() != height) {
            layout(cam);
        }
        boolean paused = mode.mode() == ModeState.Mode.PAUSED;
        boolean journal = !mode.isPlaying() && !paused; // reading or at the bench, not out in the field
        boolean busy = getState(ExcavationState.class).isBusy();
        pause.setOpacity(paused ? 1 : 0);
        boolean dreaming = mode.isDreaming();
        dot.setOpacity(mode.isPlaying() && !busy && !dreaming ? 0.85f : 0);
        plate.setOpacity(journal || dreaming || getState(HandoverState.class).isCarrying() ? 0 : 1);
        updateTally();
        tally.setOpacity(journal || dreaming || tallyPainted.isEmpty() ? 0 : 1);

        updateRing(tpf, busy);
        updatePlate();
        updatePrompt(tpf);
        updateHint(tpf, journal || dreaming, busy);
        updateCard(tpf, dreaming || journal && mode.mode() != ModeState.Mode.TRENCH);
        portrait.update(tpf);
    }

    private void updateRing(float tpf, boolean busy) {
        boolean on = detector.isPinpointing() && !busy;
        ring.setOpacity(ring.getOpacity() + ((on ? 0.85f : 0) - ring.getOpacity()) * Math.min(1, tpf * 12));
        float size = 1 - 0.78f * detector.signal(); // closes in like an iris as the coil centres
        ring.setLocalScale(size);
        ring.at((width - ring.pixelWidth() * size) / 2f, (height - ring.pixelHeight() * size) / 2f, 1);
    }

    /** What the thing being looked at up close can be used for. */
    private void updatePrompt(float tpf) {
        String text = "";
        int waiting = 0;
        if (mode.isDreaming()) {
            text = ""; // none of it is there to be used
        } else if (getState(HandoverState.class).isCarrying()) {
            text = getState(HandoverState.class).prompt();
        } else if (getState(BenchState.class).isWithinReach()) {
            text = "[E] Use Restoration Bench";
            waiting = session.finds().uncleaned().size();
        } else if (mode.isPlaying() && getState(ExcavationState.class).refillable() != null) {
            text = "[R] Refill turf";
        } else if (getState(TrenchState.class).beside() != null) {
            text = getState(TrenchState.class).prompt();
        } else if (getState(SeasonState.class).isAtGate()) {
            text = "[E] End the season";
        }
        String state = text + "/" + waiting;
        if (!text.isEmpty() && !state.equals(promptPainted)) {
            promptPainted = state;
            String line = text;
            int badge = waiting;
            prompt.paint(PROMPT_W, PROMPT_H, scale, g -> paintPrompt(g, line, badge));
            prompt.at((width - prompt.pixelWidth()) / 2f, height / 2f - 92 * scale, 2);
        }
        prompt.setOpacity(prompt.getOpacity() + ((text.isEmpty() ? 0 : 1) - prompt.getOpacity()) * Math.min(1, tpf * 10));
    }

    private static void paintPrompt(Graphics2D g, String line, int badge) {
        Font f = Style.font(Font.PLAIN, 19);
        float tail = badge > 0 ? 34 : 0;
        float w = Style.width(g, line, f) + 44 + tail;
        float x = (PROMPT_W - w) / 2;
        g.setColor(new Color(43, 29, 16, 150));
        g.fill(new RoundRectangle2D.Float(x, 4, w, PROMPT_H - 8, 34, 34));
        Style.text(g, line, x + 22, 28, f, Style.CREAM);
        if (badge > 0) {
            float cx = x + w - 27;
            g.setColor(Style.BRASS);
            g.fill(new Ellipse2D.Float(cx - 13, PROMPT_H / 2f - 13, 26, 26));
            Style.centred(g, String.valueOf(badge), cx, 28, Style.font(Font.BOLD, 16), Style.CREAM);
        }
    }

    // --- detector plate ----------------------------------------------------------------

    private void updatePlate() {
        boolean reading = detector.hasReading();
        int bars = Math.round(detector.signal() * 24);
        int depth = reading ? detector.depthCm() : -1;
        int vdi = reading ? detector.vdi() : -1;
        boolean pinpoint = detector.isPinpointing();
        String state = bars + "/" + depth + "/" + vdi + "/" + pinpoint;
        if (!state.equals(platePainted)) {
            platePainted = state;
            MaterialClass heard = detector.heard();
            plate.paint(PLATE_W, PLATE_H, scale, g -> paintPlate(g, bars, depth, vdi, pinpoint, heard));
            plate.at(18 * scale, 16 * scale, 2);
        }
    }

    private static void paintPlate(Graphics2D g, int bars, int depth, int vdi, boolean pinpoint, MaterialClass heard) {
        Style.card(g, PLATE_W, PLATE_H, 0.90f);
        boolean reading = vdi >= 0;
        Color accent = reading ? new Color(heard.accent) : Style.FADED;

        // Target number
        Style.centred(g, reading ? String.valueOf(vdi) : "\u2013\u2013", 78, 79, Style.font(Font.BOLD, 56),
                reading ? accent.darker() : Style.alpha(Style.FADED, 0.5f));
        Style.centred(g, "TARGET", 78, 103, Style.font(Font.PLAIN, 13), Style.FADED);

        // Conductivity scale 0-99 with a sliding pointer
        float x0 = 142;
        float w = 236;
        int[][] zones = {{0, 30, 0xA65F3C}, {30, 80, 0xC28A3E}, {80, 99, 0xC9D2DA}};
        for (int[] z : zones) {
            g.setColor(Style.alpha(new Color(z[2]), 0.85f));
            g.fill(new RoundRectangle2D.Float(x0 + w * z[0] / 99f + 1, 38, w * (z[1] - z[0]) / 99f - 2, 9, 5, 5));
        }
        Font small = Style.font(Font.PLAIN, 13);
        Style.centred(g, "iron", x0 + w * 0.15f, 33, small, Style.FADED);
        Style.centred(g, "bronze", x0 + w * 0.55f, 33, small, Style.FADED);
        Style.centred(g, "silver", x0 + w * 0.90f, 33, small, Style.FADED);
        if (reading) {
            float px = x0 + w * vdi / 99f;
            Path2D pointer = new Path2D.Float();
            pointer.moveTo(px, 46);
            pointer.lineTo(px - 7, 58);
            pointer.lineTo(px + 7, 58);
            pointer.closePath();
            g.setColor(Style.INK);
            g.fill(pointer);
        }

        // Signal strength
        for (int i = 0; i < 24; i++) {
            g.setColor(i < bars ? Style.alpha(accent, 0.55f + 0.45f * i / 24f) : new Color(120, 90, 50, 42));
            float h = 9 + i * 0.55f;
            g.fill(new RoundRectangle2D.Float(x0 + i * (w / 24f), 86 - h, w / 24f - 2.5f, h, 3, 3));
        }
        Style.text(g, "SIGNAL", x0, 103, small, Style.FADED);
        Style.right(g, pinpoint ? "PINPOINT" : "SWEEP", x0 + w, 103, Style.font(Font.BOLD, 13), pinpoint ? Style.RUST : Style.FADED);

        // Depth: a little spit of soil with a marker
        float dx = 406;
        for (int i = 0; i <= 4; i++) {
            g.setColor(new Color(120, 90, 50, i == 0 ? 170 : 70));
            g.fill(new RoundRectangle2D.Float(dx, 30 + i * 13, i == 0 ? 26 : 14, 2.4f, 2, 2));
        }
        if (depth >= 0) {
            float y = 31 + 52 * Math.min(1, depth / 40f);
            g.setColor(accent);
            g.fill(new Ellipse2D.Float(dx + 6, y - 6, 12, 12));
            Style.text(g, depth + "", dx + 34, 66, Style.font(Font.BOLD, 23), Style.INK);
            Style.text(g, "cm", dx + 34, 82, small, Style.FADED);
        }
        Style.text(g, "DEPTH", dx, 103, small, Style.FADED);
    }

    /** What has been learned so far, never how much there is to find. Absent until something is recognised. */
    private void updateTally() {
        String progress = session.finds().progress();
        if (progress.equals(tallyPainted)) {
            return;
        }
        tallyPainted = progress;
        tally.paint(286, 66, scale, g -> {
            Style.card(g, 286, 66, 0.88f);
            Style.text(g, "Known", 28, 40, Style.font(Font.ITALIC, 21), Style.FADED);
            Style.right(g, progress, 259, 40, Style.font(Font.BOLD, 21), Style.INK);
        });
        tally.at(width - tally.pixelWidth() - 18 * scale, height - tally.pixelHeight() - 14 * scale, 2);
    }

    // --- hints -------------------------------------------------------------------------

    private void updateHint(float tpf, boolean journal, boolean busy) {
        if (mode.isPlaying()) {
            hintTime -= tpf;
        }
        String text = hintTime > 0 ? hintText : "";
        boolean canDig = detector.diggable() != null && !busy && !getState(HandoverState.class).isCarrying() && !getState(BenchState.class).isWithinReach()
                && getState(TrenchState.class).withinReach() == null;
        if (canDig) {
            text = detector.isPinpointing() || taughtPinpoint
                    ? "Press E or click to dig"
                    : "A signal! Press E or click to dig, or hold right mouse to pinpoint";
        }
        if (detector.isPinpointing()) {
            taughtPinpoint = true;
        }
        if (hintText.equals(WELCOME) && player.hasMoved() && hintTime > 6) {
            hintTime = 6;
        }
        if (busy || journal) {
            text = "";
        }
        if (!text.isEmpty() && !text.equals(hintPainted)) {
            String line = text;
            hintPainted = line;
            hint.paint(HINT_W, HINT_H, scale, g -> Style.ribbon(g, line, HINT_W));
            hint.at((width - hint.pixelWidth()) / 2f, height - hint.pixelHeight() - 26 * scale, 2); // the coil owns the bottom of the view
        }
        float goal = text.isEmpty() ? 0 : 1;
        hint.setOpacity(hint.getOpacity() + (goal - hint.getOpacity()) * Math.min(1, tpf * 9));
    }

    // --- discovery card ----------------------------------------------------------------

    private void paintCard() {
        ArtefactDefinition d = cardEntry.definition();
        card.paint(CARD_W, CARD_H, scale, g -> {
            Style.card(g, CARD_W, CARD_H, 0.95f);
            g.setColor(new Color(110, 78, 40, 34));
            g.fill(new Ellipse2D.Float(28, 30, 144, 144));
            float x = 194;
            Style.text(g, "Into the satchel", x, 46, Style.font(Font.ITALIC, 18), Style.FADED);
            Font title = Style.snug(g, cardEntry.title(), Style.font(Font.BOLD, 26), CARD_W - x - 26);
            Style.text(g, Style.fit(g, cardEntry.title(), title, CARD_W - x - 26), x, 76, title, Style.INK);
            Font line = Style.font(Font.PLAIN, 18);
            Font looks = Style.snug(g, cardEntry.firstImpression(), line, CARD_W - x - 24);
            Style.text(g, Style.fit(g, cardEntry.firstImpression(), looks, CARD_W - x - 24), x, 102, looks, Style.INK);
            g.setColor(new Color(d.material().accent));
            g.fill(new Ellipse2D.Float(x, 114, 13, 13));
            Style.text(g, "Probably " + d.material().guess + ", " + cardEntry.roughWeight(), x + 21, 127, line, Style.INK);
            Style.text(g, "Needs cleaning at the bench", x, 157, Style.font(Font.ITALIC, 18), Style.RUST);
            Style.text(g, !cardEntry.layer().isEmpty() ? "From " + Layer.valueOf(cardEntry.layer()).phrase
                            : cardEntry.tidy() ? "A neat recovery" : "Found " + cardEntry.spot().label,
                    x, 184, Style.font(Font.ITALIC, 17), Style.FADED);
        });
    }

    private void updateCard(float tpf, boolean away) {
        if (cardEntry == null) {
            return;
        }
        if (mode.isPlaying() || mode.mode() == ModeState.Mode.TRENCH) {
            cardAge += tpf;
        }
        if (cardAge > CARD_SECONDS) {
            if (card.getOpacity() > 0) {
                card.setOpacity(0);
                portrait.setVisible(false);
                if (!taughtJournal) {
                    taughtJournal = true;
                    hint("Take it to the lantern-lit bench by the path to see what it is");
                }
            }
            return;
        }
        float in = Math.min(1, cardAge / 0.45f);
        in = 1 - (1 - in) * (1 - in) * (1 - in);
        float out = Math.max(0, Math.min(1, (CARD_SECONDS - cardAge) / 0.6f));
        float shown = away ? 0 : Math.min(in, out);
        card.setOpacity(Math.max(shown, 0.004f));
        float x = width - (CARD_W + 18) * scale + (1 - in) * 120 * scale;
        float y = height - (CARD_H + 92) * scale;
        card.at(x, y, 3);
        portrait.place(x + 14 * scale, y + 26 * scale, 4, 172 * scale);
        portrait.setOpacity(shown);
    }

    @Override
    protected void cleanup(Application app) {
        portrait.dispose();
        node.removeFromParent();
    }

    @Override
    protected void onEnable() {
    }

    @Override
    protected void onDisable() {
    }
}
