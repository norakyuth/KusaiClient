package dev.kusai.client.mixin;

import dev.kusai.client.cosmetics.Shields;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.model.ShieldEntityModel;
import net.minecraft.client.render.item.model.special.ShieldModelRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.ComponentMap;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.BannerPatternsComponent;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws your chosen shield style instead of the plain shield (shields with banner patterns stay as they are). */
@Mixin(ShieldModelRenderer.class)
public class ShieldModelRendererMixin {
    @Shadow @Final private ShieldEntityModel model;

    @Inject(method = "render(Lnet/minecraft/component/ComponentMap;Lnet/minecraft/item/ItemDisplayContext;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;IIZI)V",
            at = @At("HEAD"), cancellable = true)
    private void kusai$shieldStyle(ComponentMap data, ItemDisplayContext ctx, MatrixStack matrices, OrderedRenderCommandQueue queue,
                                   int light, int overlay, boolean glint, int outline, CallbackInfo ci) {
        Identifier tex = Shields.current();
        if (tex == null) return;
        if (data != null && (!data.getOrDefault(DataComponentTypes.BANNER_PATTERNS, BannerPatternsComponent.DEFAULT).layers().isEmpty()
                || data.get(DataComponentTypes.BASE_COLOR) != null)) return;
        ci.cancel();
        matrices.push();
        matrices.scale(1.0F, -1.0F, -1.0F);
        var layer = RenderLayers.entitySolid(tex);
        queue.submitModelPart(model.getHandle(), matrices, layer, light, overlay, null, false, false, -1, null, outline);
        queue.submitModelPart(model.getPlate(), matrices, layer, light, overlay, null, false, glint, -1, null, outline);
        matrices.pop();
    }
}
