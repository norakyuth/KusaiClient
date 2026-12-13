package dev.kusai.client.hud.modules;

import dev.kusai.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class CoordsModule extends HudModule {
    public CoordsModule() { super("coords", "Coordinates", 4, 52); }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        if (client.player == null) { textBox(ctx, client, x, y, "XYZ: 0, 64, 0 (N)"); return; }
        var p = client.player;
        String dir = p.getHorizontalFacing().asString();
        String text = String.format("XYZ: %d, %d, %d", p.getBlockX(), p.getBlockY(), p.getBlockZ())
                + (dev.kusai.client.KusaiClient.config.coordsDirection ? " (" + Character.toUpperCase(dir.charAt(0)) + dir.substring(1) + ")" : "");
        textBox(ctx, client, x, y, text);
    }
}
