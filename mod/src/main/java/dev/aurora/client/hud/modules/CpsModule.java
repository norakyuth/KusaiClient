package dev.aurora.client.hud.modules;

import dev.aurora.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class CpsModule extends HudModule {
    private final CpsTracker cps;

    public CpsModule(CpsTracker cps) { super("cps", "CPS", 4, 20); this.cps = cps; }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        textBox(ctx, client, x, y, cps.left() + " | " + cps.right() + " CPS");
    }
}
