package dev.kusai.client.screen;

import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Drawing pieces shared with the launcher's look: pixel lettering, lightning, aura and switches. */
public final class KusaiDraw {
    private KusaiDraw() {}

    private static final Map<Character, String[]> GLYPHS = Map.ofEntries(
            Map.entry('K', new String[]{"X...X", "X..X.", "X.X..", "XX...", "X.X..", "X..X.", "X...X"}),
            Map.entry('U', new String[]{"X...X", "X...X", "X...X", "X...X", "X...X", "X...X", ".XXX."}),
            Map.entry('S', new String[]{".XXXX", "X....", "X....", ".XXX.", "....X", "....X", "XXXX."}),
            Map.entry('A', new String[]{".XXX.", "X...X", "X...X", "XXXXX", "X...X", "X...X", "X...X"}),
            Map.entry('I', new String[]{"XXX", ".X.", ".X.", ".X.", ".X.", ".X.", "XXX"}));

    public static int pixelWidth(String text, int px) {
        int w = 0;
        for (int i = 0; i < text.length(); i++) {
            String[] g = GLYPHS.get(text.charAt(i));
            w += (g == null ? 3 : g[0].length()) + (i > 0 ? 1 : 0);
        }
        return w * px;
    }

    /** Blocky 3D letters: a dark extruded side, then the white face. */
    public static void pixelText(DrawContext ctx, String text, int x, int y, int px, int depth) {
        for (int d = depth; d >= 1; d--) drawGlyphs(ctx, text, x + d, y + d, px, d == depth ? 0xFF000000 : 0xFF3A3A3A);
        drawGlyphs(ctx, text, x, y, px, 0xFFFFFFFF);
    }

    private static void drawGlyphs(DrawContext ctx, String text, int x, int y, int px, int color) {
        int cx = x;
        for (int i = 0; i < text.length(); i++) {
            String[] g = GLYPHS.get(text.charAt(i));
            if (g == null) { cx += 4 * px; continue; }
            for (int r = 0; r < g.length; r++)
                for (int c = 0; c < g[r].length(); c++)
                    if (g[r].charAt(c) == 'X') ctx.fill(cx + c * px, y + r * px, cx + (c + 1) * px, y + (r + 1) * px, color);
            cx += (g[0].length() + 1) * px;
        }
    }

