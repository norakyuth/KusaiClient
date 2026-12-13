package dev.kusai.client.mixin;

import dev.kusai.client.screen.Avatar;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds the main-menu avatar's extra animations (wave, dance, victory...). Only touches that one avatar. */
@Mixin(PlayerEntityModel.class)
public abstract class PlayerEntityModelMixin {
    @Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;)V", at = @At("TAIL"))
    private void kusai$avatarPose(PlayerEntityRenderState state, CallbackInfo ci) {
        if (state.id == Avatar.ID) Avatar.pose((PlayerEntityModel) (Object) this, state);
    }
}
