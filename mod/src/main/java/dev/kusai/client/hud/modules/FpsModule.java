package dev.kusai.client.hud.modules;

import dev.kusai.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class FpsModule extends HudModule {
    public FpsModule() { super("fps", "FPS", 4, 4); }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        textBox(ctx, client, x, y, client.getCurrentFps() + (dev.kusai.client.KusaiClient.config.fpsLabel ? " FPS" : ""));
    }
}
