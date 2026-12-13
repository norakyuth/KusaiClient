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
}
