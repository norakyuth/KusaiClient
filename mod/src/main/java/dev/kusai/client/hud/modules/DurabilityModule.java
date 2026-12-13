package dev.kusai.client.hud.modules;

import dev.kusai.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class DurabilityModule extends HudModule {
    public DurabilityModule() { super("durability", "Item Durability", -4, 292); defaultOn = false; }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        if (client.player == null) { textBox(ctx, client, x, y, "Durability: 1561 / 1561"); return; }
        var st = client.player.getMainHandStack();
        if (!st.isDamageable()) { textBox(ctx, client, x, y, "Durability: -"); return; }
        textBox(ctx, client, x, y, "Durability: " + (st.getMaxDamage() - st.getDamage()) + " / " + st.getMaxDamage());
    }
}
