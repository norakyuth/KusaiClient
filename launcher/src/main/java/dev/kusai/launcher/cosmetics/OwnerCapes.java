package dev.kusai.launcher.cosmetics;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.kusai.launcher.content.KusaiPacks;
import dev.kusai.launcher.core.Dirs;
import dev.kusai.launcher.core.Http;
import dev.kusai.launcher.core.Json;
import org.w3c.dom.Node;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.stream.ImageInputStream;
import javax.swing.SwingUtilities;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/**
 * Capes the owner publishes on the owner website (the capes/ folder of the KusaiClient GitHub project). They show
 * for every player in Capes &amp; Skins. A cape file is a PNG, JPG or GIF (animated GIFs become animated capes):
 * either a picture for the back of the cape, or a texture in Minecraft's 64x32 cape layout (twice as wide as tall).
 * A copy is kept on disk, so capes still work offline; capes the owner deletes disappear at the next start.
 */
public final class OwnerCapes {
    private OwnerCapes() {}

    public static final String RAW = "https://raw.githubusercontent.com/" + KusaiPacks.REPO + "/main/capes/";
    /** Cape ids in Settings.selectedCape start with this. */
    public static final String PREFIX = "owner:";
    private static final int MAX_FRAMES = 60;

    private static Path dir() { return Dirs.ensure(Dirs.cache().resolve("owner-capes")); }

    /** Loads the copy on disk now (fast), then checks GitHub for changes; onChange runs on the Swing thread. */
    public static void start(Runnable onChange) {
        try {
            Path saved = dir().resolve("capes.json");
            if (Files.exists(saved)) apply(decode(Files.readString(saved), false));
        } catch (Exception e) {
            System.err.println("Could not load saved owner capes: " + e);
        }
        Thread t = new Thread(() -> {
            try {
                Http.Response r = Http.get(RAW + "capes.json?t=" + System.currentTimeMillis() / 60000);
                List<CapeLibrary.Cape> list;
                if (r.status() == 404) { list = List.of(); hidden = java.util.Set.of(); }
                else if (!r.ok()) throw new IOException("HTTP " + r.status());
                else {
                    list = decode(r.body(), true);
                    Files.writeString(dir().resolve("capes.json"), r.body(), StandardCharsets.UTF_8);
                }
                if (r.status() == 404) Files.deleteIfExists(dir().resolve("capes.json"));
                SwingUtilities.invokeLater(() -> { apply(list); if (onChange != null) onChange.run(); });
            } catch (Exception e) {
                System.err.println("Could not check the owner's capes: " + e);
            }
        }, "owner-capes");
        t.setDaemon(true);
        t.start();
    }

    /** Built-in capes the owner deleted on the owner website (from the last capes.json read). */
    private static volatile java.util.Set<String> hidden = java.util.Set.of();

    private static void apply(List<CapeLibrary.Cape> list) {
        CapeLibrary.setOwnerCapes(list, hidden);
    }

    /** Reads capes.json; downloads cape files that are missing (only when online is true). */
    private static List<CapeLibrary.Cape> decode(String json, boolean online) {
        List<CapeLibrary.Cape> out = new ArrayList<>();
        JsonObject root = com.google.gson.JsonParser.parseString(json).getAsJsonObject();
        java.util.Set<String> h = new java.util.HashSet<>();
        for (JsonElement e : Json.arr(root, "hidden")) if (e.isJsonPrimitive()) h.add(e.getAsString());
        hidden = h;
        for (JsonElement e : Json.arr(root, "capes")) {
            try {
                JsonObject o = e.getAsJsonObject();
                String file = Json.str(o, "file", "");
                String low = file.toLowerCase(Locale.ROOT);
                if (file.isBlank() || file.contains("/") || file.contains("\\") || file.contains("..")
                        || !(low.endsWith(".png") || low.endsWith(".gif") || low.endsWith(".jpg") || low.endsWith(".jpeg"))) continue;
                long size = Json.num(o, "size", 0);
                Path local = dir().resolve(file);
                if (online && (!Files.exists(local) || (size > 0 && Files.size(local) != size))) {
                    Files.write(local, Http.getBytes(RAW + file.replace(" ", "%20")));
                }
                if (!Files.exists(local)) continue;
                String name = Json.str(o, "name", "");
                CapeLibrary.Cape c = build(PREFIX + file, name.isBlank() ? file.replaceAll("\\.[^.]+$", "") : name, Files.readAllBytes(local));
                if (c != null) out.add(c);
            } catch (Exception ex) {
                System.err.println("Skipped an owner cape: " + ex);
            }
        }
        if (online) { // forget files of capes the owner deleted
            try (var s = Files.list(dir())) {
                List<String> keep = out.stream().map(c -> c.id().substring(PREFIX.length())).toList();
                s.filter(p -> !p.getFileName().toString().equals("capes.json") && !keep.contains(p.getFileName().toString()))
                        .forEach(p -> { try { Files.delete(p); } catch (IOException ignored) {} });
            } catch (IOException ignored) {}
        }
        return out;
    }

