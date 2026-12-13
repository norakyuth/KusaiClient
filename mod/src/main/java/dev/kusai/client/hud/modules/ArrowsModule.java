package dev.kusai.client.hud.modules;

import dev.kusai.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class ArrowsModule extends HudModule {
    public ArrowsModule() { super("arrows", "Arrow Count", -4, 308); defaultOn = false; }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        int n = 0;
        if (client.player != null) {
            var inv = client.player.getInventory();
            for (int i = 0; i < inv.size(); i++) {
                var st = inv.getStack(i);
                if (st.isOf(net.minecraft.item.Items.ARROW) || st.isOf(net.minecraft.item.Items.SPECTRAL_ARROW) || st.isOf(net.minecraft.item.Items.TIPPED_ARROW)) n += st.getCount();
            }
        }
        textBox(ctx, client, x, y, "Arrows: " + n);
    }
}
