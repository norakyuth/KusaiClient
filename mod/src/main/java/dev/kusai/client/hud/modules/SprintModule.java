package dev.kusai.client.hud.modules;

import dev.kusai.client.KusaiClient;
import dev.kusai.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class SprintModule extends HudModule {
    public SprintModule() { super("sprint", "Sprint Status", 4, 84); }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        if (!KusaiClient.isSprintToggled() && !preview) { width = 0; height = 0; return; }
        textBox(ctx, client, x, y, "[Sprinting (Toggled)]");
    }
}
