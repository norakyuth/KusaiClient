package dev.kusai.client.hud;

import dev.kusai.client.hud.modules.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.List;

public class HudManager {
    public final CpsTracker cps = new CpsTracker();
    public final List<HudModule> modules = List.of(
            new FpsModule(), new CpsModule(cps), new PingModule(), new CoordsModule(),
            new ClockModule(), new SprintModule(), new KeystrokesModule(cps),
            new ArmorModule(), new PotionModule(), new DirectionModule(), new MemoryModule(),
            new DayModule(), new SpeedModule(), new ServerModule());

    public void render(DrawContext ctx) {
        MinecraftClient client = MinecraftClient.getInstance();
        cps.poll(client);
        if (client.options.hudHidden || client.getDebugHud().shouldShowDebugHud()) return;
        for (HudModule m : modules) {
            if (m.enabled()) m.render(ctx, client, m.x(), m.y(), false);
        }
    }
}
