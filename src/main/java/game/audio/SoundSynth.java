package game.audio;

import java.util.Random;

/** Writes every sound in the game from sines, noise and envelopes. Mono, floats in -1..1. */
final class SoundSynth {
    static final int RATE = 44100;
    private static final double TAU = Math.PI * 2;
    private final Random rnd = new Random(74);

    private static float[] seconds(double s) {
        return new float[(int) (s * RATE)];
    }

    /** Low, scratchy grunt: the detector's opinion of iron. */
    float[] ironBuzz() {
        float[] out = seconds(0.20);
        double hold = 0;
        for (int i = 0; i < out.length; i++) {
            double t = i / (double) RATE;
            double saw = 2 * ((t * 98) % 1) - 1;
            double square = Math.signum(Math.sin(TAU * 49.5 * t));
            if (i % 9 == 0) {
                hold = rnd.nextGaussian() * 0.5;
            }
            out[i] = (float) ((saw * 0.45 + square * 0.25 + hold * 0.55) * envelope(t, 0.006, 0.19));
        }
        return finish(soften(lowPass(out, 1500)), 0.75f);
    }

    /** Crisp, warm chime for copper alloys and lead. */
    float[] bronzeChime() {
        float[] out = seconds(0.34);
        partial(out, 523.25, 1.0, 0.13);
        partial(out, 1046.5, 0.42, 0.09);
        partial(out, 1569.8, 0.20, 0.05);
        partial(out, 2637.0, 0.09, 0.025);
        return finish(soften(out), 0.62f);
    }

    /** Bright singing ping for silver and gold. */
    float[] silverPing() {
        float[] out = seconds(0.55);
        partial(out, 1244.5, 1.0, 0.20);
        partial(out, 1248.0, 0.7, 0.24); // slow beating makes it sing
        partial(out, 2489.0, 0.34, 0.12);
        partial(out, 3951.0, 0.16, 0.06);
        return finish(soften(out), 0.55f);
    }

    /** Seamless loop; the pitch is bent live by the pinpointer. */
    float[] pinpointHum() {
        int periods = 110;
        float[] out = new float[periods * 150]; // 294 Hz, whole periods
        for (int i = 0; i < out.length; i++) {
            double p = TAU * i / 150.0;
            double tremolo = 0.88 + 0.12 * Math.sin(TAU * 4 * i / out.length);
            out[i] = (float) ((Math.sin(p) + 0.32 * Math.sin(2 * p) + 0.12 * Math.sin(3 * p)) * tremolo);
        }
        return finish(out, 0.5f);
    }

    /** One spade-stroke: the bite, the tearing roots, the crumble. */
    float[] digCrunch(int variant) {
        float[] out = seconds(0.55);
        float[] grit = noise(out.length);
        float[] body = lowPass(noise(out.length), 260 + variant * 60);
        float[] mid = lowPass(grit.clone(), 2200);
        double grain = 0;
        for (int i = 0; i < out.length; i++) {
            double t = i / (double) RATE;
            if (i % 260 == 0) {
                grain = rnd.nextDouble() < 0.55 ? rnd.nextDouble() : 0.05;
            }
            double bite = Math.exp(-t / 0.045);
            double tear = Math.exp(-Math.pow((t - 0.17 - variant * 0.02) / 0.10, 2));
            double crumble = Math.exp(-Math.pow((t - 0.36) / 0.11, 2));
            out[i] = (float) (body[i] * 5.0 * bite + mid[i] * 0.9 * tear * grain + mid[i] * 0.45 * crumble * grain * grain
                    + Math.sin(TAU * (92 - 60 * t) * t) * 0.7 * Math.exp(-t / 0.06));
        }
        return finish(soften(out), 0.8f);
    }

    /** Warm rising arpeggio; the grander the find, the longer it climbs. */
    float[] discovery(boolean grand) {
        double[] notes = grand
                ? new double[] {392.0, 493.88, 587.33, 783.99, 987.77, 1174.66}
                : new double[] {392.0, 493.88, 587.33, 783.99};
        double gap = grand ? 0.115 : 0.10;
        float[] out = seconds(notes.length * gap + 1.9);
        for (int n = 0; n < notes.length; n++) {
            int start = (int) (n * gap * RATE);
            for (int i = start; i < out.length; i++) {
                double t = (i - start) / (double) RATE;
                double f = notes[n];
                double bell = Math.sin(TAU * f * t) * Math.exp(-t / 0.55)
                        + 0.35 * Math.sin(TAU * f * 2.004 * t) * Math.exp(-t / 0.30)
                        + 0.14 * Math.sin(TAU * f * 3.01 * t) * Math.exp(-t / 0.13);
                out[i] += (float) (bell * Math.min(1, t / 0.004));
            }
        }
        return finish(echo(out), 0.62f);
    }

