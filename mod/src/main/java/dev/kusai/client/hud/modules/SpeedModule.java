package dev.kusai.client.hud.modules;

import dev.kusai.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class SpeedModule extends HudModule {
    public SpeedModule() { super("speed", "Speed", -4, 52); defaultOn = false; }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        double bps = 0;
        if (client.player != null) {
            var v = client.player.getVelocity();
            bps = Math.sqrt(v.x * v.x + v.z * v.z) * 20;
        }
        textBox(ctx, client, x, y, String.format("%.2f blocks/s", bps));
    }
}
