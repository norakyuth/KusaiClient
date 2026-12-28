package dev.kusai.client;

import dev.kusai.client.cosmetics.Cosmetics;
import dev.kusai.client.hud.HudManager;
import dev.kusai.client.mixin.SimpleOptionAccessor;
import dev.kusai.client.screen.KusaiMenuScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class KusaiClient implements ClientModInitializer {
    public static final String MOD_ID = "kusai";
    public static final String NAME = "KusaiClient";
    public static final Logger LOG = LoggerFactory.getLogger(NAME);

    public static KusaiConfig config;
    public static HudManager hud;

    private static KeyBinding menuKey, zoomKey, sprintKey, fullbrightKey, sneakKey, perspectiveKey;
    private static net.minecraft.client.option.Perspective savedPerspective;
    private static boolean zooming;
    private static boolean savedSmoothCamera;
    private static boolean sprintToggled;
    private static Double savedGamma;

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }

    @Override
    public void onInitializeClient() {
        // Answer Kusai-only servers: listening on this channel is what lets us in.
        ClientConfigurationNetworking.registerGlobalReceiver(dev.kusai.server.KusaiNet.Hello.ID, (payload, context) -> {});
        config = KusaiConfig.load();
        hud = new HudManager();

        KeyBinding.Category category = KeyBinding.Category.create(id("main"));
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.kusai.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));
        zoomKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.kusai.zoom", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, category));
        sprintKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.kusai.sprint", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_V, category));
        fullbrightKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.kusai.fullbright", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, category));
        sneakKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.kusai.sneak", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, category));
        perspectiveKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.kusai.perspective", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_F4, category));

        HudElementRegistry.addLast(id("hud"), (context, tickCounter) -> hud.render(context));
        ClientTickEvents.END_CLIENT_TICK.register(KusaiClient::onTick);
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            Cosmetics.load(client);
            dev.kusai.client.cosmetics.Shields.load(client);
            applyFullbright(client);
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            restoreGamma(client);
            config.save();
        });

        // A KusaiClient button on the title screen and in the pause (Esc) menu.
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof TitleScreen && !(screen instanceof dev.kusai.client.screen.KusaiTitleScreen)) {
                Screens.getButtons(screen).add(ButtonWidget.builder(Text.literal("KusaiClient"), b -> client.setScreen(new KusaiMenuScreen(screen)))
                        .dimensions(4, 4, 80, 20).build());
                ScreenEvents.afterRender(screen).register((s, ctx, mx, my, delta) ->
                        ctx.drawTextWithShadow(client.textRenderer, Text.literal("Right Shift: menu"), 88, 10, 0x80FFFFFF));
            } else if (screen instanceof GameMenuScreen gm && gm.shouldShowMenu() && config.pauseMenuButton) {
                Screens.getButtons(screen).add(ButtonWidget.builder(Text.literal("KusaiClient"), b -> client.setScreen(new KusaiMenuScreen(screen)))
                        .dimensions(w / 2 - 102, 8, 204, 20).build());
            }
        });
        LOG.info("{} loaded", NAME);
    }

    private static void onTick(MinecraftClient client) {
        while (menuKey.wasPressed()) {
            if (client.currentScreen == null) client.setScreen(new KusaiMenuScreen(null));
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

        while (sneakKey.wasPressed()) {
            config.toggleSneak = !config.toggleSneak;
            if (!config.toggleSneak) client.options.sneakKey.setPressed(false);
            config.save();
        }
        // Toggle sneak: keep sneaking until switched off.
        if (config.toggleSneak && client.player != null && client.currentScreen == null) {
            client.options.sneakKey.setPressed(true);
        }
        // Hold perspective: third person only while the key is held.
        boolean wantPerspective = config.holdPerspective && perspectiveKey.isPressed() && client.currentScreen == null;
        if (wantPerspective && savedPerspective == null) {
            savedPerspective = client.options.getPerspective();
            client.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
        } else if (!wantPerspective && savedPerspective != null) {
            client.options.setPerspective(savedPerspective);
            savedPerspective = null;
        }

        // Toggle sprint: keep the sprint key held while moving forward.
        if (config.toggleSprint && client.player != null && client.currentScreen == null) {
            client.options.sprintKey.setPressed(client.options.forwardKey.isPressed());
        }

        // Zoom: hold the key; optionally enable cinematic camera for smoothness.
        boolean wantZoom = config.zoom && zoomKey.isPressed() && client.currentScreen == null;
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
            gamma.kusai$setValueRaw(15.0);
        } else {
            restoreGamma(client);
        }
    }

    @SuppressWarnings("unchecked")
    private static void restoreGamma(MinecraftClient client) {
        if (savedGamma != null && client.options != null) {
            ((SimpleOptionAccessor<Double>) (Object) client.options.getGamma()).kusai$setValueRaw(savedGamma);
            savedGamma = null;
        }
    }
}
