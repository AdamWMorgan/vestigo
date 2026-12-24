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
import game.world.Valley;
import game.world.WorldState;

import java.nio.ByteBuffer;
import java.util.EnumMap;
import java.util.Map;
import java.util.logging.Logger;

/**
 * All sound, synthesised at start-up and played through OpenAL. Runs silently if the
 * machine has no audio device.
 */
public final class AudioState extends BaseAppState {
    private static final Logger LOG = Logger.getLogger(AudioState.class.getName());

    private final Map<MaterialClass.Voice, AudioNode> voices = new EnumMap<>(MaterialClass.Voice.class);
    private final AudioNode[] crunches = new AudioNode[3];
    private final AudioNode[] grass = new AudioNode[3];
    private final AudioNode[] splashes = new AudioNode[2];
    private final AudioNode[] birds = new AudioNode[4];
    private AudioNode hum;
    private AudioNode chime;
    private AudioNode grandChime;
    private AudioNode page;
    private AudioNode knock;
    private AudioNode wind;
    private AudioNode stream;
    private boolean audible;
    private float humLevel;
    private float nextBird = 1.5f;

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
        chime = node("find", synth.discovery(false));
        grandChime = node("treasure", synth.discovery(true));
        page = node("page", synth.pageTurn());
        knock = node("knock", synth.knock());
        wind = loop("wind", synth.wind());
        stream = loop("stream", synth.stream());
        for (int i = 0; i < 3; i++) {
            crunches[i] = node("dig" + i, synth.digCrunch(i));
            grass[i] = node("grass" + i, synth.grassStep(i));
        }
        for (int i = 0; i < 2; i++) {
            splashes[i] = node("splash" + i, synth.splashStep(i));
        }
        for (int i = 0; i < 4; i++) {
            birds[i] = node("bird" + i, synth.birdsong(i));
            birds[i].setPositional(true);
            birds[i].setRefDistance(14);
            birds[i].setMaxDistance(400);
        }
        wind.setVolume(0.22f);
        wind.play();
        stream.setPositional(true);
        stream.setRefDistance(4.5f);
        stream.setMaxDistance(300);
        stream.setVolume(0.55f);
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

    /** A detector blip in the voice of this metal; stronger signals ring louder and sharper. */
    public void ping(MaterialClass material, float strength) {
        if (audible) {
            shot(voices.get(material.voice), 0.18f + 0.62f * strength, 0.90f + 0.22f * strength);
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
        hum.setVolume(0.06f + 0.34f * humLevel);
        hum.setPitch(FastMath.clamp(0.55f + 1.4f * humLevel * humLevel, 0.5f, 2));
        if (hum.getStatus() != AudioSource.Status.Playing) {
            hum.play();
        }
    }

    public void dig(int stroke) {
        any(crunches, stroke, 0.75f);
    }

    public void step(boolean inWater) {
        any(inWater ? splashes : grass, FastMath.nextRandomInt(0, 2), inWater ? 0.38f : 0.24f);
    }

    public void discovery(Rarity rarity) {
        if (audible) {
            shot(rarity.stars >= Rarity.RARE.stars ? grandChime : chime, 0.62f, 1);
        }
    }

    public void page() {
        if (audible) {
            shot(page, 0.8f, 0.94f + 0.12f * FastMath.nextRandomFloat());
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

        nextBird -= tpf;
        if (nextBird < 0) {
            nextBird = 2.5f + 6.5f * FastMath.nextRandomFloat();
            AudioNode bird = birds[FastMath.nextRandomInt(0, birds.length - 1)];
            float a = FastMath.nextRandomFloat() * FastMath.TWO_PI;
            float r = 18 + 40 * FastMath.nextRandomFloat();
            bird.setLocalTranslation(ear.x + FastMath.cos(a) * r, ear.y + 6, ear.z + FastMath.sin(a) * r);
            bird.updateGeometricState();
            shot(bird, 0.42f, 0.94f + 0.12f * FastMath.nextRandomFloat());
        }
    }

    @Override
    protected void cleanup(Application app) {
        if (audible) {
            hum.stop();
            wind.stop();
            stream.stop();
        }
    }

    @Override
    protected void onEnable() {
    }

    @Override
    protected void onDisable() {
    }
}
