package dev.kusai.client.mixin;

import dev.kusai.client.cosmetics.Shields;
import dev.kusai.client.screen.Avatar;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.HeldItemFeatureRenderer;
import net.minecraft.client.render.entity.state.ArmedEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Marks the items held by your own player (or the menu avatar), so only YOUR shield gets your style. */
@Mixin(HeldItemFeatureRenderer.class)
public class HeldItemFeatureRendererMixin {
    @Inject(method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/client/render/entity/state/ArmedEntityRenderState;FF)V", at = @At("HEAD"))
    private void kusai$mine(MatrixStack m, OrderedRenderCommandQueue q, int light, ArmedEntityRenderState state, float a, float b, CallbackInfo ci) {
        boolean mine = false;
        if (state instanceof PlayerEntityRenderState p) {
            var player = MinecraftClient.getInstance().player;
            mine = p.id == Avatar.ID || (player != null && p.id == player.getId());
        }
        Shields.MINE.set(mine);
    }

    @Inject(method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/client/render/entity/state/ArmedEntityRenderState;FF)V", at = @At("RETURN"))
    private void kusai$done(MatrixStack m, OrderedRenderCommandQueue q, int light, ArmedEntityRenderState state, float a, float b, CallbackInfo ci) {
        Shields.MINE.set(false);
    }
}
