package dev.kusai.client.hud.modules;

import dev.kusai.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class MemoryModule extends HudModule {
    public MemoryModule() { super("memory", "Memory Usage", -4, 20); defaultOn = false; }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        Runtime r = Runtime.getRuntime();
        long used = (r.totalMemory() - r.freeMemory()) >> 20, max = r.maxMemory() >> 20;
        textBox(ctx, client, x, y, "RAM: " + used + " / " + max + " MB (" + (used * 100 / Math.max(1, max)) + "%)");
    }
}
