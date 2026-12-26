package game.audio;

import com.jme3.app.Application;
import com.jme3.app.state.BaseAppState;
import com.jme3.audio.AudioBuffer;
import com.jme3.audio.AudioData;
import com.jme3.audio.AudioKey;
import com.jme3.audio.AudioNode;
import com.jme3.audio.AudioSource;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.util.BufferUtils;
import game.artefact.MaterialClass;
import game.artefact.Rarity;
import game.past.Vision;
import game.world.Surface;
import game.world.Valley;
import game.world.WorldState;

import java.nio.ByteBuffer;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/**
 * All sound, synthesised at start-up and played through OpenAL. Runs silently if the
 * machine has no audio device.
 */
public final class AudioState extends BaseAppState {
    private static final Logger LOG = Logger.getLogger(AudioState.class.getName());

    // --- the mixing desk: raise or lower any of these to taste, 0 is silent -------------
    private static final float MASTER = 1.0f;
    private static final float BREEZE = 0.20f;
    private static final float STREAM = 0.55f;
    private static final float BIRDS = 0.50f;
    private static final float TURF_STEPS = 0.30f;
    private static final float WATER_STEPS = 0.32f;
    private static final float STONE_STEPS = 0.24f;
    private static final float DIGGING = 0.75f;
    private static final float PATTING = 0.60f;
    private static final float DETECTOR = 1.0f;
    private static final float BRUSHING = 0.42f;
    private static final float CRUMBLE = 0.32f;
    private static final float CHIMES = 0.62f;
    private static final float COINS = 0.45f;
    private static final float TROWELLING = 0.45f;
    /** Long ago: the wind, a fire close by, and what carries from further off. */
    private static final float OLD_WIND = 0.34f;
    private static final float FIRESIDE = 0.40f;
    private static final float HAMMERS = 0.30f;
    private static final float HORNS = 0.34f;
    /** What a rare find remembers, with the birds hushed for it. */
    private static final float REMEMBERED = 0.30f;
    private static final float BREATH = 0.22f;
    /** What is left of the birds and the breeze in somebody's last season. */
    private static final float QUIET_BIRDS = 0.70f;
    private static final float QUIET_BREEZE = 0.65f;
    private static final float BIRDS_REST = 2.4f;
    private static final float HUSH_SECONDS = 9;
    /** Lets the chime of a finished cleaning go first. */
    private static final float BEFORE_MEMORY = 2.2f;

    private final Map<MaterialClass.Voice, AudioNode> voices = new EnumMap<>(MaterialClass.Voice.class);
    private final AudioNode[] crunches = new AudioNode[3];
    private final AudioNode[] pats = new AudioNode[3];
    private final AudioNode[] crumbs = new AudioNode[3];
    private final Map<Surface, AudioNode[]> steps = new EnumMap<>(Surface.class);
    private final AudioNode[] birds = new AudioNode[4];
    private final AudioNode[] trowels = new AudioNode[3];
    private AudioNode hum;
    private AudioNode bristles;
    private AudioNode chime;
    private AudioNode grandChime;
    private AudioNode page;
    private AudioNode knock;
    private AudioNode coins;
    private AudioNode breeze;
    private AudioNode stream;
    private boolean audible;
    private float humLevel;
    private float brushDrift;
    private float nextBird = 4;
    private float weather;
    private final AudioNode[] hammers = new AudioNode[3];
    private final Map<Memory, AudioNode> memories = new EnumMap<>(Memory.class);
    private Memory memory;
    private float hush;
    private float hushed;
    private AudioNode horn;
    private AudioNode fire;
    private AudioNode breath;
    private boolean quiet;
    private float past;
    private float nextHammer;
    private float nextHorn;

