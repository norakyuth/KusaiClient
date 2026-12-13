package dev.kusai.client.hud.modules;

import dev.kusai.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class SessionModule extends HudModule {
    private static final long START = System.currentTimeMillis();

    public SessionModule() { super("session", "Session Timer", -4, 212); defaultOn = false; }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        long s = (System.currentTimeMillis() - START) / 1000;
        textBox(ctx, client, x, y, String.format("Playing: %d:%02d:%02d", s / 3600, s / 60 % 60, s % 60));
    }
}
