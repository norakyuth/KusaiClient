package dev.aurora.client.hud.modules;

import dev.aurora.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;

public class PingModule extends HudModule {
    public PingModule() { super("ping", "Ping", 4, 36); }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        String text = "Singleplayer";
        if (client.getNetworkHandler() != null && client.player != null && !client.isInSingleplayer()) {
            PlayerListEntry e = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
            text = (e == null ? "?" : e.getLatency()) + " ms";
        }
        textBox(ctx, client, x, y, text);
    }
}
