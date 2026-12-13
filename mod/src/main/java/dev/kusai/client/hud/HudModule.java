package dev.kusai.client.hud;

import dev.kusai.client.KusaiClient;
import dev.kusai.client.KusaiConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** A movable on-screen element. Width/height are reported after each render for the HUD editor. */
public abstract class HudModule {
    public final String id;
    public final String name;
    private final int defaultX, defaultY;
    public int width = 50, height = 12;

    protected HudModule(String id, String name, int defaultX, int defaultY) {
        this.id = id;
        this.name = name;
        this.defaultX = defaultX;
        this.defaultY = defaultY;
    }

    /** Whether a new player sees this module before switching anything. */
    public boolean defaultOn = true;

    public KusaiConfig.ModuleState state() {
        return KusaiClient.config.module(id, defaultOn);
    }

    public boolean enabled() {
        return state().enabled;
    }

    public int x() {
        int sw = MinecraftClient.getInstance().getWindow().getScaledWidth();
        int x = state().x >= 0 ? state().x : defaultX >= 0 ? defaultX : sw + defaultX - width; // negative = from the right
        return Math.max(0, Math.min(x, sw - width));
    }

    public int y() {
        int sh = MinecraftClient.getInstance().getWindow().getScaledHeight();
        int y = state().y < 0 ? defaultY : state().y;
        return Math.max(0, Math.min(y, sh - height));
    }

    /** Draw the module at (x, y). Set width/height to the drawn size. */
    public abstract void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview);

    /** Helper: a padded text box in the client style. */
    protected void textBox(DrawContext ctx, MinecraftClient client, int x, int y, String text) {
        int w = client.textRenderer.getWidth(text) + 8;
        if (KusaiClient.config.hudBackground) ctx.fill(x, y, x + w, y + 13, 0x90000000);
        ctx.drawTextWithShadow(client.textRenderer, text, x + 4, y + 3, 0xFFFFFFFF);
        width = w;
        height = 13;
    }
}
