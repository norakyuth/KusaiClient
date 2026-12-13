package dev.kusai.client.hud.modules;

import dev.kusai.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class BrandModule extends HudModule {
    public BrandModule() { super("brand", "Server Software", -4, 340); defaultOn = false; }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        String b = client.getNetworkHandler() == null ? null : client.getNetworkHandler().getBrand();
        textBox(ctx, client, x, y, "Server: " + (b == null ? "-" : b));
    }
}
