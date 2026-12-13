package dev.kusai.launcher.ui;

import dev.kusai.launcher.core.Settings;

import javax.sound.sampled.*;
import java.awt.KeyboardFocusManager;
import java.util.Random;

/**
 * Thunder made in code (no sound files): a sharp crack of noise followed by a deep, rolling rumble.
 * Plays with the lightning on the title, only while the launcher is the active window.
 */
public final class Thunder {
    private Thunder() {}

    private static final float RATE = 22050f;
    private static final AudioFormat FORMAT = new AudioFormat(RATE, 16, 1, true, false);
    private static volatile byte[][] variants;
    private static volatile long lastPlay;
    private static volatile boolean broken;

    /** Builds a few different thunder sounds in the background so the first strike has no delay. */
    public static void prepare() {
        Thread t = new Thread(() -> {
            byte[][] v = new byte[4][];
            for (int i = 0; i < v.length; i++) v[i] = synth(new Random(1234L + i * 77L), i);
            variants = v;
        }, "thunder-synth");
        t.setDaemon(true);
        t.start();
    }

    /** Call when lightning strikes; {@code strength} 0..1 sets the loudness. */
    public static void strike(float strength) {
        if (broken || variants == null || !Settings.get().thunderSound || Aura.isPaused()) return;
        if (KeyboardFocusManager.getCurrentKeyboardFocusManager().getActiveWindow() == null) return;
        long now = System.currentTimeMillis();
        if (now - lastPlay < 2500) return; // don't stack rumbles on top of each other
        lastPlay = now;
        byte[] pcm = variants[(int) (Math.random() * variants.length)];
        Thread t = new Thread(() -> play(pcm, strength), "thunder");
        t.setDaemon(true);
        t.start();
    }

    private static void play(byte[] pcm, float strength) {
        try {
            Thread.sleep(80 + (long) (Math.random() * 250)); // sound arrives just after the flash
            Clip clip = AudioSystem.getClip();
            clip.open(FORMAT, pcm, 0, pcm.length);
            if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                FloatControl gain = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
                float db = -14f + 8f * Math.max(0, Math.min(1, strength));
                gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), db)));
            }
            clip.addLineListener(e -> { if (e.getType() == LineEvent.Type.STOP) clip.close(); });
            clip.start();
        } catch (InterruptedException ignored) {
        } catch (Exception | LinkageError e) {
            broken = true; // no sound device: stay quiet from now on
        }
    }

    /** Crack (filtered white noise, a few ms) + rumble (brown noise, low-passed, with rolling bursts). */
    static byte[] synth(Random r, int seed) {
        float seconds = 2.6f + r.nextFloat() * 1.4f;
        int n = (int) (RATE * seconds);
        float[] out = new float[n];
        // rolling bursts: a few later "booms" that make it rumble instead of just fade
        int bursts = 3 + r.nextInt(4);
        float[] bt = new float[bursts], ba = new float[bursts];
        for (int i = 0; i < bursts; i++) { bt[i] = 0.15f + r.nextFloat() * (seconds * 0.6f); ba[i] = 0.4f + r.nextFloat() * 0.6f; }

        float brown = 0, lp1 = 0, lp2 = 0, hpPrev = 0, hpOut = 0, crackLp = 0, rPrev = 0, rHp = 0, rPrev2 = 0, rHp2 = 0;
        float cutoff = 0.075f + seed * 0.01f; // low-pass amount for the rumble
        for (int i = 0; i < n; i++) {
            float t = i / RATE;
            float white = r.nextFloat() * 2 - 1;
            // crack: bright noise burst at the very start
            float crackEnv = (float) Math.exp(-t * 38) * (t < 0.004f ? t / 0.004f : 1);
            hpOut = 0.92f * (hpOut + white - hpPrev); hpPrev = white; // high-pass
            crackLp += 0.5f * (hpOut - crackLp);
            float crack = crackLp * crackEnv * 0.9f;
            // rumble: brown noise, two low-pass stages
            brown = (brown + white * 0.02f) * 0.998f;
            lp1 += cutoff * (brown - lp1);
            lp2 += cutoff * (lp1 - lp2);
            float env = (float) (Math.min(1, t / 0.06f) * Math.exp(-t * (1.1f + seed * 0.12f)));
            for (int b = 0; b < bursts; b++) {
                float d = t - bt[b];
                if (d > 0) env += ba[b] * (float) (Math.min(1, d / 0.08f) * Math.exp(-d * 2.2f)) * 0.6f;
            }
            // remove the very lowest frequencies (under ~50 Hz) that small speakers can't play
            rHp = 0.978f * (rHp + lp2 - rPrev); rPrev = lp2;
            rHp2 = 0.978f * (rHp2 + rHp - rPrev2); rPrev2 = rHp;
            float rumble = rHp2 * env * 120f;
            out[i] = crack + rumble;
        }
        // normalise and fade out the tail
        float peak = 1e-6f;
        for (float v : out) peak = Math.max(peak, Math.abs(v));
        byte[] pcm = new byte[n * 2];
        int fade = (int) (RATE * 0.4f);
        for (int i = 0; i < n; i++) {
            float v = out[i] / peak * 0.9f;
            if (i > n - fade) v *= (n - i) / (float) fade;
            int s = Math.round(v * 32767);
            pcm[i * 2] = (byte) s;
            pcm[i * 2 + 1] = (byte) (s >> 8);
        }
        return pcm;
    }
}