    float[] pageTurn() {
        float[] out = seconds(0.34);
        float[] n = lowPass(noise(out.length), 4200);
        float[] low = lowPass(n.clone(), 700);
        for (int i = 0; i < out.length; i++) {
            double t = i / (double) RATE;
            double swell = Math.pow(Math.sin(Math.PI * Math.min(1, t / 0.33)), 2);
            out[i] = (float) ((n[i] - low[i]) * swell * (0.7 + 0.3 * Math.sin(t * 95)));
        }
        return finish(soften(out), 0.32f);
    }

    /** Polite wooden knock: nothing to dig here. */
    float[] knock() {
        float[] out = seconds(0.16);
        partial(out, 190, 1, 0.030);
        partial(out, 412, 0.45, 0.018);
        return finish(soften(out), 0.45f);
    }

    float[] grassStep(int variant) {
        float[] out = seconds(0.26);
        float[] n = lowPass(noise(out.length), 2600 + variant * 400);
        float[] low = lowPass(noise(out.length), 180);
        for (int i = 0; i < out.length; i++) {
            double t = i / (double) RATE;
            double brush = Math.exp(-Math.pow((t - 0.07 - variant * 0.008) / 0.048, 2));
            out[i] = (float) (n[i] * brush * 0.5 + low[i] * 3.2 * Math.exp(-t / 0.035));
        }
        return finish(soften(out), 0.42f);
    }

    float[] splashStep(int variant) {
        float[] out = seconds(0.46);
        float[] n = lowPass(noise(out.length), 3400);
        float[] low = lowPass(n.clone(), 500);
        for (int i = 0; i < out.length; i++) {
            double t = i / (double) RATE;
            out[i] = (float) ((n[i] - low[i]) * Math.exp(-Math.pow((t - 0.06) / 0.07, 2)) * 0.8);
        }
        for (int b = 0; b < 9; b++) {
            bubble(out, 0.05 + rnd.nextDouble() * 0.26, 420 + rnd.nextDouble() * 900 + variant * 60, 0.25);
        }
        return finish(soften(out), 0.5f);
    }

    /** Eight-second wind loop, soft and slow. */
    float[] wind() {
        float[] n = lowPass(lowPass(noise(RATE * 9), 420), 520);
        float[] out = crossfadeLoop(n, RATE);
        for (int i = 0; i < out.length; i++) {
            double p = i / (double) out.length;
            out[i] *= (float) (0.62 + 0.25 * Math.sin(TAU * p) + 0.13 * Math.sin(TAU * 3 * p + 1));
        }
        return finish(out, 0.6f);
    }

    /** Six-second babble: a hiss of shallow water full of little rising bubbles. */
    float[] stream() {
        float[] n = lowPass(noise(RATE * 7), 1500);
        float[] low = lowPass(n.clone(), 320);
        for (int i = 0; i < n.length; i++) {
            n[i] = (n[i] - low[i]) * 0.38f;
        }
        for (int b = 0; b < 620; b++) {
            bubble(n, rnd.nextDouble() * 6.8, 330 + 1100 * Math.pow(rnd.nextDouble(), 1.6), 0.05 + 0.11 * rnd.nextDouble());
        }
        return finish(crossfadeLoop(n, RATE), 0.6f);
    }

    /** A few birds with different manners: thrush, wren, chiffchaff, pigeon. */
    float[] birdsong(int species) {
        float[] out = seconds(2.4);
        switch (species) {
            case 0 -> {
                double[][] phrase = {{0.0, 2300, 2900}, {0.24, 3100, 2500}, {0.80, 2300, 2900}, {1.04, 3100, 2500}, {1.6, 2700, 3500}};
                for (double[] c : phrase) {
                    whistle(out, c[0], 0.17, c[1], c[2], 0.8, 9);
                }
            }
            case 1 -> {
                for (int i = 0; i < 24; i++) {
                    whistle(out, i * 0.062, 0.045, 4300 - (i % 3) * 420, 3900 + (i % 4) * 260, 0.55, 0);
                }
            }
            case 2 -> {
                for (int i = 0; i < 7; i++) {
                    whistle(out, i * 0.30, 0.10, i % 2 == 0 ? 4400 : 3700, i % 2 == 0 ? 3900 : 3300, 0.6, 0);
                }
            }
            default -> {
                double[][] coo = {{0, 0.22, 470}, {0.32, 0.46, 520}, {0.86, 0.36, 480}, {1.36, 0.20, 460}, {1.64, 0.32, 470}};
                for (double[] c : coo) {
                    whistle(out, c[0], c[1], c[2], c[2] * 0.95, 0.9, 5);
                }
            }
        }
        return finish(echo(out), 0.5f);
    }

