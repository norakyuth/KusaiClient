package dev.kusai.client.screen;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.Random;

/**
 * The black-and-white stage behind the main menu: a dark sky, a blocky skyline far away, beams of light,
 * fog on the horizon, ash floating up and a glowing ring on the floor where the avatar stands.
 */
public final class TitleScene {
    private TitleScene() {}

    private static int[] far, near;
    private static int builtFor = -1;
    private static final float[][] ASH = new float[70][4];

    static {
        Random r = new Random(7);
        for (float[] a : ASH) { a[0] = r.nextFloat(); a[1] = r.nextFloat(); a[2] = 0.3f + r.nextFloat(); a[3] = r.nextFloat() * 6.28f; }
    }

    /** The y of the horizon line. */
    public static int horizon(int h) { return (int) (h * 0.64f); }

    public static void draw(DrawContext ctx, int w, int h, float flash, float mouseX) {
        double t = System.currentTimeMillis() / 1000.0;
        int hz = horizon(h);
        // sky and floor
        ctx.fillGradient(0, 0, w, hz, 0xFF030303, 0xFF1B1B1B);
        ctx.fillGradient(0, hz, w, h, 0xFF121212, 0xFF020202);

        // beams of light behind the skyline
        float[][] beams = {{0.47f, 1.0f, 0.0f}, {0.79f, 1.3f, 1.9f}, {0.93f, 0.8f, 3.7f}, {0.22f, 0.6f, 5.1f}};
        for (float[] b : beams) {
            int bx = (int) (w * b[0]);
            float p = 0.55f + 0.45f * (float) Math.sin(t * 0.9 + b[2]);
            p = Math.min(1, p + flash * 0.6f);
            for (int k = 6; k >= 1; k--) {
                int a = (int) ((7 - k) * 5 * p * b[1]);
                ctx.fillGradient(bx - k * 2, 0, bx + k * 2 + 1, hz, (a / 4 << 24) | 0xFFFFFF, (a << 24) | 0xFFFFFF);
            }
            int core = (int) (170 * p * b[1]);
            ctx.fillGradient(bx, 0, bx + 1, hz, (core / 5 << 24) | 0xFFFFFF, (Math.min(255, core) << 24) | 0xFFFFFF);
        }

        // fog glow on the horizon
        ctx.fillGradient(0, hz - h / 5, w, hz, 0x00FFFFFF, ((int) (26 + 60 * flash) << 24) | 0xFFFFFF);

        // blocky skyline, two layers that drift a little with the mouse
        if (builtFor != w) build(w);
        float par = (mouseX / Math.max(1, w) - 0.5f);
        skyline(ctx, far, w, hz, 4, (int) (-par * 6 + t * 1.5) , flash > 0 ? 0xFF2A2A2A : 0xFF151515);
        skyline(ctx, near, w, hz, 7, (int) (-par * 14 + t * 3), flash > 0 ? 0xFF1C1C1C : 0xFF0A0A0A);

        // floor lines getting closer together towards the horizon
        for (int i = 1; i <= 9; i++) {
            float f = i / 9f;
            int y = hz + (int) ((h - hz) * f * f);
            ctx.fill(0, y, w, y + 1, ((int) (10 + 14 * f) << 24) | 0xFFFFFF);
        }
        ctx.fill(0, hz, w, hz + 1, 0x40FFFFFF);

        // ash floating up
        for (float[] a : ASH) {
            float y = (float) ((a[1] - t * 0.02 * a[2]) % 1.0);
            if (y < 0) y += 1;
            int x = (int) (w * (a[0] + 0.02 * Math.sin(t * 0.7 + a[3])));
            int yy = (int) (h * y);
            int al = (int) (60 + 90 * (0.5 + 0.5 * Math.sin(t * 2 + a[3])));
            int s = a[2] > 1.1f ? 2 : 1;
            ctx.fill(x, yy, x + s, yy + s, (al << 24) | 0xFFFFFF);
        }

        // vignette
        ctx.fillGradient(0, 0, w, h / 4, 0xB0000000, 0x00000000);
        ctx.fillGradient(0, h - h / 4, w, h, 0x00000000, 0xC0000000);
        int steps = 16, sw = Math.max(1, w / 5 / steps);
        for (int i = 0; i < steps; i++) {
            int a = (int) (150 * Math.pow(1 - i / (float) steps, 2));
            ctx.fill(i * sw, 0, i * sw + sw, h, a << 24);
            ctx.fill(w - i * sw - sw, 0, w - i * sw, h, a << 24);
        }
    }

    private static void build(int w) {
        builtFor = w;
        far = heights(new Random(11), 400, 6, 26);
        near = heights(new Random(23), 300, 3, 16);
    }

    private static int[] heights(Random r, int n, int min, int max) {
        int[] hs = new int[n];
        int i = 0;
        while (i < n) {
            int run = 1 + r.nextInt(4);
            int v = min + r.nextInt(max - min);
            if (r.nextInt(7) == 0) v = max + 6 + r.nextInt(12); // a tower
            for (int j = 0; j < run && i < n; j++) hs[i++] = v + (r.nextInt(5) == 0 ? 2 : 0);
        }
        return hs;
    }

    private static void skyline(DrawContext ctx, int[] hs, int w, int base, int step, int offset, int color) {
        int n = hs.length;
        for (int x = -step; x < w + step; x += step) {
            int idx = Math.floorMod((x + offset) / step, n);
            int hh = hs[idx] * step / 4;
            int sx = x - Math.floorMod(x + offset, step);
            ctx.fill(sx, base - hh, sx + step, base, color);
        }
    }

    /**
     * The glowing ring on the floor. Draw the back half before the avatar and the front half after it,
     * so the player stands inside the ring.
     */
    public static void ring(DrawContext ctx, int cx, int cy, int rx, boolean front, float bright) {
        double t = System.currentTimeMillis() / 1000.0;
        int scale = Math.max(1, (int) MinecraftClient.getInstance().getWindow().getScaleFactor());
        float ry = rx * 0.24f;
        if (!front) {
            KusaiDraw.glow(ctx, cx, cy, (int) (rx * 1.25f), ((int) (70 + 60 * bright) << 24) | 0xFFFFFF);
            KusaiDraw.glow(ctx, cx, cy, (int) (rx * 0.6f), ((int) (60 + 50 * bright) << 24) | 0xFFFFFF);
        }
        var m = ctx.getMatrices();
        m.pushMatrix();
        m.scale(1f / scale, 1f / scale);
        int n = Math.max(120, rx * scale * 2);
        float px = cx * scale, py = cy * scale, pr = rx * scale, pry = ry * scale;
        for (int ring = 0; ring < 2; ring++) {
            float rr = ring == 0 ? 1f : 0.86f;
            for (int i = 0; i < n; i++) {
                double ang = i * Math.PI * 2 / n;
                boolean isFront = Math.sin(ang) > 0;
                if (isFront != front) continue;
                int x = (int) (px + Math.cos(ang) * pr * rr), y = (int) (py + Math.sin(ang) * pry * rr);
                double hi = 0.5 + 0.5 * Math.cos(ang - t * 1.4);
                int a = (int) ((ring == 0 ? 90 + 150 * hi : 40 + 50 * hi) * (0.7 + 0.3 * bright));
                int th = ring == 0 ? 2 * scale / 2 + 1 : 1;
                ctx.fill(x, y, x + th, y + th, (Math.min(255, a) << 24) | 0xFFFFFF);
            }
        }
        m.popMatrix();
    }
}
