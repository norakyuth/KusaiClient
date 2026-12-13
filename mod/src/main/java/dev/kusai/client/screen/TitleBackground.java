package dev.kusai.client.screen;

import dev.kusai.client.KusaiClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/** Your own picture behind the main menu (PNG or JPG), black and white by default like the rest of KusaiClient. */
public final class TitleBackground {
    private static final Identifier ID = KusaiClient.id("title_background");
    private static String loadedPath;
    private static boolean loadedMono;
    private static int w, h;

    private TitleBackground() {}

    /** Draws the picture covering the screen. Returns false if there is no usable picture. */
    public static boolean draw(DrawContext ctx, int width, int height) {
        var cfg = KusaiClient.config;
        String p = cfg.titleBackgroundPath;
        if (p == null || p.isBlank()) return false;
        if (!p.equals(loadedPath) || loadedMono != cfg.titleBackgroundMono) {
            loadedPath = p;
            loadedMono = cfg.titleBackgroundMono;
            if (!load(Path.of(p), loadedMono)) { w = h = 0; }
        }
        if (w <= 0 || h <= 0) return false;
        float s = Math.max((float) width / w, (float) height / h);
        int dw = (int) Math.ceil(w * s), dh = (int) Math.ceil(h * s);
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, ID, (width - dw) / 2, (height - dh) / 2, 0, 0, dw, dh, w, h, w, h);
        return true;
    }

    private static boolean load(Path file, boolean mono) {
        try {
            byte[] png;
            String n = file.getFileName().toString().toLowerCase();
            if (n.endsWith(".png")) {
                png = Files.readAllBytes(file);
            } else {
                // Minecraft only reads PNG, so turn JPG pictures into PNG first
                java.awt.image.BufferedImage img = javax.imageio.ImageIO.read(file.toFile());
                if (img == null) return false;
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                javax.imageio.ImageIO.write(img, "png", out);
                png = out.toByteArray();
            }
            NativeImage image;
            try (InputStream in = new java.io.ByteArrayInputStream(png)) { image = NativeImage.read(in); }
            if (mono) {
                for (int y = 0; y < image.getHeight(); y++) {
                    for (int x = 0; x < image.getWidth(); x++) {
                        int c = image.getColorArgb(x, y);
                        int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
                        int l = (r * 299 + g * 587 + b * 114) / 1000;
                        image.setColorArgb(x, y, (c & 0xFF000000) | (l << 16) | (l << 8) | l);
                    }
                }
            }
            w = image.getWidth();
            h = image.getHeight();
            MinecraftClient.getInstance().getTextureManager().registerTexture(ID, new NativeImageBackedTexture(ID::toString, image));
            return true;
        } catch (Exception e) {
            KusaiClient.LOG.warn("Could not load the main menu picture {}", file, e);
            return false;
        }
    }

    /** Opens the computer's own file picker; when a picture is chosen, it becomes the menu background. */
    public static void choose() {
        Thread t = new Thread(() -> {
            String chosen;
            try (MemoryStack stack = MemoryStack.stackPush()) {
                PointerBuffer filters = stack.mallocPointer(3);
                filters.put(stack.UTF8("*.png")).put(stack.UTF8("*.jpg")).put(stack.UTF8("*.jpeg")).flip();
                String start = new File(System.getProperty("user.home"), "Pictures").getAbsolutePath() + File.separator;
                chosen = TinyFileDialogs.tinyfd_openFileDialog("Choose a main menu picture", start, filters, "Pictures (PNG, JPG)", false);
            } catch (Throwable e) {
                KusaiClient.LOG.warn("File picker failed", e);
                chosen = null;
            }
            if (chosen == null) return;
            String path = chosen;
            MinecraftClient.getInstance().execute(() -> {
                var cfg = KusaiClient.config;
                cfg.titleBackgroundPath = path;
                cfg.titleBackground = "custom";
                cfg.save();
            });
        }, "kusai-picture-picker");
        t.setDaemon(true);
        t.start();
    }
}
