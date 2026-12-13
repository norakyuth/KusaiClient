package dev.kusai.client.hud.modules;

import dev.kusai.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class HungerModule extends HudModule {
    public HungerModule() { super("hunger", "Hunger & Saturation", -4, 132); defaultOn = false; }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        if (client.player == null) { textBox(ctx, client, x, y, "Food: 20 (5.0)"); return; }
        var h = client.player.getHungerManager();
        textBox(ctx, client, x, y, String.format("Food: %d (%.1f)", h.getFoodLevel(), h.getSaturationLevel()));
    }
}
