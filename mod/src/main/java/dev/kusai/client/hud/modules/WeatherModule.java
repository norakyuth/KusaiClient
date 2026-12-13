package dev.kusai.client.hud.modules;

import dev.kusai.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class WeatherModule extends HudModule {
    public WeatherModule() { super("weather", "Weather", -4, 244); defaultOn = false; }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        String w = client.world == null ? "Clear" : client.world.isThundering() ? "Thunderstorm" : client.world.isRaining() ? "Rain" : "Clear";
        textBox(ctx, client, x, y, "Weather: " + w);
    }
}
