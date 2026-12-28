package dev.kusai.launcher.cosmetics;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.kusai.launcher.content.KusaiPacks;
import dev.kusai.launcher.core.Dirs;
import dev.kusai.launcher.core.Http;
import dev.kusai.launcher.core.Json;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Shield styles the owner publishes on the owner website (the shields/ folder of the KusaiClient GitHub project).
 * A style is a PNG, JPG or GIF (animated GIFs become animated shields) that covers the whole front of the shield, rim included (the style brings its own border).
 * Players pick one in the game's Wardrobe (Shield tab). A copy is kept on disk, so shields work offline too.
 */
public final class OwnerShields {
    private OwnerShields() {}

    public static final String RAW = "https://raw.githubusercontent.com/" + KusaiPacks.REPO + "/main/shields/";
    public static final String PREFIX = "shield:";
    /** Size of the picture on the shield's front (12x22, rim included; drawn full size so it stays sharp). */
    static final int ART_W = 240, ART_H = 440, MAX_FRAMES = 30;

    public record Shield(String id, String name, Path file) {}

    private static volatile List<Shield> list = List.of();

    public static List<Shield> list() { return list; }

    static Path dir() { return Dirs.ensure(Dirs.cache().resolve("owner-shields")); }

    /** Loads the copy on disk now, then checks GitHub for changes in the background. */
    public static void start(Runnable onChange) {
        try {
            Path saved = dir().resolve("shields.json");
            if (Files.exists(saved)) list = decode(Files.readString(saved), false);
        } catch (Exception e) {
            System.err.println("Could not load saved shields: " + e);
        }
        Thread t = new Thread(() -> {
            try {
                Http.Response r = Http.get(RAW + "shields.json?t=" + System.currentTimeMillis() / 60000);
                if (r.status() == 404) {
                    list = List.of();
                    Files.deleteIfExists(dir().resolve("shields.json"));
                } else {
                    if (!r.ok()) throw new IOException("HTTP " + r.status());
                    list = decode(r.body(), true);
                    Files.writeString(dir().resolve("shields.json"), r.body(), StandardCharsets.UTF_8);
                }
                if (onChange != null) javax.swing.SwingUtilities.invokeLater(onChange);
            } catch (Exception e) {
                System.err.println("Could not check the owner's shields: " + e);
            }
        }, "owner-shields");
        t.setDaemon(true);
        t.start();
    }

    private static List<Shield> decode(String json, boolean online) {
        List<Shield> out = new ArrayList<>();
        JsonObject root = com.google.gson.JsonParser.parseString(json).getAsJsonObject();
        for (JsonElement e : Json.arr(root, "shields")) {
            try {
                JsonObject o = e.getAsJsonObject();
                String file = Json.str(o, "file", "");
                String low = file.toLowerCase(Locale.ROOT);
                if (file.isBlank() || file.contains("/") || file.contains("\\") || file.contains("..")
                        || !(low.endsWith(".png") || low.endsWith(".gif") || low.endsWith(".jpg") || low.endsWith(".jpeg"))) continue;
                long size = Json.num(o, "size", 0);
                Path local = dir().resolve(file);
                if (online && (!Files.exists(local) || (size > 0 && Files.size(local) != size)))
                    Files.write(local, Http.getBytes(RAW + file.replace(" ", "%20")));
                if (!Files.exists(local)) continue;
                String name = Json.str(o, "name", "");
                out.add(new Shield(PREFIX + file, name.isBlank() ? file.replaceAll("\\.[^.]+$", "") : name, local));
            } catch (Exception ex) {
                System.err.println("Skipped a shield: " + ex);
            }
        }
        if (online) { // forget files of shields the owner deleted
            try (var s = Files.list(dir())) {
                List<String> keep = out.stream().map(x -> x.file().getFileName().toString()).toList();
                s.filter(p -> !p.getFileName().toString().equals("shields.json") && !keep.contains(p.getFileName().toString()))
                        .forEach(p -> { try { Files.delete(p); } catch (IOException ignored) {} });
            } catch (IOException ignored) {}
        }
        return out;
    }

    /** Puts every shield style into {@code kusai/shields/} with an index, for the game's Wardrobe. */
    public static void writeToGame(Path kusaiDir) {
        try {
            Path sd = Dirs.ensure(kusaiDir.resolve("shields"));
            Path index = sd.resolve("index.txt");
            java.util.Map<String, String> old = new java.util.HashMap<>();
            if (Files.exists(index))
                for (String line : Files.readAllLines(index)) {
                    String[] p = line.split("\t");
                    if (p.length >= 6) old.put(p[1], p[5]);
                }
            StringBuilder out = new StringBuilder();
            java.util.Set<String> keep = new java.util.HashSet<>();
            for (Shield s : list) {
                String file = s.id().replaceAll("[^A-Za-z0-9_.-]", "_") + ".png";
                String stamp = dev.kusai.launcher.Main.VERSION + "-" + Files.size(s.file()) + "-" + ART_W;
                keep.add(file);
                int[] info = {1, 0};
                String[] prev = null;
                if (stamp.equals(old.get(file)) && Files.exists(sd.resolve(file))) {
                    for (String line : Files.readAllLines(index)) {
                        String[] p = line.split("\t");
                        if (p.length >= 6 && p[1].equals(file)) prev = p;
                    }
                }
                if (prev != null) { info[0] = Integer.parseInt(prev[2]); info[1] = Integer.parseInt(prev[3]); }
                else info = writeStrip(Files.readAllBytes(s.file()), sd.resolve(file));
                out.append(s.id()).append('\t').append(file).append('\t').append(info[0]).append('\t').append(info[1]).append('\t')
                        .append(s.name().replace('\t', ' ')).append('\t').append(stamp).append('\n');
            }
            Files.writeString(index, out.toString());
            try (var files = Files.list(sd)) {
                for (Path p : files.toList()) {
                    String n = p.getFileName().toString();
                    if (n.endsWith(".png") && !keep.contains(n)) Files.deleteIfExists(p);
                }
            }
        } catch (Exception e) {
            System.err.println("[KusaiClient] Could not prepare the shields: " + e);
        }
    }

