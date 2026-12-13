package dev.aurora.client;

import dev.aurora.client.cosmetics.Cosmetics;
import dev.aurora.client.hud.HudManager;
import dev.aurora.client.mixin.SimpleOptionAccessor;
import dev.aurora.client.screen.AuroraMenuScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AuroraClient implements ClientModInitializer {
    public static final String MOD_ID = "aurora";
    public static final String NAME = "Aurora Client";
    public static final Logger LOG = LoggerFactory.getLogger(NAME);

    public static AuroraConfig config;
    public static HudManager hud;

    private static KeyBinding menuKey, zoomKey, sprintKey, fullbrightKey;
    private static boolean zooming;
    private static boolean savedSmoothCamera;
    private static boolean sprintToggled;
    private static Double savedGamma;

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }

    @Override
    public void onInitializeClient() {
        config = AuroraConfig.load();
        hud = new HudManager();

        KeyBinding.Category category = KeyBinding.Category.create(id("main"));
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.aurora.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));
        zoomKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.aurora.zoom", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, category));
        sprintKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.aurora.sprint", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_V, category));
        fullbrightKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.aurora.fullbright", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, category));

        HudElementRegistry.addLast(id("hud"), (context, tickCounter) -> hud.render(context));
        ClientTickEvents.END_CLIENT_TICK.register(AuroraClient::onTick);
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            Cosmetics.load(client);
            applyFullbright(client);
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            restoreGamma(client);
            config.save();
        });

        // Small branding watermark on the title screen.
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof TitleScreen) {
                ScreenEvents.afterRender(screen).register((s, ctx, mx, my, delta) ->
                        ctx.drawTextWithShadow(client.textRenderer, Text.literal(NAME + " • Right Shift for menu"), 4, 4, config.accentColor));
            }
        });
        LOG.info("{} loaded", NAME);
    }

    private static void onTick(MinecraftClient client) {
        while (menuKey.wasPressed()) {
            if (client.currentScreen == null) client.setScreen(new AuroraMenuScreen(null));
        }
        while (sprintKey.wasPressed()) {
            config.toggleSprint = !config.toggleSprint;
            sprintToggled = config.toggleSprint;
            if (!sprintToggled) client.options.sprintKey.setPressed(false);
            config.save();
        }
        while (fullbrightKey.wasPressed()) {
            config.fullbright = !config.fullbright;
            applyFullbright(client);
            config.save();
        }

        // Toggle sprint: keep the sprint key held while moving forward.
        if (config.toggleSprint && client.player != null && client.currentScreen == null) {
            client.options.sprintKey.setPressed(client.options.forwardKey.isPressed());
        }

        // Zoom: hold the key; optionally enable cinematic camera for smoothness.
        boolean wantZoom = zoomKey.isPressed() && client.currentScreen == null;
        if (wantZoom != zooming) {
            zooming = wantZoom;
            if (config.zoomSmoothCamera) {
                if (zooming) {
                    savedSmoothCamera = client.options.smoothCameraEnabled;
                    client.options.smoothCameraEnabled = true;
                } else {
                    client.options.smoothCameraEnabled = savedSmoothCamera;
                }
            }
        }
    }

    public static boolean isZooming() {
        return zooming;
    }

    public static boolean isSprintToggled() {
        return config.toggleSprint;
    }

    @SuppressWarnings("unchecked")
    public static void applyFullbright(MinecraftClient client) {
        if (client.options == null) return;
        SimpleOptionAccessor<Double> gamma = (SimpleOptionAccessor<Double>) (Object) client.options.getGamma();
        if (config.fullbright) {
            if (savedGamma == null) savedGamma = client.options.getGamma().getValue();
            gamma.aurora$setValueRaw(15.0);
        } else {
            restoreGamma(client);
        }
    }

    @SuppressWarnings("unchecked")
    private static void restoreGamma(MinecraftClient client) {
        if (savedGamma != null && client.options != null) {
            ((SimpleOptionAccessor<Double>) (Object) client.options.getGamma()).aurora$setValueRaw(savedGamma);
            savedGamma = null;
        }
    }
}
