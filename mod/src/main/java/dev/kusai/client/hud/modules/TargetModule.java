package dev.kusai.client.hud.modules;

import dev.kusai.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class TargetModule extends HudModule {
    public TargetModule() { super("target", "Looking At", -4, 164); defaultOn = false; }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        String what = "Nothing";
        if (client.crosshairTarget instanceof net.minecraft.util.hit.BlockHitResult b && client.world != null
                && client.crosshairTarget.getType() == net.minecraft.util.hit.HitResult.Type.BLOCK) {
            what = client.world.getBlockState(b.getBlockPos()).getBlock().getName().getString();
        } else if (client.crosshairTarget instanceof net.minecraft.util.hit.EntityHitResult e) {
            what = e.getEntity().getName().getString();
        }
        textBox(ctx, client, x, y, "Looking at: " + what);
    }
}