    @Override
    protected void initialize(Application app) {
        audible = app.getAudioRenderer() != null;
        if (!audible) {
            LOG.warning("No audio device found; playing silently.");
            return;
        }
        SoundSynth synth = new SoundSynth();
        voices.put(MaterialClass.Voice.LOW, node("iron", synth.ironBuzz()));
        voices.put(MaterialClass.Voice.MID, node("bronze", synth.bronzeChime()));
        voices.put(MaterialClass.Voice.HIGH, node("silver", synth.silverPing()));
        hum = loop("pinpoint", synth.pinpointHum());
        bristles = loop("bristles", synth.bristles());
        chime = node("find", synth.discovery(false));
        grandChime = node("treasure", synth.discovery(true));
        page = node("page", synth.pageTurn());
        knock = node("knock", synth.knock());
        coins = node("coins", synth.coins());
        breeze = loop("breeze", synth.breeze());
        stream = loop("stream", synth.stream());
        for (Surface surface : Surface.values()) {
            steps.put(surface, new AudioNode[3]);
        }
        for (int i = 0; i < 3; i++) {
            trowels[i] = loop("trowel" + i, synth.trowel(i));
            crunches[i] = node("dig" + i, synth.digCrunch(i));
            pats[i] = node("pat" + i, synth.turfPat(i));
            crumbs[i] = node("crumb" + i, synth.crumble(i));
            steps.get(Surface.TURF)[i] = node("turf" + i, synth.turfStep(i));
            steps.get(Surface.WATER)[i] = node("splash" + i, synth.splashStep(i));
            steps.get(Surface.STONE)[i] = node("stone" + i, synth.stoneStep(i));
        }
        for (int i = 0; i < birds.length; i++) {
            birds[i] = node("bird" + i, synth.birdCall(i));
            birds[i].setPositional(true);
            birds[i].setRefDistance(16);
            birds[i].setMaxDistance(400);
        }
        for (int i = 0; i < hammers.length; i++) {
            hammers[i] = from(node("hammer" + i, synth.hammering(i)), 14, 300);
        }
        horn = from(node("horn", synth.horn()), 24, 500);
        fire = from(loop("fire", synth.hearth()), 2.2f, 60);
        memories.put(Memory.MARCH, node("march", synth.march()));
        memories.put(Memory.COUNTING, node("counting", synth.counting()));
        memories.put(Memory.SPLASH, node("river", synth.riverSplash()));
        memories.put(Memory.DRIPS, node("drips", synth.drips()));
        memories.put(Memory.HORN, node("far horn", synth.horn()));
        breath = node("breath", synth.breath()); // last, so that everything above keeps the sound it always had
        app.getListener().setVolume(MASTER);
        breeze.setVolume(BREEZE);
        breeze.play();
        stream.setPositional(true);
        stream.setRefDistance(4.5f);
        stream.setMaxDistance(300);
        stream.setVolume(STREAM);
        stream.play();
    }

    private static AudioNode node(String name, float[] samples) {
        ByteBuffer pcm = BufferUtils.createByteBuffer(samples.length * 2);
        for (float s : samples) {
            pcm.putShort((short) Math.round(FastMath.clamp(s, -1, 1) * 32767));
        }
        pcm.flip();
        AudioBuffer buffer = new AudioBuffer();
        buffer.setupFormat(1, 16, SoundSynth.RATE);
        buffer.updateData(pcm);
        AudioNode n = new AudioNode((AudioData) buffer, new AudioKey("synth/" + name));
        n.setPositional(false);
        return n;
    }

    private static AudioNode loop(String name, float[] samples) {
        AudioNode n = node(name, samples);
        n.setLooping(true);
        return n;
    }

    /** Heard from one place, at full strength within {@code near} metres of it. */
    private static AudioNode from(AudioNode n, float near, float far) {
        n.setPositional(true);
        n.setRefDistance(near);
        n.setMaxDistance(far);
        return n;
    }

    /**
     * Today's birds fall silent, the wind comes up, and whatever has been uncovered can be heard again. Call every
     * frame while any of the past shows, and once more when none does.
     *
     * @param level 0 for today, 1 for long ago
     */
    public void past(float level, List<Vision.Sound> sounds, float tpf) {
        if (level > 0 && past <= 0) { // settle in before anybody lifts a hammer
            nextHammer = 3 + 3 * FastMath.nextRandomFloat();
            nextHorn = 7 + 9 * FastMath.nextRandomFloat();
        }
        past = level;
        if (!audible) {
            return;
        }
        Vector3f ear = getApplication().getCamera().getLocation();
        Vector3f hearth = sounds.stream().filter(s -> s.echo() == Echo.FIRE).map(Vision.Sound::at)
                .min(Comparator.comparingDouble(ear::distanceSquared)).orElse(null);
        boolean burning = fire.getStatus() == AudioSource.Status.Playing;
        if (hearth != null && level > 0.02f) {
            move(fire, hearth);
            fire.setVolume(FIRESIDE * level);
            if (!burning) {
                fire.play();
            }
        } else if (burning) {
            fire.stop();
        }
        if (level < 1) {
            return;
        }
        nextHammer -= tpf;
        nextHorn -= tpf;
        if (nextHammer < 0) {
            nextHammer = 6 + 9 * FastMath.nextRandomFloat();
            call(sounds, Echo.HAMMER, hammers[FastMath.nextRandomInt(0, hammers.length - 1)], HAMMERS);
        }
        if (nextHorn < 0) {
            nextHorn = 45 + 50 * FastMath.nextRandomFloat();
            call(sounds, Echo.HORN, horn, HORNS);
        }
    }

