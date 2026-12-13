package dev.kusai.client.hud.modules;

import dev.kusai.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public class ClockModule extends HudModule {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("HH:mm");

    public ClockModule() { super("clock", "Clock", 4, 68); }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        var cfg = dev.kusai.client.KusaiClient.config;
        String p = (cfg.clock24h ? "HH:mm" : "h:mm") + (cfg.clockSeconds ? ":ss" : "") + (cfg.clock24h ? "" : " a");
        textBox(ctx, client, x, y, LocalTime.now().format(DateTimeFormatter.ofPattern(p)));
    }
}
