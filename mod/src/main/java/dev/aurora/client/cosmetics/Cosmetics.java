package dev.aurora.client.cosmetics;

import dev.aurora.client.AuroraClient;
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
 * Loads the cape and skin the launcher wrote into {@code <game dir>/aurora/}.
 * They are applied to the local player only, so they are visible on your own screen.
 */
public final class Cosmetics {
    private static AssetInfo.TextureAsset cape;
    private static AssetInfo.TextureAsset skin;
    private static PlayerSkinType skinModel;

    private Cosmetics() {}

    public static Path dir() {
        return MinecraftClient.getInstance().runDirectory.toPath().resolve("aurora");
    }

    public static void load(MinecraftClient client) {
        Path d = dir();
        cape = register(client, d.resolve("cape.png"), AuroraClient.id("cosmetics/cape"));
        skin = register(client, d.resolve("skin.png"), AuroraClient.id("cosmetics/skin"));
        skinModel = null;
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
            AuroraClient.LOG.warn("Could not load cosmetic {}", file, e);
            return null;
        }
    }

    public static SkinTextures apply(SkinTextures base) {
        if (base == null) return null;
        boolean useCape = AuroraClient.config.showCape && cape != null;
        boolean useSkin = AuroraClient.config.showCustomSkin && skin != null;
        if (!useCape && !useSkin) return base;
        return new SkinTextures(
                useSkin ? skin : base.body(),
                useCape ? cape : base.cape(),
                useCape ? cape : base.elytra(),
                useSkin && skinModel != null ? skinModel : base.model(),
                base.secure());
    }
}