    /** Fits every frame onto the shield's face (cover fit) and stacks them in one picture; returns {frames, ms}. */
    private static int[] writeStrip(byte[] bytes, Path dest) throws IOException {
        List<BufferedImage> frames = new ArrayList<>();
        int delay = OwnerCapes.readFrames(bytes, frames);
        if (frames.isEmpty()) throw new IOException("not a picture");
        if (frames.size() > MAX_FRAMES) {
            List<BufferedImage> fewer = new ArrayList<>();
            double step = frames.size() / (double) MAX_FRAMES;
            for (int i = 0; i < MAX_FRAMES; i++) fewer.add(frames.get((int) (i * step)));
            delay = (int) Math.round(delay * step);
            frames = fewer;
        }
        BufferedImage strip = new BufferedImage(ART_W, ART_H * frames.size(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = strip.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        for (int i = 0; i < frames.size(); i++) {
            BufferedImage f = frames.get(i);
            double k = Math.max(ART_W / (double) f.getWidth(), ART_H / (double) f.getHeight());
            int w = (int) Math.ceil(f.getWidth() * k), h = (int) Math.ceil(f.getHeight() * k);
            g.setClip(0, i * ART_H, ART_W, ART_H);
            g.setColor(Color.BLACK);
            g.fillRect(0, i * ART_H, ART_W, ART_H);
            g.drawImage(f, (ART_W - w) / 2, i * ART_H + (ART_H - h) / 2, w, h, null);
        }
        g.dispose();
        ImageIO.write(strip, "png", dest.toFile());
        return new int[]{frames.size(), frames.size() > 1 ? Math.max(20, delay) : 0};
    }

    /** Moving pictures for a shield's tile in Capes &amp; Skins. */
    public record Preview(BufferedImage[] frames, int ms) {}

    private static final java.util.Map<String, Preview> PREVIEWS = new java.util.concurrent.ConcurrentHashMap<>();

    /** The shield's frames, cut to the shield's shape and made {@code w} x {@code h} (kept after the first time). */
    public static Preview preview(Shield s, int w, int h) {
        try {
            String key = s.id() + "@" + Files.size(s.file()) + "@" + w;
            Preview p = PREVIEWS.get(key);
            if (p != null) return p;
            List<BufferedImage> frames = new ArrayList<>();
            int delay = OwnerCapes.readFrames(Files.readAllBytes(s.file()), frames);
            if (frames.size() > MAX_FRAMES) {
                List<BufferedImage> fewer = new ArrayList<>();
                double step = frames.size() / (double) MAX_FRAMES;
                for (int i = 0; i < MAX_FRAMES; i++) fewer.add(frames.get((int) (i * step)));
                delay = (int) Math.round(delay * step);
                frames = fewer;
            }
            BufferedImage[] out = new BufferedImage[frames.size()];
            for (int i = 0; i < out.length; i++) {
                BufferedImage f = frames.get(i), img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = img.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                double k = Math.max(w / (double) f.getWidth(), h / (double) f.getHeight());
                int dw = (int) Math.ceil(f.getWidth() * k), dh = (int) Math.ceil(f.getHeight() * k);
                g.drawImage(f, (w - dw) / 2, (h - dh) / 2, dw, dh, null);
                g.dispose();
                out[i] = img;
            }
            p = new Preview(out, Math.max(20, delay));
            PREVIEWS.put(key, p);
            return p;
        } catch (Exception e) {
            System.err.println("[KusaiClient] Could not preview shield " + s.id() + ": " + e);
            return null;
        }
    }

    /** The normal Minecraft shield (iron rim, oak planks), flat, for the "Normal shield" tile. */
    public static BufferedImage plainShield(int w, int h) {
        BufferedImage img = new BufferedImage(12, 22, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 22; y++)
            for (int x = 0; x < 12; x++) {
                boolean rim = x == 0 || x == 11 || y == 0 || y == 21;
                int c;
                if (rim) c = (x + y) % 3 == 0 ? 0xFF9EA3A8 : 0xFF7F858B;
                else {
                    boolean seam = x == 4 || x == 8;
                    int shade = ((x * 7 + y * 3) % 5) * 6;
                    c = seam ? 0xFF4E3820 : (0xFF000000 | Math.min(255, 0x7A + shade - 10) << 16 | Math.min(255, 0x58 + shade / 2) << 8 | 0x33);
                }
                img.setRGB(x, y, c);
            }
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        int dw = Math.round(h * 12f / 22f);
        g.drawImage(img, (w - dw) / 2, 0, dw, h, null);   // nearest neighbour keeps the pixel look
        g.dispose();
        return out;
    }
}
