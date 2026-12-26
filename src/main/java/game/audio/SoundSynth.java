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

    /** One spade-stroke: boot on steel, gritty tearing, then crumbs pattering back. */
    float[] digCrunch(int variant) {
        float[] out = seconds(0.74);
        float[] thump = lowPass(noise(out.length), 240 + variant * 50);
        float[] soil = lowPass(noise(out.length), 1500);
        for (int i = 0; i < out.length; i++) {
            double t = i / (double) RATE;
            double tear = Math.exp(-Math.pow((t - 0.16 - variant * 0.02) / 0.10, 2));
            out[i] = (float) (thump[i] * 4.5 * Math.exp(-t / 0.05) + soil[i] * 1.2 * tear
                    + Math.sin(TAU * (88 - 50 * t) * t) * 0.6 * Math.exp(-t / 0.055));
        }
        for (int g = 0; g < 190; g++) { // the crunch: hundreds of tiny grains, thinning as the crumbs settle
            boolean crumb = g > 135;
            double at = crumb ? 0.30 + 0.36 * rnd.nextDouble() : 0.05 + 0.24 * rnd.nextDouble() + variant * 0.01;
            double loud = Math.pow(rnd.nextDouble(), 3);
            grain(out, at, 700 + 2600 * Math.pow(rnd.nextDouble(), 2), (crumb ? 0.05 : 0.12) + (crumb ? 0.22 : 0.55) * loud);
        }
        return finish(soften(lowPass(out, 5200)), 0.8f);
    }

    /** A flat palm on turf: soft, round and close. */
    float[] turfPat(int variant) {
        float[] out = seconds(0.30);
        float[] body = lowPass(noise(out.length), 260 + variant * 30);
        float[] brush = lowPass(noise(out.length), 1300);
        for (int i = 0; i < out.length; i++) {
            double t = i / (double) RATE;
            out[i] = (float) (Math.sin(TAU * (84 + variant * 5 - 70 * t) * t) * 0.9 * Math.exp(-t / 0.060)
                    + body[i] * 3.4 * Math.exp(-t / 0.045)
                    + brush[i] * 0.30 * Math.exp(-Math.pow((t - 0.05) / 0.045, 2)));
        }
        return finish(soften(out), 0.6f);
    }

    /** Seamless loop of soft bristles: airy noise combed into quick little strokes. */
    float[] bristles() {
        int n = (int) (RATE * 1.6);
        float[] air = noise(n + RATE / 4);
        float[] body = lowPass(air.clone(), 620);
        air = lowPass(air, 3600);
        for (int i = 0; i < air.length; i++) {
            double strokes = 0.5 - 0.5 * Math.cos(TAU * 9 * i / n);
            double comb = 0.82 + 0.18 * Math.sin(TAU * 176 * i / n);
            air[i] = (float) ((air[i] - 0.75 * body[i]) * (0.35 + 0.65 * strokes) * comb);
        }
        return finish(crossfadeLoop(air, RATE / 4), 0.5f);
    }

    /**
     * A trowel drawn through earth, looped. Topsoil is soft and damp, the medieval layer drier, and the
     * Roman one gritty, with the steel ticking on mortar and stone.
     *
     * @param layer 0 at the top, 2 at the bottom
     */
    float[] trowel(int layer) {
        int n = (int) (RATE * 2.1);
        double top = new double[] {950, 1900, 3300}[layer];
        float[] rasp = lowPass(noise(n + RATE / 4), top);
        float[] body = lowPass(noise(n + RATE / 4), 260);
        for (int i = 0; i < rasp.length; i++) {
            double draw = 0.5 - 0.5 * Math.cos(TAU * 5 * i / n);
            rasp[i] = (float) (rasp[i] * (0.30 + 0.70 * draw) + body[i] * new double[] {1.5, 0.8, 0.45}[layer] * draw);
        }
        for (int g = 0; g < 90 + 80 * layer; g++) {
            grain(rasp, 0.02 + rnd.nextDouble() * 1.95, 600 + top * 0.8 * rnd.nextDouble(), 0.05 + 0.20 * Math.pow(rnd.nextDouble(), 3));
        }
        for (int t = 0; layer == 2 && t < 7; t++) {
            int at = (int) (RATE * (0.1 + 1.8 * rnd.nextDouble()));
            double hz = 2100 + 1500 * rnd.nextDouble();
            for (int i = 0; i < RATE / 20; i++) {
                double s = i / (double) RATE;
                rasp[at + i] += (float) (0.10 * Math.sin(TAU * hz * s) * Math.exp(-s / 0.007) * Math.min(1, s / 0.0008));
            }
        }
        return finish(crossfadeLoop(rasp, RATE / 4), 0.5f);
    }

    /** A crumb of dry soil letting go and pattering onto canvas. */
    float[] crumble(int variant) {
        float[] out = seconds(0.26);
        for (int g = 0; g < 26; g++) {
            double late = rnd.nextDouble();
            grain(out, 0.002 + 0.17 * late * late, 900 + 1900 * rnd.nextDouble() + variant * 120, (1 - 0.7 * late) * (0.2 + 0.5 * rnd.nextDouble()));
        }
        partial(out, 170 + 20 * variant, 0.35, 0.020);
        return finish(soften(lowPass(out, 4200)), 0.45f);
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

    /** Somebody stopping for a moment: in through the nose, and a longer way out. */
    float[] breath() {
        float[] out = seconds(2.3);
        float[] in = noise(out.length);
        float[] low = lowPass(in.clone(), 900);
        float[] high = lowPass(in, 2600);
        for (int i = 0; i < out.length; i++) {
            double t = i / (double) RATE;
            double drawn = t < 0.85 ? Math.pow(Math.sin(Math.PI * t / 0.85), 1.6) : 0;
            double let = t > 1.0 ? Math.pow(Math.sin(Math.PI * Math.pow((t - 1.0) / 1.3, 0.62)), 1.4) : 0;
            out[i] = (float) (0.55 * drawn * (high[i] - 0.8 * low[i]) + let * (0.7 * low[i] + 0.25 * high[i]));
        }
        return finish(soften(out), 0.40f);
    }

    /** Polite wooden knock: nothing to dig here. */
    float[] knock() {
        float[] out = seconds(0.16);
        partial(out, 190, 1, 0.030);
        partial(out, 412, 0.45, 0.018);
        return finish(soften(out), 0.45f);
    }

    /** Three small coins dropped into a palm. */
    float[] coins() {
        float[] out = seconds(0.62);
        double[] at = {0, 0.075, 0.17};
        double[] hz = {2310, 2790, 2520};
        for (int c = 0; c < 3; c++) {
            for (int i = (int) (at[c] * RATE); i < out.length; i++) {
                double t = i / (double) RATE - at[c];
                out[i] += (float) (Math.min(1, t / 0.002) * (1 - 0.18 * c)
                        * (Math.sin(TAU * hz[c] * t) * Math.exp(-t / 0.085)
                        + 0.55 * Math.sin(TAU * hz[c] * 1.53 * t) * Math.exp(-t / 0.045)
                        + 0.30 * Math.sin(TAU * hz[c] * 0.52 * t) * Math.exp(-t / 0.030)));
            }
        }
        return finish(soften(out), 0.5f);
    }

    /** Meadow turf: mostly a low, cushioned thud, with a breath of grass around it. */
    float[] turfStep(int variant) {
        float[] out = seconds(0.28);
        float[] brush = lowPass(noise(out.length), 1500 + variant * 250);
        float[] low = lowPass(noise(out.length), 170);
        for (int i = 0; i < out.length; i++) {
            double t = i / (double) RATE;
            out[i] = (float) (Math.sin(TAU * (72 + variant * 5 - 60 * t) * t) * 0.55 * Math.exp(-t / 0.050)
                    + low[i] * 3.4 * Math.exp(-t / 0.050)
                    + brush[i] * 0.34 * Math.exp(-Math.pow((t - 0.085 - variant * 0.010) / 0.050, 2)));
        }
        return finish(soften(out), 0.42f);
    }

    /** Shallows: a gentle patter of drops rather than a stomp. */
    float[] splashStep(int variant) {
        float[] out = seconds(0.60);
        float[] n = lowPass(noise(out.length), 2700);
        float[] low = lowPass(n.clone(), 520);
        for (int i = 0; i < out.length; i++) {
            double t = i / (double) RATE;
            out[i] = (float) ((n[i] - low[i]) * 0.55 * Math.exp(-Math.pow((t - 0.07) / 0.065, 2)));
        }
        for (int b = 0; b < 16; b++) {
            double late = rnd.nextDouble();
            bubble(out, 0.03 + 0.46 * late * late, 480 + rnd.nextDouble() * 1000 + variant * 70, 0.24 * (1 - 0.6 * late));
        }
        return finish(soften(out), 0.42f);
    }

    /** Cobbles and rubble: a crisp heel tap and a little loose grit. */
    float[] stoneStep(int variant) {
        float[] out = seconds(0.22);
        double pitch = 1 + 0.09 * variant;
        partial(out, 240 * pitch, 0.55, 0.018);
        partial(out, 1180 * pitch, 0.42, 0.011);
        partial(out, 1930 * pitch, 0.26, 0.007);
        for (int g = 0; g < 26; g++) {
            double late = rnd.nextDouble();
            grain(out, 0.004 + 0.13 * late * late, 1300 + 2600 * rnd.nextDouble(), 0.30 * (1 - 0.75 * late) * rnd.nextDouble());
        }
        return finish(soften(lowPass(out, 6500)), 0.40f);
    }

    /** Sixteen-second meadow breeze: filtered pink noise that swells and sinks like slow breath. */
    float[] breeze() {
        float[] pink = pinkNoise(RATE * 18);
        float[] leaves = lowPass(pink.clone(), 1500);
        float[] out = lowPass(pink, 360);
        float[] deep = lowPass(out.clone(), 70);
        for (int i = 0; i < out.length; i++) {
            // The leafy top only arrives with the stronger gusts. All swells repeat every 16 s, so the loop is seamless.
            double p = i / (16.0 * RATE);
            double gust = 0.5 + 0.34 * Math.sin(TAU * p) + 0.16 * Math.sin(TAU * 3 * p + 1.1);
            out[i] = (float) ((out[i] - deep[i]) * (0.45 + 0.55 * gust) + (leaves[i] - out[i]) * 0.16 * gust * gust);
        }
        return finish(crossfadeLoop(out, RATE * 2), 0.6f);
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

    /** Two notes from across the valley: falling, rising, cuckoo-low, or a quick pair. */
    float[] birdCall(int kind) {
        float[] out = seconds(1.7);
        double[][] pair = switch (kind) {
            case 0 -> new double[][] {{0, 0.22, 2960, 2900}, {0.29, 0.34, 2440, 2360}};
            case 1 -> new double[][] {{0, 0.16, 2150, 2230}, {0.24, 0.28, 2680, 2860}};
            case 2 -> new double[][] {{0, 0.24, 700, 690}, {0.42, 0.36, 556, 548}};
            default -> new double[][] {{0, 0.10, 3300, 3050}, {0.15, 0.13, 2780, 2600}};
        };
        for (double[] note : pair) {
            whistle(out, note[0], note[1], note[2], note[3], 0.8, 0);
        }
        return finish(echo(lowPass(out, 3600)), 0.5f); // distance takes the edge off
    }

    // --- long ago ------------------------------------------------------------------------

    /** Six seconds of a small wood fire: a low breath of flame, and sparks letting go. */
    float[] hearth() {
        int n = RATE * 6;
        float[] out = lowPass(noise(n + RATE), 240);
        float[] hiss = lowPass(noise(n + RATE), 2600);
        for (int i = 0; i < out.length; i++) {
            double p = i / (6.0 * RATE);
            double draw = 0.7 + 0.2 * Math.sin(TAU * 2 * p) + 0.1 * Math.sin(TAU * 5 * p + 2);
            out[i] = (float) (out[i] * 2.2 * draw + hiss[i] * 0.05 * draw);
        }
        for (int g = 0; g < 210; g++) {
            double loud = Math.pow(rnd.nextDouble(), 4);
            grain(out, rnd.nextDouble() * 6.8, 900 + 2600 * rnd.nextDouble(), 0.05 + 0.75 * loud);
        }
        return finish(crossfadeLoop(lowPass(out, 5200), RATE), 0.5f);
    }

    /** Somebody at work a field away: a few unhurried blows, the last one lighter. */
    float[] hammering(int variant) {
        int blows = 3 + variant;
        double gap = 0.52 + 0.05 * variant;
        float[] out = seconds(blows * gap + 1.4);
        for (int b = 0; b < blows; b++) {
            double at = b * gap + 0.018 * (rnd.nextDouble() - 0.5);
            double loud = b == blows - 1 ? 0.55 : 0.85 + 0.15 * rnd.nextDouble();
            for (int i = (int) (Math.max(0, at) * RATE); i < out.length; i++) {
                double t = i / (double) RATE - Math.max(0, at);
                out[i] += (float) (loud * Math.min(1, t / 0.0015) * (Math.sin(TAU * 1180 * t) * Math.exp(-t / 0.10)
                        + 0.55 * Math.sin(TAU * 1893 * t) * Math.exp(-t / 0.065) + 0.30 * Math.sin(TAU * 3120 * t) * Math.exp(-t / 0.030)
                        + 0.80 * Math.sin(TAU * 172 * t) * Math.exp(-t / 0.030)));
            }
        }
        return finish(soften(echo(lowPass(out, 2300))), 0.5f);
    }

    /** A bronze horn from the far side of the valley: it rises to one note, leans on it, and lets it fall. */
    float[] horn() {
        float[] out = seconds(5.2);
        double phase = 0;
        for (int i = 0; i < 3.4 * RATE; i++) {
            double t = i / (double) RATE;
            double hz = t < 1.05 ? 146.8 : 146.8 + (220.0 - 146.8) * Math.min(1, (t - 1.05) / 0.09);
            hz *= 1 + 0.004 * Math.sin(TAU * 4.6 * t) - 0.03 * Math.max(0, (t - 3.0) / 0.4);
            phase += TAU * hz / RATE;
            double swell = Math.min(1, t / 0.18) * Math.min(1, (3.4 - t) / 0.7) * (0.75 + 0.25 * Math.sin(Math.PI * t / 3.4));
            double brass = 0;
            for (int h = 1; h <= 6; h++) { // brighter as it is blown harder
                brass += Math.sin(phase * h) * Math.pow(0.62, h - 1) * Math.pow(swell, 0.6 * h);
            }
            out[i] = (float) (brass * swell);
        }
        return finish(soften(echo(echo(lowPass(out, 900)))), 0.5f);
    }

    /** Many boots in step on a hard road, coming no nearer and then gone. */
    float[] march() {
        float[] out = seconds(5.6);
        double gap = 0.54;
        for (int s = 0; s < 9; s++) {
            double near = Math.sin(Math.PI * (s + 1) / 10.0);
            for (int man = 0; man < 26; man++) { // never perfectly together
                double at = 0.05 + s * gap + 0.030 * rnd.nextGaussian() * 0.6 + 0.03;
                double loud = near * (0.5 + 0.5 * rnd.nextDouble());
                double hz = (s % 2 == 0 ? 118 : 104) + 26 * rnd.nextDouble();
                int start = (int) (Math.max(0, at) * RATE);
                for (int i = 0; i < 0.16 * RATE && start + i < out.length; i++) {
                    double t = i / (double) RATE;
                    out[start + i] += (float) (loud * Math.sin(TAU * hz * t) * Math.min(1, t / 0.003) * Math.exp(-t / 0.032));
                }
                grain(out, Math.max(0, at), 900 + 1500 * rnd.nextDouble(), 0.9 * loud); // hobnails
            }
        }
        return finish(soften(echo(echo(lowPass(out, 1100)))), 0.5f);
    }

    /** Coins put down one by one on a wooden table, by somebody taking care over it. */
    float[] counting() {
        float[] out = seconds(5.0);
        double at = 0.05;
        for (int c = 0; c < 7; c++) {
            double hz = 2250 + 520 * rnd.nextDouble();
            double loud = 0.75 + 0.25 * rnd.nextDouble();
            for (int i = (int) (at * RATE); i < out.length; i++) {
                double t = i / (double) RATE - at;
                out[i] += (float) (loud * Math.min(1, t / 0.0015) * (0.42 * Math.sin(TAU * hz * t) * Math.exp(-t / 0.060)
                        + 0.22 * Math.sin(TAU * hz * 1.53 * t) * Math.exp(-t / 0.034)
                        + 0.80 * Math.sin(TAU * 205 * t) * Math.exp(-t / 0.026) + 0.35 * Math.sin(TAU * 447 * t) * Math.exp(-t / 0.016)));
            }
            at += c == 4 ? 0.95 : 0.50 + 0.10 * rnd.nextDouble(); // loses count, and carries on
        }
        return finish(soften(echo(lowPass(out, 3000))), 0.5f);
    }

    /** The river going by, and something small going in. */
    float[] riverSplash() {
        float[] out = seconds(5.4);
        float[] n = lowPass(noise(out.length), 1100);
        float[] low = lowPass(n.clone(), 300);
        for (int i = 0; i < out.length; i++) {
            double t = i / (double) RATE;
            out[i] = (float) ((n[i] - low[i]) * 0.20 * Math.pow(Math.sin(Math.PI * t / 5.4), 0.8));
        }
        for (int b = 0; b < 150; b++) {
            double t = 0.4 + 4.4 * rnd.nextDouble();
            bubble(out, t, 330 + 700 * rnd.nextDouble(), 0.05 * Math.sin(Math.PI * t / 5.4));
        }
        bubble(out, 2.10, 420, 0.75); // plop
        bubble(out, 2.16, 610, 0.42);
        for (int b = 0; b < 12; b++) {
            double late = rnd.nextDouble();
            bubble(out, 2.17 + 0.45 * late, 800 + 900 * rnd.nextDouble(), 0.20 * (1 - 0.7 * late));
        }
        return finish(soften(lowPass(out, 3400)), 0.5f);
    }

    /** Four drops falling into still water under a high stone vault. */
    float[] drips() {
        float[] out = seconds(6.4);
        double[][] drops = {{0.10, 940}, {1.55, 1120}, {2.20, 860}, {3.85, 1010}};
        for (double[] d : drops) {
            bubble(out, d[0], d[1], 1);
            bubble(out, d[0] + 0.05, d[1] * 1.32, 0.4);
        }
        float[] dry = out.clone();
        for (int r = 0; r < 70; r++) { // the room answering, for longer than seems likely
            double late = 0.03 + 2.1 * Math.pow(rnd.nextDouble(), 1.4);
            double back = 0.20 * Math.exp(-late / 0.75) * (rnd.nextBoolean() ? 1 : -1);
            int delay = (int) (late * RATE);
            for (int i = delay; i < out.length; i++) {
                out[i] += (float) (dry[i - delay] * back);
            }
        }
        return finish(soften(lowPass(out, 3800)), 0.5f);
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

    /** One grain of grit: a click a few milliseconds long. */
    private void grain(float[] out, double at, double hz, double amp) {
        int start = (int) (at * RATE);
        double length = 0.0012 + 0.0022 * rnd.nextDouble();
        for (int i = 0; i < length * 6 * RATE && start + i < out.length; i++) {
            double t = i / (double) RATE;
            out[start + i] += (float) ((Math.sin(TAU * hz * t) + 0.5 * (rnd.nextDouble() - 0.5)) * amp
                    * Math.min(1, t / 0.0003) * Math.exp(-t / length));
        }
    }

    /** Equal energy per octave (Paul Kellet's filter): softer and more natural than white noise. */
    private float[] pinkNoise(int n) {
        float[] out = noise(n);
        double b0 = 0;
        double b1 = 0;
        double b2 = 0;
        for (int i = 0; i < n; i++) {
            double white = out[i];
            b0 = 0.99765 * b0 + white * 0.0990460;
            b1 = 0.96300 * b1 + white * 0.2965164;
            b2 = 0.57000 * b2 + white * 1.0526913;
            out[i] = (float) ((b0 + b1 + b2 + white * 0.1848) * 0.2);
        }
        return out;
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
