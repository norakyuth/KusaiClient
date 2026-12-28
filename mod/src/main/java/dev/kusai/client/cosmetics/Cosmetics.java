package dev.kusai.client.cosmetics;

import dev.kusai.client.KusaiClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.AssetInfo;
import net.minecraft.util.Identifier;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Loads the cape and skin the launcher wrote into {@code <game dir>/kusai/}.
 * They are applied to the local player only, so they are visible on your own screen.
 */
public final class Cosmetics {
    private static AssetInfo.TextureAsset cape;
    /** Frames of an animated cape (cape.png is then a strip of frames, cape_anim.txt says "frames ms"). */
    private static AssetInfo.TextureAsset[] capeFrames;
    private static int capeFrameMs = 50;
    private static AssetInfo.TextureAsset skin;
    private static PlayerSkinType skinModel;
    /** KusaiClient's own default avatar skin, for players who have no skin of their own. */
    private static AssetInfo.TextureAsset defaultSkin;

    private Cosmetics() {}

    public static Path dir() {
        return MinecraftClient.getInstance().runDirectory.toPath().resolve("kusai");
    }

    public static void load(MinecraftClient client) {
        Path d = dir();
        capeFrames = loadAnimatedCape(client, d);
        cape = capeFrames != null ? capeFrames[0] : register(client, d.resolve("cape.png"), KusaiClient.id("cosmetics/cape"));
        skin = register(client, d.resolve("skin.png"), KusaiClient.id("cosmetics/skin"));
        skinModel = null;
        if (defaultSkin == null) {
            try (InputStream in = Cosmetics.class.getResourceAsStream("/assets/kusai/textures/skin/default.png")) {
                if (in != null) {
                    Identifier id = KusaiClient.id("cosmetics/default_skin");
                    client.getTextureManager().registerTexture(id, new NativeImageBackedTexture(id::toString, NativeImage.read(in)));
                    defaultSkin = new AssetInfo.TextureAssetInfo(id, id);
                }
            } catch (Exception e) {
                KusaiClient.LOG.warn("Could not load the default KusaiClient skin", e);
            }
        }
        try {
            Path model = d.resolve("skin_model.txt");
            if (Files.exists(model)) {
                skinModel = Files.readString(model).trim().equalsIgnoreCase("slim") ? PlayerSkinType.SLIM : PlayerSkinType.WIDE;
            }
        } catch (Exception ignored) {
        }
    }

    private static AssetInfo.TextureAsset register(MinecraftClient client, Path file, Identifier id) {
        if (!Files.isRegularFile(file)) return null;
        try (InputStream in = Files.newInputStream(file)) {
            NativeImage image = NativeImage.read(in);
            client.getTextureManager().registerTexture(id, new NativeImageBackedTexture(id::toString, image));
            return new AssetInfo.TextureAssetInfo(id, id);
        } catch (Exception e) {
            KusaiClient.LOG.warn("Could not load cosmetic {}", file, e);
            return null;
        }
    }

    private static AssetInfo.TextureAsset[] loadAnimatedCape(MinecraftClient client, Path d) {
        Path info = d.resolve("cape_anim.txt"), file = d.resolve("cape.png");
        if (!Files.isRegularFile(info) || !Files.isRegularFile(file)) return null;
        try (InputStream in = Files.newInputStream(file)) {
            String[] parts = Files.readString(info).trim().split("\\s+");
            int n = Integer.parseInt(parts[0]);
            capeFrameMs = parts.length > 1 ? Math.max(16, Integer.parseInt(parts[1])) : 50;
            NativeImage strip = NativeImage.read(in);
            int w = strip.getWidth(), fh = strip.getHeight() / n;
            if (n < 1 || fh < 1) { strip.close(); return null; }
            AssetInfo.TextureAsset[] out = new AssetInfo.TextureAsset[n];
            for (int i = 0; i < n; i++) {
                NativeImage f = new NativeImage(w, fh, true);
                for (int y = 0; y < fh; y++) for (int x = 0; x < w; x++) f.setColorArgb(x, y, strip.getColorArgb(x, i * fh + y));
                Identifier id = KusaiClient.id("cosmetics/cape_" + i);
                client.getTextureManager().registerTexture(id, new NativeImageBackedTexture(id::toString, f));
                out[i] = new AssetInfo.TextureAssetInfo(id, id);
            }
            strip.close();
            return out;
        } catch (Exception e) {
            KusaiClient.LOG.warn("Could not load the animated cape", e);
            return null;
        }
    }