    /** Sounds from any one of the places that have earned it, or not at all. */
    private static void call(List<Vision.Sound> sounds, Echo echo, AudioNode n, float volume) {
        List<Vision.Sound> places = sounds.stream().filter(s -> s.echo() == echo).toList();
        if (!places.isEmpty()) {
            move(n, places.get(FastMath.nextRandomInt(0, places.size() - 1)).at());
            shot(n, volume, 0.95f + 0.08f * FastMath.nextRandomFloat());
        }
    }

    private static void move(AudioNode n, Vector3f to) {
        n.setLocalTranslation(to);
        n.updateGeometricState();
    }

    /** A detector blip in the voice of this metal; stronger signals ring louder and sharper. */
    public void ping(MaterialClass material, float strength) {
        if (audible) {
            shot(voices.get(material.voice), DETECTOR * (0.18f + 0.62f * strength), 0.90f + 0.22f * strength);
        }
    }

    /** Continuous pinpoint tone; 0 fades it out. Call every frame. */
    public void hum(float level, float tpf) {
        if (!audible) {
            return;
        }
        humLevel = FastMath.interpolateLinear(1 - FastMath.exp(-14 * tpf), humLevel, level);
        if (humLevel < 0.012f) {
            if (hum.getStatus() == AudioSource.Status.Playing) {
                hum.stop();
            }
            return;
        }
        hum.setVolume(DETECTOR * (0.06f + 0.34f * humLevel));
        hum.setPitch(FastMath.clamp(0.55f + 1.4f * humLevel * humLevel, 0.5f, 2));
        if (hum.getStatus() != AudioSource.Status.Playing) {
            hum.play();
        }
    }

    public void dig(int stroke) {
        any(crunches, stroke, DIGGING);
    }

    /** Loose earth going back in: the dig sound, gentler. */
    public void scoop(int stroke) {
        any(crunches, stroke, DIGGING * 0.45f);
    }

    public void pat(int stroke) {
        any(pats, stroke, PATTING);
    }

    /** One footfall. @param effort 0 for a creep, 1 for a brisk walk */
    public void step(Surface surface, float effort) {
        float volume = switch (surface) {
            case TURF -> TURF_STEPS;
            case WATER -> WATER_STEPS;
            case STONE -> STONE_STEPS;
        };
        any(steps.get(surface), FastMath.nextRandomInt(0, 2), volume * (0.55f + 0.45f * effort));
    }

    /** Something muddy goes into the satchel. Gives nothing away about what it is. */
    public void pickup() {
        if (audible) {
            shot(chime, CHIMES * 0.7f, 0.94f);
        }
    }

    /** The last of the soil falls away; the grander the find, the longer the chime. */
    public void reveal(Rarity rarity) {
        if (audible) {
            shot(rarity.stars >= Rarity.RARE.stars ? grandChime : chime, CHIMES, 1);
        }
    }

    /** The birds fall away for a few seconds, and something is heard from long ago. */
    public void remember(Memory what) {
        memory = what;
        hush = HUSH_SECONDS;
    }

    /** In, and out again. */
    public void breath() {
        if (audible) {
            shot(breath, BREATH, 0.96f + 0.08f * FastMath.nextRandomFloat());
        }
    }

    /** Fewer birds and less wind. */
    public void setQuiet(boolean quiet) {
        this.quiet = quiet;
    }

    /** Bristles on dry soil; 0 fades them out. Call every frame. */
    public void brush(float level, float tpf) {
        if (!audible) {
            return;
        }
        boolean playing = bristles.getStatus() == AudioSource.Status.Playing;
        if (level < 0.02f) {
            if (playing) {
                bristles.stop();
            }
            return;
        }
        brushDrift += tpf;
        bristles.setVolume(BRUSHING * level);
        bristles.setPitch(1 + 0.07f * FastMath.sin(brushDrift * 3.1f) + 0.04f * FastMath.sin(brushDrift * 7.7f));
        if (!playing) {
            bristles.play();
        }
    }

