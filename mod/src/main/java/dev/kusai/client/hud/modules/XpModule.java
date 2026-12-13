package dev.kusai.client.hud.modules;

import dev.kusai.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class XpModule extends HudModule {
    public XpModule() { super("xp", "XP Level", -4, 148); defaultOn = false; }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        if (client.player == null) { textBox(ctx, client, x, y, "XP: level 0"); return; }
        textBox(ctx, client, x, y, "XP: level " + client.player.experienceLevel + " (" + Math.round(client.player.experienceProgress * 100) + "%)");
    }
}
