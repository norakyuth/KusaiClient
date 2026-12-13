package dev.kusai.client.hud.modules;

import dev.kusai.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class LightModule extends HudModule {
    public LightModule() { super("light", "Light Level", -4, 100); defaultOn = false; }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        if (client.player == null || client.world == null) { textBox(ctx, client, x, y, "Light: 15"); return; }
        var pos = client.player.getBlockPos();
        int block = client.world.getLightLevel(net.minecraft.world.LightType.BLOCK, pos);
        int sky = client.world.getLightLevel(net.minecraft.world.LightType.SKY, pos);
        textBox(ctx, client, x, y, "Light: " + block + " (sky " + sky + ")");
    }
}
