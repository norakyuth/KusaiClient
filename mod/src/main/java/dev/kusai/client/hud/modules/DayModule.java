package dev.kusai.client.hud.modules;

import dev.kusai.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class DayModule extends HudModule {
    public DayModule() { super("day", "Day Counter", -4, 36); defaultOn = false; }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        long day = client.world == null ? 1 : client.world.getTimeOfDay() / 24000L + 1;
        textBox(ctx, client, x, y, "Day " + day);
    }
}