    /** A trowel at work in one of the layers; 0 fades it out. Call every frame. @param layer 0 is topsoil */
    public void trowel(int layer, float level, float tpf) {
        if (!audible) {
            return;
        }
        brushDrift += tpf;
        for (int i = 0; i < trowels.length; i++) {
            boolean playing = trowels[i].getStatus() == AudioSource.Status.Playing;
            if (i == layer && level >= 0.02f) {
                trowels[i].setVolume(TROWELLING * level);
                trowels[i].setPitch(1 + 0.08f * FastMath.sin(brushDrift * 2.3f) + 0.05f * FastMath.sin(brushDrift * 6.1f));
                if (!playing) {
                    trowels[i].play();
                }
            } else if (playing) {
                trowels[i].stop();
            }
        }
    }

    public void crumble() {
        any(crumbs, FastMath.nextRandomInt(0, 2), CRUMBLE);
    }

    public void page() {
        if (audible) {
            shot(page, 0.8f, 0.94f + 0.12f * FastMath.nextRandomFloat());
        }
    }

    public void coins() {
        if (audible) {
            shot(coins, COINS, 0.95f + 0.10f * FastMath.nextRandomFloat());
        }
    }

    public void knock() {
        if (audible) {
            shot(knock, 0.6f, 1);
        }
    }

    private void any(AudioNode[] from, int index, float volume) {
        if (audible) {
            shot(from[Math.floorMod(index, from.length)], volume, 0.92f + 0.16f * FastMath.nextRandomFloat());
        }
    }

    private static void shot(AudioNode n, float volume, float pitch) {
        n.setVolume(volume);
        n.setPitch(pitch);
        n.playInstance();
    }

    @Override
    public void update(float tpf) {
        if (!audible) {
            return;
        }
        Vector3f ear = getApplication().getCamera().getLocation();
        Valley valley = getState(WorldState.class).valley();
        stream.setLocalTranslation(valley.streamX(ear.z), 0, ear.z); // the nearest water is always the loudest
        stream.updateGeometricState();

        boolean waiting = hush > HUSH_SECONDS - BEFORE_MEMORY;
        hush = Math.max(0, hush - tpf);
        if (waiting && hush <= HUSH_SECONDS - BEFORE_MEMORY) {
            shot(memories.get(memory), REMEMBERED, 1);
        }
        hushed += ((hush > 0 ? 1 : 0) - hushed) * (1 - FastMath.exp(-1.6f * tpf));
        stream.setVolume(STREAM * (1 - 0.75f * hushed));

        // A slower drift over the loop's own swells, so sixteen seconds never sounds like sixteen seconds.
        weather += tpf;
        breeze.setVolume(FastMath.interpolateLinear(past, BREEZE * (quiet ? QUIET_BREEZE : 1), OLD_WIND) * (0.80f + 0.20f * FastMath.sin(weather * 0.17f) * FastMath.sin(weather * 0.071f + 1))
                * (1 - 0.65f * hushed));
        breeze.setPitch(1 - 0.20f * past);

        nextBird -= past > 0 || hush > 0 ? 0 : tpf;
        if (nextBird < 0) {
            nextBird = (6 + 11 * FastMath.nextRandomFloat()) * (quiet ? BIRDS_REST : 1);
            AudioNode bird = birds[FastMath.nextRandomInt(0, birds.length - 1)];
            float a = FastMath.nextRandomFloat() * FastMath.TWO_PI;
            float r = 35 + 45 * FastMath.nextRandomFloat();
            bird.setLocalTranslation(ear.x + FastMath.cos(a) * r, ear.y + 6, ear.z + FastMath.sin(a) * r);
            bird.updateGeometricState();
            shot(bird, BIRDS * (quiet ? QUIET_BIRDS : 1), 0.94f + 0.12f * FastMath.nextRandomFloat());
        }
    }

    @Override
    protected void cleanup(Application app) {
        if (audible) {
            hum.stop();
            bristles.stop();
            for (AudioNode trowel : trowels) {
                trowel.stop();
            }
            breeze.stop();
            stream.stop();
            fire.stop();
        }
    }

    @Override
    protected void onEnable() {
    }

    @Override
    protected void onDisable() {
    }
}