    /** Letter-spaced small caps line, like the launcher's "C L I E N T". */
    public static String spaced(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            if (i > 0) b.append(' ');
            b.append(s.charAt(i));
        }
        return b.toString();
    }

    /** A lightning bolt made by midpoint displacement, as a list of points. */
    public static List<int[]> bolt(Random rnd, int x1, int y1, int x2, int y2, int detail) {
        List<int[]> pts = new ArrayList<>();
        pts.add(new int[]{x1, y1});
        split(rnd, pts, x1, y1, x2, y2, Math.max(4, Math.abs(y2 - y1) / 3), detail);
        pts.add(new int[]{x2, y2});
        return pts;
    }

    private static void split(Random rnd, List<int[]> pts, int x1, int y1, int x2, int y2, int off, int depth) {
        if (depth <= 0) return;
        int mx = (x1 + x2) / 2 + rnd.nextInt(off * 2 + 1) - off;
        int my = (y1 + y2) / 2;
        split(rnd, pts, x1, y1, mx, my, Math.max(1, off / 2), depth - 1);
        pts.add(new int[]{mx, my});
        split(rnd, pts, mx, my, x2, y2, Math.max(1, off / 2), depth - 1);
    }

    /** Draws a bolt with a soft glow; {@code dark} makes the black storm bolt used in the launcher. */
    public static void drawBolt(DrawContext ctx, List<int[]> pts, float alpha, boolean dark) {
        int a = Math.max(0, Math.min(255, (int) (alpha * 255)));
        if (a == 0) return;
        int core = dark ? (a << 24) : (a << 24) | 0xFFFFFF;
        int glow = dark ? ((a / 3) << 24) | 0x202020 : ((a / 4) << 24) | 0xFFFFFF;
        for (int i = 1; i < pts.size(); i++) {
            int[] p = pts.get(i - 1), q = pts.get(i);
            line(ctx, p[0], p[1], q[0], q[1], 3, glow);
            line(ctx, p[0], p[1], q[0], q[1], 1, core);
        }
    }

    private static void line(DrawContext ctx, int x1, int y1, int x2, int y2, int w, int color) {
        int steps = Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1));
        int h = w / 2;
        int lx = Integer.MIN_VALUE, ly = Integer.MIN_VALUE;
        for (int s = 0; s <= steps; s++) {
            int x = x1 + (x2 - x1) * s / Math.max(1, steps);
            int y = y1 + (y2 - y1) * s / Math.max(1, steps);
            if (x == lx && y == ly) continue;
            lx = x; ly = y;
            ctx.fill(x - h, y - h, x - h + w, y - h + w, color);
        }
    }

    /** A pill switch: white with a black knob when on, dark grey when off. */
    public static void toggle(DrawContext ctx, int x, int y, boolean on, float anim) {
        int w = 22, h = 11;
        ctx.fill(x, y, x + w, y + h, on ? 0xFFFFFFFF : 0xFF2A2A2A);
        ctx.drawStrokedRectangle(x, y, w, h, on ? 0xFFFFFFFF : 0xFF555555);
        int kx = x + 1 + Math.round(anim * (w - h));
        ctx.fill(kx, y + 1, kx + h - 2, y + h - 1, on ? 0xFF000000 : 0xFF9A9A9A);
    }

    /** Soft white glow rings around a rectangle. */
    public static void aura(DrawContext ctx, int x, int y, int w, int h, float pulse) {
        for (int i = 14; i > 0; i -= 2) {
            int a = (int) ((6 + 16 * pulse) * (1f - i / 15f));
            ctx.fill(x - i, y - i, x + w + i, y + h + i, (a << 24) | 0xFFFFFF);
        }
    }

    /** A box with softly cut corners. */
    public static void box(DrawContext ctx, int x, int y, int w, int h, int color) {
        ctx.fill(x + 2, y, x + w - 2, y + 1, color);
        ctx.fill(x + 1, y + 1, x + w - 1, y + 2, color);
        ctx.fill(x, y + 2, x + w, y + h - 2, color);
        ctx.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, color);
        ctx.fill(x + 2, y + h - 1, x + w - 2, y + h, color);
    }

    public static void outline(DrawContext ctx, int x, int y, int w, int h, int color) {
        ctx.fill(x + 2, y, x + w - 2, y + 1, color);
        ctx.fill(x + 2, y + h - 1, x + w - 2, y + h, color);
        ctx.fill(x, y + 2, x + 1, y + h - 2, color);
        ctx.fill(x + w - 1, y + 2, x + w, y + h - 2, color);
        ctx.fill(x + 1, y + 1, x + 2, y + 2, color);
        ctx.fill(x + w - 2, y + 1, x + w - 1, y + 2, color);
        ctx.fill(x + 1, y + h - 2, x + 2, y + h - 1, color);
        ctx.fill(x + w - 2, y + h - 2, x + w - 1, y + h - 1, color);
    }

    /** Draws one of the {@link Icons}, {@code size} wide and tall, tinted with {@code color}. */
    public static void icon(DrawContext ctx, String icon, int x, int y, int size, int color) {
        if (icon == null) return;
        ctx.drawTexture(net.minecraft.client.gl.RenderPipelines.GUI_TEXTURED,
                net.minecraft.util.Identifier.of("kusai", "textures/gui/icons/" + icon + ".png"),
                x, y, 0, 0, size, size, 64, 64, 64, 64, color);
    }

    // ---------------------------------------------------------------- textures from the launcher's look

    private static net.minecraft.util.Identifier tex(String path) {
        return net.minecraft.util.Identifier.of("kusai", "textures/gui/" + path + ".png");
    }

    private static void texture(DrawContext ctx, String path, int x, int y, int w, int h, int texW, int texH, int color) {
        ctx.drawTexture(net.minecraft.client.gl.RenderPipelines.GUI_TEXTURED, tex(path), x, y, 0, 0, w, h, texW, texH, texW, texH, color);
    }

    /** The KusaiClient logo: the pixel K with the lightning bolt on its black tile. */
    public static void logo(DrawContext ctx, int x, int y, int size) {
        texture(ctx, "logo", x, y, size, size, 128, 128, 0xFFFFFFFF);
    }

    /** The 3D pixel "KUSAI" title from the launcher, {@code w} wide. Returns its height. */
    public static int title(DrawContext ctx, int x, int y, int w) {
        int h = Math.round(w * 100f / 388f);
        texture(ctx, "title", x, y, w, h, 388, 100, 0xFFFFFFFF);
        return h;
    }

    public static int titleHeight(int w) {
        return Math.round(w * 100f / 388f);
    }

    /** A shaded, glowing icon for a mod tile. */
    public static void tileIcon(DrawContext ctx, String icon, int x, int y, int size, int color) {
        texture(ctx, "tiles/" + icon, x, y, size, size, 128, 128, color);
    }

    /** A soft round light centred on (cx, cy). */
    public static void glow(DrawContext ctx, int cx, int cy, int radius, int color) {
        texture(ctx, "glow", cx - radius, cy - radius, radius * 2, radius * 2, 128, 128, color);
    }

    /** The launcher's aura: slow drifting lights inside a rectangle, brighter during a lightning flash. */
    public static void auraFill(DrawContext ctx, int x, int y, int w, int h, float flash) {
        double t = System.currentTimeMillis() / 1000.0;
        int r = Math.max(w, h) * 2 / 3;
        float[][] blobs = {{0.20f, 0.25f, 0.11f, 0f}, {0.80f, 0.30f, 0.08f, 1.7f}, {0.55f, 0.85f, 0.10f, 3.1f}, {0.15f, 0.80f, 0.07f, 4.4f}};
        for (float[] b : blobs) {
            int bx = x + (int) (w * (b[0] + 0.18 * Math.sin(t * b[2] * 2 + b[3])));
            int by = y + (int) (h * (b[1] + 0.15 * Math.cos(t * b[2] * 2.6 + b[3])));
            float pulse = 0.5f + 0.5f * (float) Math.sin(t * 0.8 + b[3]);
            int a = Math.min(255, (int) (14 + 12 * pulse + 70 * flash));
            glow(ctx, bx, by, r, (a << 24) | 0xFFFFFF);
        }
    }

    /** A thunder rumble through Minecraft's own sound, quiet and a little different each time. */
    public static void thunder(float strength) {
        var c = net.minecraft.client.MinecraftClient.getInstance();
        if (!dev.kusai.client.KusaiClient.config.thunderSound) return;
        float pitch = 0.75f + (float) Math.random() * 0.4f;
        c.getSoundManager().play(net.minecraft.client.sound.PositionedSoundInstance.ui(
                net.minecraft.sound.SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, pitch, 0.18f + 0.22f * strength));
    }

    /** A bolt with branches: the main bolt plus a couple of short forks. */
    public static List<List<int[]>> storm(Random rnd, int x1, int y1, int x2, int y2) {
        List<List<int[]>> all = new ArrayList<>();
        List<int[]> main = bolt(rnd, x1, y1, x2, y2, 6);
        all.add(main);
        int forks = 1 + rnd.nextInt(3);
        for (int i = 0; i < forks && main.size() > 4; i++) {
            int[] p = main.get(2 + rnd.nextInt(main.size() - 3));
            int len = Math.max(10, Math.abs(y2 - y1) / 3);
            all.add(bolt(rnd, p[0], p[1], p[0] + (rnd.nextBoolean() ? 1 : -1) * (len / 2 + rnd.nextInt(len)), p[1] + len, 4));
        }
        return all;
    }
}
