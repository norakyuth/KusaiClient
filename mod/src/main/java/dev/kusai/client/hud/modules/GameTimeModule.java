package dev.kusai.client.hud.modules;

import dev.kusai.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class GameTimeModule extends HudModule {
    public GameTimeModule() { super("gametime", "Game Time", -4, 196); defaultOn = false; }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        long t = client.world == null ? 6000 : client.world.getTimeOfDay() % 24000L;
        int hour = (int) ((t / 1000 + 6) % 24), min = (int) (t % 1000 * 60 / 1000);
        textBox(ctx, client, x, y, String.format("Game time: %02d:%02d", hour, min));
    }
}
