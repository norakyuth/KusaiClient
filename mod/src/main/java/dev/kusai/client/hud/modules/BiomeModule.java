package dev.kusai.client.hud.modules;

import dev.kusai.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class BiomeModule extends HudModule {
    public BiomeModule() { super("biome", "Biome", -4, 84); defaultOn = false; }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        if (client.player == null || client.world == null) { textBox(ctx, client, x, y, "Biome: Plains"); return; }
        String b = client.world.getBiome(client.player.getBlockPos()).getKey().map(k -> k.getValue().getPath()).orElse("unknown");
        textBox(ctx, client, x, y, "Biome: " + nice(b));
    }
}
