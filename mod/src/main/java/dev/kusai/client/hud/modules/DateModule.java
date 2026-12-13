package dev.kusai.client.hud.modules;

import dev.kusai.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class DateModule extends HudModule {
    public DateModule() { super("date", "Date", -4, 228); defaultOn = false; }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        textBox(ctx, client, x, y, java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("EEE d MMM yyyy")));
    }
}
