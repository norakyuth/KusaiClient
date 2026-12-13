package dev.kusai.client.hud.modules;

import dev.kusai.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class EntitiesModule extends HudModule {
    public EntitiesModule() { super("entities", "Entity Count", -4, 180); defaultOn = false; }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        textBox(ctx, client, x, y, "Entities: " + (client.world == null ? 0 : client.world.getRegularEntityCount()));
    }
}
