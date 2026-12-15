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

    /** Size on screen after the module's own scale. */
    public int w() { return Math.max(1, Math.round(width * state().scale)); }
    public int h() { return Math.max(1, Math.round(height * state().scale)); }

    /** How much smaller or bigger the HUD is than the game GUI (HUD scale / GUI scale). */
    public static float factor() {
        int hs = KusaiClient.config.hudScale;
        if (hs <= 0) return 1f;
        double gui = MinecraftClient.getInstance().getWindow().getScaleFactor();
        return gui <= 0 ? 1f : (float) (hs / gui);
    }
    /** Screen size in HUD units. */
    public static int hudWidth() { return (int) Math.ceil(MinecraftClient.getInstance().getWindow().getScaledWidth() / factor()); }
    public static int hudHeight() { return (int) Math.ceil(MinecraftClient.getInstance().getWindow().getScaledHeight() / factor()); }

    public int x() {
        int sw = hudWidth();
        int x = state().x >= 0 ? state().x : defaultX >= 0 ? defaultX : sw + defaultX - w(); // negative = from the right
        return Math.max(0, Math.min(x, sw - w()));
    }

    public int y() {
        int sh = hudHeight();
        int y = state().y < 0 ? defaultY : state().y;
        return Math.max(0, Math.min(y, sh - h()));
    }

    /** Draws the module at its place and size. */
    public void draw(DrawContext ctx, MinecraftClient client, boolean preview) {
        float s = state().scale;
        int x = x(), y = y();
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(x, y);
        if (s != 1f) ctx.getMatrices().scale(s, s);
        render(ctx, client, 0, 0, preview);
        ctx.getMatrices().popMatrix();
    }

    /** Moves the module to a corner: 0 top left, 1 top right, 2 bottom left, 3 bottom right, 4 top middle. */
    public void snap(int corner) {
        int sw = hudWidth(), sh = hudHeight();
        KusaiConfig.ModuleState st = state();
        st.corner = corner;
        switch (corner) {
            case 1 -> { st.x = sw - w() - 2; st.y = 2; }
            case 2 -> { st.x = 2; st.y = sh - h() - 2; }
            case 3 -> { st.x = sw - w() - 2; st.y = sh - h() - 2; }
            case 4 -> { st.x = (sw - w()) / 2; st.y = 2; }
            default -> { st.x = 2; st.y = 2; }
        }
    }

    /** The module's text colour, or a moving rainbow. */
    protected int textColor() {
        KusaiConfig.ModuleState st = state();
        if (st.rainbow) {
            float hue = ((System.currentTimeMillis() % 4000L) / 4000f + id.hashCode() * 0.01f) % 1f;
            return 0xFF000000 | java.awt.Color.HSBtoRGB(hue, 0.55f, 1f);
        }
        return 0xFF000000 | st.color;
    }

    /** Draw the module at (x, y). Set width/height to the drawn size. */
    public abstract void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview);

    /** Helper: a padded text box in the client style. */
    protected void textBox(DrawContext ctx, MinecraftClient client, int x, int y, String text) {
        KusaiConfig.ModuleState st = state();
        if (st.brackets) text = "[" + text + "]";
        net.minecraft.text.MutableText t = net.minecraft.text.Text.literal(text);
        if (st.bold) t = t.formatted(net.minecraft.util.Formatting.BOLD);
        int w = client.textRenderer.getWidth(t) + 8;
        if (KusaiClient.config.hudBackground && st.background) ctx.fill(x, y, x + w, y + 13, 0x90000000);
        ctx.drawText(client.textRenderer, t, x + 4, y + 3, textColor(), st.shadow);
        width = w;
        height = 13;
    }

    /** "dark_forest" -> "Dark Forest". */
    protected static String nice(String id) {
        StringBuilder b = new StringBuilder();
        for (String w : id.split("_")) {
            if (w.isEmpty()) continue;
            if (b.length() > 0) b.append(' ');
            b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return b.toString();
    }
}
