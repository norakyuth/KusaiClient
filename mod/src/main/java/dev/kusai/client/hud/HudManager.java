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
            new DayModule(), new SpeedModule(), new ServerModule(), new BiomeModule(), new LightModule(),
            new HealthModule(), new HungerModule(), new XpModule(), new TargetModule(), new EntitiesModule(),
            new GameTimeModule(), new SessionModule(), new DateModule(), new WeatherModule(), new MoonModule(),
            new DimensionModule(), new DurabilityModule(), new ArrowsModule(), new PlayersModule(), new BrandModule(),
            new RotationModule(), new ChunkModule(), new FrameTimeModule());

    public void render(DrawContext ctx) {
        MinecraftClient client = MinecraftClient.getInstance();
        cps.poll(client);
        if (client.options.hudHidden || client.getDebugHud().shouldShowDebugHud()) return;
        float f = HudModule.factor();
        ctx.getMatrices().pushMatrix();
        if (f != 1f) ctx.getMatrices().scale(f, f);
        for (HudModule m : modules) {
            if (m.enabled()) m.draw(ctx, client, false);
        }
        ctx.getMatrices().popMatrix();
    }
}
