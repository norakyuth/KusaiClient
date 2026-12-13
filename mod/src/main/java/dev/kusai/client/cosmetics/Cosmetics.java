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
        cape = register(client, d.resolve("cape.png"), KusaiClient.id("cosmetics/cape"));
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
                useCape ? cape : base.cape(),
                useCape ? cape : base.elytra(),
                useSkin && skinModel != null ? skinModel : useDefault ? PlayerSkinType.WIDE : base.model(),
                base.secure());
    }
}
