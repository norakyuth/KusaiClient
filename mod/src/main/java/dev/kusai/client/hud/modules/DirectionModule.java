package dev.kusai.client.hud.modules;

import dev.kusai.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class DirectionModule extends HudModule {
    public DirectionModule() { super("direction", "Direction", -4, 4); defaultOn = false; }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        if (client.player == null) { textBox(ctx, client, x, y, "Facing: North (180)"); return; }
        var p = client.player;
        String d = p.getHorizontalFacing().asString();
        float yaw = ((p.getYaw() % 360) + 360) % 360;
        textBox(ctx, client, x, y, "Facing: " + Character.toUpperCase(d.charAt(0)) + d.substring(1) + " (" + Math.round(yaw) + ")");
    }
}
