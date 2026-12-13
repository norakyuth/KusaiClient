package dev.kusai.client.hud.modules;

import dev.kusai.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class MoonModule extends HudModule {
    public MoonModule() { super("moon", "Moon Phase", -4, 260); defaultOn = false; }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        String[] phases = {"Full moon", "Waning gibbous", "Last quarter", "Waning crescent", "New moon", "Waxing crescent", "First quarter", "Waxing gibbous"};
        long day = client.world == null ? 0 : client.world.getTimeOfDay() / 24000L;
        textBox(ctx, client, x, y, "Moon: " + phases[(int) (day % 8)]);
    }
}
