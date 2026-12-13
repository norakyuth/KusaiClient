package dev.aurora.client.hud.modules;

import dev.aurora.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

public class ArmorModule extends HudModule {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND};

    public ArmorModule() { super("armor", "Armor Status", 4, 190); }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        int row = 0, maxW = 0;
        for (EquipmentSlot slot : SLOTS) {
            ItemStack stack = client.player != null ? client.player.getEquippedStack(slot) : ItemStack.EMPTY;
            if (preview && stack.isEmpty()) stack = new ItemStack(slot == EquipmentSlot.MAINHAND ? Items.DIAMOND_SWORD : Items.DIAMOND_CHESTPLATE);
            if (stack.isEmpty()) continue;
            int ry = y + row * 17;
            ctx.drawItem(stack, x, ry);
            String info = stack.isDamageable() ? String.valueOf(stack.getMaxDamage() - stack.getDamage()) : (stack.getCount() > 1 ? String.valueOf(stack.getCount()) : "");
            ctx.drawTextWithShadow(client.textRenderer, info, x + 19, ry + 4, durabilityColor(stack));
            maxW = Math.max(maxW, 19 + client.textRenderer.getWidth(info));
            row++;
        }
        width = Math.max(maxW, 16);
        height = Math.max(row * 17, 16);
    }

    private int durabilityColor(ItemStack s) {
        if (!s.isDamageable()) return 0xFFFFFFFF;
        float f = 1f - (float) s.getDamage() / s.getMaxDamage();
        return f > 0.5f ? 0xFF55FF55 : f > 0.2f ? 0xFFFFFF55 : 0xFFFF5555;
    }
}
