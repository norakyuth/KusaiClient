package dev.kusai.client.hud.modules;

import dev.kusai.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class FrameTimeModule extends HudModule {
    public FrameTimeModule() { super("frametime", "Frame Time", -4, 388); defaultOn = false; }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        textBox(ctx, client, x, y, String.format("Frame: %.1f ms", 1000f / Math.max(1, client.getCurrentFps())));
    }
}
