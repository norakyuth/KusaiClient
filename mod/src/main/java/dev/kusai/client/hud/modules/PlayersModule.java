package dev.kusai.client.hud.modules;

import dev.kusai.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class PlayersModule extends HudModule {
    public PlayersModule() { super("players", "Players Online", -4, 324); defaultOn = false; }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        int n = client.getNetworkHandler() == null ? 1 : client.getNetworkHandler().getPlayerList().size();
        textBox(ctx, client, x, y, "Players: " + n);
    }
}