    // --- building blocks ---------------------------------------------------------------

    private static double envelope(double t, double attack, double length) {
        return Math.min(1, t / attack) * Math.min(1, Math.max(0, (length - t) / 0.03));
    }

    private static void partial(float[] out, double hz, double amp, double decay) {
        for (int i = 0; i < out.length; i++) {
            double t = i / (double) RATE;
            out[i] += (float) (Math.sin(TAU * hz * t) * amp * Math.exp(-t / decay) * Math.min(1, t / 0.003));
        }
    }

    private static void whistle(float[] out, double at, double length, double from, double to, double amp, double vibrato) {
        double phase = 0;
        int start = (int) (at * RATE);
        int n = (int) (length * RATE);
        for (int i = 0; i < n && start + i < out.length; i++) {
            double u = i / (double) n;
            double f = from + (to - from) * u + vibrato * 6 * Math.sin(TAU * 28 * i / RATE);
            phase += TAU * f / RATE;
            out[start + i] += (float) (Math.sin(phase) * amp * Math.pow(Math.sin(Math.PI * u), 0.8));
        }
    }

    private static void bubble(float[] out, double at, double hz, double amp) {
        int start = (int) (at * RATE);
        int n = (int) (0.045 * RATE);
        double phase = 0;
        for (int i = 0; i < n && start + i < out.length; i++) {
            double u = i / (double) n;
            phase += TAU * hz * (1 + 0.55 * u) / RATE;
            out[start + i] += (float) (Math.sin(phase) * amp * Math.sin(Math.PI * u) * (1 - u));
        }
    }

    private float[] noise(int n) {
        float[] out = new float[n];
        for (int i = 0; i < n; i++) {
            out[i] = rnd.nextFloat() * 2 - 1;
        }
        return out;
    }

    private static float[] lowPass(float[] x, double cutoff) {
        float k = (float) (1 - Math.exp(-TAU * cutoff / RATE));
        float a = 0;
        float b = 0;
        for (int i = 0; i < x.length; i++) {
            a += k * (x[i] - a);
            b += k * (a - b);
            x[i] = b;
        }
        return x;
    }

    private static float[] crossfadeLoop(float[] x, int overlap) {
        int n = x.length - overlap;
        float[] out = java.util.Arrays.copyOf(x, n);
        for (int i = 0; i < overlap; i++) {
            double t = i / (double) overlap;
            out[i] = (float) (x[i] * Math.sqrt(t) + x[n + i] * Math.sqrt(1 - t));
        }
        return out;
    }

    private static float[] echo(float[] x) {
        int[] delay = {(int) (0.083 * RATE), (int) (0.137 * RATE), (int) (0.211 * RATE)};
        float[] gain = {0.22f, 0.16f, 0.10f};
        float[] out = x.clone();
        for (int d = 0; d < delay.length; d++) {
            for (int i = delay[d]; i < x.length; i++) {
                out[i] += x[i - delay[d]] * gain[d];
            }
        }
        int fade = RATE / 8;
        for (int i = 0; i < fade; i++) {
            out[out.length - 1 - i] *= i / (float) fade;
        }
        return out;
    }

    /** Ramps the first 2 ms and last 20 ms so one-shot sounds never click. */
    private static float[] soften(float[] x) {
        int in = RATE / 500;
        int out = RATE / 50;
        for (int i = 0; i < in; i++) {
            x[i] *= i / (float) in;
        }
        for (int i = 0; i < out; i++) {
            x[x.length - 1 - i] *= i / (float) out;
        }
        return x;
    }

    private static float[] finish(float[] x, float peak) {
        float max = 1e-6f;
        for (float v : x) {
            max = Math.max(max, Math.abs(v));
        }
        for (int i = 0; i < x.length; i++) {
            x[i] *= peak / max;
        }
        return x;
    }
}
