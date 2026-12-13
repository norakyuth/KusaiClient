package dev.kusai.client.hud.modules;

import dev.kusai.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class HealthModule extends HudModule {
    public HealthModule() { super("health", "Health", -4, 116); defaultOn = false; }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        if (client.player == null) { textBox(ctx, client, x, y, "Health: 20 / 20"); return; }
        textBox(ctx, client, x, y, String.format("Health: %.0f / %.0f", client.player.getHealth(), client.player.getMaxHealth()));
    }
}
