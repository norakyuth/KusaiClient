package dev.kusai.client.cosmetics;

import dev.kusai.client.KusaiClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Shield styles from the owner website (the launcher puts them in {@code kusai/shields/}). The chosen style is
 * painted on the front of YOUR shield: in first person, on your player and on the menu avatar.
 */
public final class Shields {
    private Shields() {}

    /** One shield style: a strip of pictures (frames) for the shield's face. */
    public record Entry(String id, String file, int frames, int ms, String name) {}

    /** True while the game draws the items of your own player (set by the held-item mixins). */
    public static final ThreadLocal<Boolean> MINE = ThreadLocal.withInitial(() -> false);

    private static final int SCALE = 6;
    private static Identifier[] textures;
    private static int frameMs = 50;
    private static String currentId;

    private static Path dir() { return Cosmetics.dir(); }

    public static List<Entry> list() {
        List<Entry> out = new ArrayList<>();
        try {
            Path index = dir().resolve("shields").resolve("index.txt");
            if (!Files.exists(index)) return out;
            for (String line : Files.readAllLines(index)) {
                String[] p = line.split("\t");
                if (p.length >= 5) out.add(new Entry(p[0], p[1], Integer.parseInt(p[2]), Integer.parseInt(p[3]), p[4]));
            }
        } catch (Exception e) {
            KusaiClient.LOG.warn("Could not read the shield list", e);
        }
        return out;
    }

    public static String currentId() { return currentId == null ? "none" : currentId; }

    /** At game start: put the style you picked last time back on. */
    public static void load(MinecraftClient client) {
        try {
            Path f = dir().resolve("shield_id.txt");
            String id = Files.exists(f) ? Files.readString(f).trim() : "none";
            Entry pick = null;
            for (Entry e : list()) if (e.id().equals(id)) pick = e;
            apply(client, pick);
        } catch (Exception e) {
            KusaiClient.LOG.warn("Could not load the shield style", e);
        }
    }

    /** Use another shield style right now (null = the normal shield). */
    public static void wear(Entry entry) {
        try {
            Files.writeString(dir().resolve("shield_id.txt"), entry == null ? "none" : entry.id());
        } catch (Exception ignored) {}
        apply(MinecraftClient.getInstance(), entry);
    }

    private static void apply(MinecraftClient client, Entry entry) {
        textures = null;
        currentId = entry == null ? "none" : entry.id();
        if (entry == null) return;
        try (InputStream stripIn = Files.newInputStream(dir().resolve("shields").resolve(entry.file()));
             InputStream baseIn = client.getResourceManager().getResourceOrThrow(Identifier.ofVanilla("textures/entity/shield_base_nopattern.png")).getInputStream()) {
            NativeImage strip = NativeImage.read(stripIn), base = NativeImage.read(baseIn);
            int n = Math.max(1, entry.frames()), fw = strip.getWidth(), fh = strip.getHeight() / n;
            int bs = base.getWidth() / 64;                 // a resource pack may use a bigger shield texture
            Identifier[] out = new Identifier[n];
            for (int i = 0; i < n; i++) {
                NativeImage img = new NativeImage(64 * SCALE, 64 * SCALE, true);
                for (int y = 0; y < 64 * SCALE; y++)        // the normal shield, made bigger: the wood rim, back and handle
                    for (int x = 0; x < 64 * SCALE; x++)
                        img.setColorArgb(x, y, base.getColorArgb(Math.min(base.getWidth() - 1, x * bs / SCALE), Math.min(base.getHeight() - 1, y * bs / SCALE)));
                int ax = 2 * SCALE, ay = 2 * SCALE, aw = 10 * SCALE, ah = 20 * SCALE; // the face, inside the rim
                for (int y = 0; y < ah; y++)
                    for (int x = 0; x < aw; x++) {
                        int c = strip.getColorArgb(Math.min(fw - 1, x * fw / aw), Math.min(strip.getHeight() - 1, i * fh + y * fh / ah));
                        img.setColorArgb(ax + x, ay + y, c | 0xFF000000);
                    }
                Identifier id = KusaiClient.id("cosmetics/shield_" + i);
                client.getTextureManager().registerTexture(id, new NativeImageBackedTexture(id::toString, img));
                out[i] = id;
            }
            strip.close();
            base.close();
            frameMs = Math.max(16, entry.ms() <= 0 ? 50 : entry.ms());
            textures = out;
        } catch (Exception e) {
            KusaiClient.LOG.warn("Could not load shield style {}", entry.id(), e);
        }
    }

    /** The texture to draw on your shield now, or null for the normal shield. */
    public static Identifier current() {
        Identifier[] t = textures;
        if (t == null || !MINE.get()) return null;
        return t[(int) ((System.currentTimeMillis() / frameMs) % t.length)];
    }
}
