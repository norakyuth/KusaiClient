package dev.kusai.client.mixin;

import dev.kusai.client.KusaiClient;
import dev.kusai.client.screen.KusaiTitleScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Shows the KusaiClient main menu wherever Minecraft would open its title screen. */
@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void kusai$titleScreen(Screen screen, CallbackInfo ci) {
        if (screen != null && screen.getClass() == TitleScreen.class && KusaiClient.config != null && KusaiClient.config.customTitleScreen) {
            ci.cancel();
            ((MinecraftClient) (Object) this).setScreen(new KusaiTitleScreen());
        }
    }
}
