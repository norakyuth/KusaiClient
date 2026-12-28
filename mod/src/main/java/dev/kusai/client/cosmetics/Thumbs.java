package dev.kusai.client.cosmetics;

import dev.kusai.client.KusaiClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Small animated pictures of capes and shields for the Wardrobe's picture tiles. */
public final class Thumbs {
    private Thumbs() {}

    /** A strip of {@code frames} small pictures, each {@code w} x {@code h}. */
    public record Thumb(Identifier id, int frames, int w, int h, int ms) {}

    private static final Map<String, Thumb> CACHE = new HashMap<>();
    private static final java.util.Set<String> FAILED = new java.util.HashSet<>();
    private static long lastLoad;
    private static int counter;

    /** The cape's outside (10x16 of each 64x32 frame), or null while it is still being made. */
    public static Thumb cape(Cosmetics.CapeEntry e) {
        return get("cape:" + e.file(), Cosmetics.dir().resolve("capes").resolve(e.file()), e.frames(), e.ms(), 40, 64, 1 / 64.0, 1 / 32.0, 10 / 64.0, 16 / 32.0);
    }

    /** The shield's whole front, or null while it is still being made. */
    public static Thumb shield(Shields.Entry e) {
        return get("shield:" + e.file(), Cosmetics.dir().resolve("shields").resolve(e.file()), e.frames(), e.ms(), 48, 88, 0, 0, 1, 1);
    }

    private static Thumb get(String key, Path file, int frames, int ms, int tw, int th, double rx, double ry, double rw, double rh) {
        long stamp;
        try { stamp = Files.getLastModifiedTime(file).toMillis(); } catch (Exception ex) { return null; }
        String k = key + "@" + stamp;
        Thumb t = CACHE.get(k);
        if (t != null || FAILED.contains(k)) return t;
        long now = System.currentTimeMillis();
        if (now - lastLoad < 40) return null;            // one picture at a time, so opening the tab doesn't freeze the game
        lastLoad = now;
        int n = Math.max(1, frames);
        try (InputStream in = Files.newInputStream(file); NativeImage src = NativeImage.read(in)) {
            int fh = src.getHeight() / n, fw = src.getWidth();
            NativeImage out = new NativeImage(tw, th * n, true);
            int x0 = (int) Math.round(fw * rx), y0 = (int) Math.round(fh * ry), cw = Math.max(1, (int) Math.round(fw * rw)), ch = Math.max(1, (int) Math.round(fh * rh));
            for (int f = 0; f < n; f++)
                for (int y = 0; y < th; y++)
                    for (int x = 0; x < tw; x++) {           // average the source pixels under each small pixel
                        int sx1 = x0 + x * cw / tw, sx2 = Math.max(sx1 + 1, x0 + (x + 1) * cw / tw);
                        int sy1 = f * fh + y0 + y * ch / th, sy2 = Math.max(sy1 + 1, f * fh + y0 + (y + 1) * ch / th);
                        long a = 0, r = 0, g = 0, b = 0, c = 0;
                        for (int sy = sy1; sy < sy2; sy += Math.max(1, (sy2 - sy1) / 4))
                            for (int sx = sx1; sx < sx2; sx += Math.max(1, (sx2 - sx1) / 4)) {
                                int p = src.getColorArgb(Math.min(fw - 1, sx), Math.min(src.getHeight() - 1, sy));
                                a += p >>> 24; r += (p >> 16) & 255; g += (p >> 8) & 255; b += p & 255; c++;
                            }
                        out.setColorArgb(x, f * th + y, (int) (a / c) << 24 | (int) (r / c) << 16 | (int) (g / c) << 8 | (int) (b / c));
                    }
            Identifier id = KusaiClient.id("thumbs/t" + (counter++));
            MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(id::toString, out));
            t = new Thumb(id, n, tw, th, Math.max(16, ms <= 0 ? 50 : ms));
            CACHE.put(k, t);
            return t;
        } catch (Exception ex) {
            KusaiClient.LOG.warn("Could not make a preview of {}", file.getFileName(), ex);
            FAILED.add(k);
            return null;
        }
    }

    /** Draws the current frame, fitted inside w x h and centred. */
    public static void draw(DrawContext ctx, Thumb t, int x, int y, int w, int h) {
        double k = Math.min(w / (double) t.w(), h / (double) t.h());
        int dw = (int) Math.round(t.w() * k), dh = (int) Math.round(t.h() * k);
        int f = (int) ((System.currentTimeMillis() / t.ms()) % t.frames());
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, t.id(), x + (w - dw) / 2, y + (h - dh) / 2, 0, f * t.h(), dw, dh, t.w(), t.h(), t.w(), t.h() * t.frames());
    }
}
