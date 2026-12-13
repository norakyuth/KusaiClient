package dev.kusai.client.hud.modules;

import dev.kusai.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class ChunkModule extends HudModule {
    public ChunkModule() { super("chunk", "Chunk Position", -4, 372); defaultOn = false; }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        if (client.player == null) { textBox(ctx, client, x, y, "Chunk: 0, 0"); return; }
        var c = client.player.getChunkPos();
        textBox(ctx, client, x, y, "Chunk: " + c.x + ", " + c.z + "  in " + (client.player.getBlockX() & 15) + ", " + (client.player.getBlockZ() & 15));
    }
}