    /** One cape the launcher put in {@code kusai/capes/} for the Wardrobe. */
    public record CapeEntry(String id, String file, int frames, int ms, String name) {}

    /** Every cape you can switch to in the Wardrobe (written by the launcher at each start). */
    public static java.util.List<CapeEntry> wardrobe() {
        java.util.List<CapeEntry> out = new java.util.ArrayList<>();
        try {
            Path index = dir().resolve("capes").resolve("index.txt");
            if (!Files.exists(index)) return out;
            for (String line : Files.readAllLines(index)) {
                String[] p = line.split("\t");
                if (p.length >= 5) out.add(new CapeEntry(p[0], p[1], Integer.parseInt(p[2]), Integer.parseInt(p[3]), p[4]));
            }
        } catch (Exception e) {
            KusaiClient.LOG.warn("Could not read the cape list", e);
        }
        return out;
    }

    private static String currentId;

    /** The id of the cape you are wearing ("none" for no cape). */
    public static String currentId() {
        if (currentId == null) {
            try {
                Path f = dir().resolve("cape_id.txt");
                currentId = Files.exists(f) ? Files.readString(f).trim() : (cape != null ? "?" : "none");
            } catch (Exception e) {
                currentId = "none";
            }
        }
        return currentId;
    }

    /** Wear another cape right now (null = no cape). The launcher picks the same cape next time. */
    public static void wear(CapeEntry entry) {
        MinecraftClient client = MinecraftClient.getInstance();
        Path d = dir();
        try {
            Path png = d.resolve("cape.png"), anim = d.resolve("cape_anim.txt");
            if (entry == null) {
                Files.deleteIfExists(png);
                Files.deleteIfExists(anim);
            } else {
                Files.copy(d.resolve("capes").resolve(entry.file()), png, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                if (entry.frames() > 1) Files.writeString(anim, entry.frames() + " " + entry.ms());
                else Files.deleteIfExists(anim);
            }
            String id = entry == null ? "none" : entry.id();
            Files.writeString(d.resolve("cape_choice.txt"), id);
            Files.writeString(d.resolve("cape_id.txt"), id);
            currentId = id;
            capeFrames = loadAnimatedCape(client, d);
            cape = capeFrames != null ? capeFrames[0] : register(client, png, KusaiClient.id("cosmetics/cape"));
            if (entry != null && !KusaiClient.config.showCape) {
                KusaiClient.config.showCape = true;
                KusaiClient.config.save();
            }
        } catch (Exception e) {
            KusaiClient.LOG.warn("Could not change the cape", e);
        }
    }

    /** The cape picture to show right now (the current frame of an animated cape). */
    private static AssetInfo.TextureAsset currentCape() {
        AssetInfo.TextureAsset[] f = capeFrames;
        if (f == null) return cape;
        return f[(int) ((System.currentTimeMillis() / capeFrameMs) % f.length)];
    }

    public static SkinTextures apply(SkinTextures base) {
        if (base == null) return null;
        boolean useCape = KusaiClient.config.showCape && cape != null;
        boolean useSkin = KusaiClient.config.showCustomSkin && skin != null;
        // offline players with no skin of their own wear the KusaiClient avatar instead of Steve/Alex
        String token = MinecraftClient.getInstance().getSession().getAccessToken();
        boolean offline = token == null || token.length() <= 40;
        boolean useDefault = !useSkin && offline && defaultSkin != null && KusaiClient.config.showCustomSkin;
        if (!useCape && !useSkin && !useDefault) return base;
        return new SkinTextures(
                useSkin ? skin : useDefault ? defaultSkin : base.body(),
                useCape ? currentCape() : base.cape(),
                useCape ? currentCape() : base.elytra(),
                useSkin && skinModel != null ? skinModel : useDefault ? PlayerSkinType.WIDE : base.model(),
                base.secure());
    }
}
