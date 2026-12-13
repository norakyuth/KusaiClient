package dev.kusai.client.hud.modules;

import dev.kusai.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class RotationModule extends HudModule {
    public RotationModule() { super("rotation", "Yaw & Pitch", -4, 356); defaultOn = false; }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        if (client.player == null) { textBox(ctx, client, x, y, "Yaw 0.0  Pitch 0.0"); return; }
        float yaw = ((client.player.getYaw() % 360) + 540) % 360 - 180;
        textBox(ctx, client, x, y, String.format("Yaw %.1f  Pitch %.1f", yaw, client.player.getPitch()));
    }
}