    /** Turns the uploaded picture into a cape. */
    static CapeLibrary.Cape build(String id, String name, byte[] bytes) throws IOException {
        List<BufferedImage> frames = new ArrayList<>();
        int delay = readFrames(bytes, frames);
        if (frames.isEmpty()) throw new IOException("not a picture");
        if (frames.size() > MAX_FRAMES) { // keep the animation's length, drop frames in between
            List<BufferedImage> fewer = new ArrayList<>();
            double step = frames.size() / (double) MAX_FRAMES;
            for (int i = 0; i < MAX_FRAMES; i++) fewer.add(frames.get((int) (i * step)));
            delay = (int) Math.round(delay * step);
            frames = fewer;
        }
        BufferedImage first = frames.get(0);
        boolean layout = first.getWidth() == first.getHeight() * 2; // already a Minecraft cape texture
        Color edge = average(first);
        return CapeLibrary.uploaded(id, name, edge, frames.toArray(new BufferedImage[0]), Math.max(20, delay), layout);
    }

    private static Color average(BufferedImage img) {
        long r = 0, g = 0, b = 0, n = 0;
        for (int y = 0; y < img.getHeight(); y += Math.max(1, img.getHeight() / 32))
            for (int x = 0; x < img.getWidth(); x += Math.max(1, img.getWidth() / 32)) {
                int c = img.getRGB(x, y);
                if ((c >>> 24) < 128) continue;
                r += (c >> 16) & 255; g += (c >> 8) & 255; b += c & 255; n++;
            }
        if (n == 0) return Color.BLACK;
        return new Color((int) (r / n * 0.6), (int) (g / n * 0.6), (int) (b / n * 0.6));
    }

    /** Reads every frame (a still picture has one); returns the time between frames in milliseconds. */
    private static int readFrames(byte[] bytes, List<BufferedImage> out) throws IOException {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> it = ImageIO.getImageReaders(in);
            if (!it.hasNext()) throw new IOException("not a picture");
            ImageReader reader = it.next();
            reader.setInput(in);
            if (!"gif".equalsIgnoreCase(reader.getFormatName())) {
                out.add(argb(reader.read(0)));
                reader.dispose();
                return 50;
            }
            // GIF: draw each frame onto the full canvas, the way browsers show it
            int w = -1, h = -1;
            IIOMetadata sm = reader.getStreamMetadata();
            if (sm != null) {
                Node lsd = child(sm.getAsTree("javax_imageio_gif_stream_1.0"), "LogicalScreenDescriptor");
                if (lsd != null) { w = attr(lsd, "logicalScreenWidth", -1); h = attr(lsd, "logicalScreenHeight", -1); }
            }
            int n = reader.getNumImages(true);
            BufferedImage canvas = null;
            long total = 0;
            for (int i = 0; i < n; i++) {
                BufferedImage f = reader.read(i);
                Node meta = reader.getImageMetadata(i).getAsTree("javax_imageio_gif_image_1.0");
                Node desc = child(meta, "ImageDescriptor"), gce = child(meta, "GraphicControlExtension");
                int x = desc == null ? 0 : attr(desc, "imageLeftPosition", 0), y = desc == null ? 0 : attr(desc, "imageTopPosition", 0);
                if (canvas == null) {
                    if (w <= 0 || h <= 0) { w = f.getWidth() + x; h = f.getHeight() + y; }
                    canvas = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
                }
                BufferedImage before = copy(canvas);
                Graphics2D g = canvas.createGraphics();
                g.drawImage(f, x, y, null);
                g.dispose();
                out.add(copy(canvas));
                int d = gce == null ? 10 : attr(gce, "delayTime", 10);
                total += (d <= 1 ? 10 : d) * 10L;
                String disposal = gce == null ? "none" : ((org.w3c.dom.Element) gce).getAttribute("disposalMethod");
                if ("restoreToBackgroundColor".equals(disposal)) {
                    Graphics2D c = canvas.createGraphics();
                    c.setComposite(AlphaComposite.Clear);
                    c.fillRect(x, y, f.getWidth(), f.getHeight());
                    c.dispose();
                } else if ("restoreToPrevious".equals(disposal)) {
                    canvas = before;
                }
            }
            reader.dispose();
            return (int) Math.max(20, total / Math.max(1, out.size()));
        }
    }

    private static BufferedImage argb(BufferedImage src) {
        BufferedImage out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return out;
    }

    private static BufferedImage copy(BufferedImage src) { return argb(src); }

    private static Node child(Node n, String name) {
        for (Node c = n.getFirstChild(); c != null; c = c.getNextSibling()) if (c.getNodeName().equals(name)) return c;
        return null;
    }

    private static int attr(Node n, String name, int def) {
        try { return Integer.parseInt(((org.w3c.dom.Element) n).getAttribute(name)); } catch (Exception e) { return def; }
    }
}
