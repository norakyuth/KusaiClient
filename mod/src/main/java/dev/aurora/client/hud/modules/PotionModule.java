package dev.aurora.client.hud.modules;

import dev.aurora.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffectUtil;

import java.util.ArrayList;
import java.util.List;

public class PotionModule extends HudModule {
    public PotionModule() { super("potions", "Potion Effects", 4, 280); }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        List<String> lines = new ArrayList<>();
        if (client.player != null && client.world != null) {
            float tickRate = client.world.getTickManager().getTickRate();
            for (StatusEffectInstance e : client.player.getStatusEffects()) {
                String lvl = e.getAmplifier() > 0 ? " " + (e.getAmplifier() + 1) : "";
                lines.add(e.getEffectType().value().getName().getString() + lvl + "  " + StatusEffectUtil.getDurationText(e, 1f, tickRate).getString());
            }
        }
        if (lines.isEmpty() && preview) lines.add("Speed 2  1:30");
        int w = 0;
        for (int i = 0; i < lines.size(); i++) {
            ctx.drawTextWithShadow(client.textRenderer, lines.get(i), x, y + i * 10, 0xFFFFFFFF);
            w = Math.max(w, client.textRenderer.getWidth(lines.get(i)));
        }
        width = Math.max(w, 10);
        height = Math.max(lines.size() * 10, 10);
    }
}
