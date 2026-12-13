package dev.kusai.client.hud.modules;

import dev.kusai.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class ServerModule extends HudModule {
    public ServerModule() { super("server", "Server Address", -4, 68); defaultOn = false; }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        var e = client.getCurrentServerEntry();
        textBox(ctx, client, x, y, e != null ? e.address : client.isInSingleplayer() ? "Singleplayer" : "Not connected");
    }
}
