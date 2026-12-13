package dev.kusai.client.hud.modules;

import dev.kusai.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class DimensionModule extends HudModule {
    public DimensionModule() { super("dimension", "Dimension", -4, 276); defaultOn = false; }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        String d = client.world == null ? "overworld" : client.world.getRegistryKey().getValue().getPath();
        textBox(ctx, client, x, y, "Dimension: " + nice(d));
    }
}
