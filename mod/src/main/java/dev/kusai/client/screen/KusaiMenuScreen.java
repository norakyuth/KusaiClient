package dev.kusai.client.screen;

import dev.kusai.client.KusaiClient;
import dev.kusai.client.cosmetics.Cosmetics;
import dev.kusai.client.hud.HudModule;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** The Right Shift menu: toggle HUD modules and client features. */
public class KusaiMenuScreen extends Screen {
    private final Screen parent;
    private int panelX, panelY, panelW, panelH;

    public KusaiMenuScreen(Screen parent) {
        super(Text.literal(KusaiClient.NAME));
        this.parent = parent;
    }

    @Override
    protected void init() {
        panelW = Math.min(360, width - 20);
        panelH = Math.min(250, height - 20);
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;
        int colW = (panelW - 30) / 2;
        int left = panelX + 10, right = panelX + 20 + colW;
        int y = panelY + 34;

        // Left column: HUD modules
        for (HudModule m : KusaiClient.hud.modules) {
            addToggle(left, y, colW, m.name, () -> m.state().enabled, v -> m.state().enabled = v);
            y += 22;
        }

        // Right column: features
        int ry = panelY + 34;
        addToggle(right, ry, colW, "Toggle Sprint (V)", () -> KusaiClient.config.toggleSprint, v -> KusaiClient.config.toggleSprint = v); ry += 22;
        addToggle(right, ry, colW, "Fullbright (G)", () -> KusaiClient.config.fullbright, v -> {
            KusaiClient.config.fullbright = v;
            KusaiClient.applyFullbright(client);
        }); ry += 22;
        addToggle(right, ry, colW, "Smooth Zoom (C)", () -> KusaiClient.config.zoomSmoothCamera, v -> KusaiClient.config.zoomSmoothCamera = v); ry += 22;
        addToggle(right, ry, colW, "HUD Background", () -> KusaiClient.config.hudBackground, v -> KusaiClient.config.hudBackground = v); ry += 22;
        addToggle(right, ry, colW, "Show Cape", () -> KusaiClient.config.showCape, v -> KusaiClient.config.showCape = v); ry += 22;
        addToggle(right, ry, colW, "Show Custom Skin", () -> KusaiClient.config.showCustomSkin, v -> KusaiClient.config.showCustomSkin = v); ry += 22;
        addDrawableChild(ButtonWidget.builder(Text.literal("Reload Cosmetics"), b -> Cosmetics.load(client))
                .dimensions(right, ry, colW, 20).build()); ry += 22;
        addDrawableChild(ButtonWidget.builder(Text.literal("Edit HUD Layout"), b -> client.setScreen(new HudEditorScreen(this)))
                .dimensions(right, ry, colW, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close())
                .dimensions(panelX + panelW / 2 - 50, panelY + panelH - 26, 100, 20).build());
    }

    private void addToggle(int x, int y, int w, String label, BooleanSupplier get, Consumer<Boolean> set) {
        ButtonWidget[] holder = new ButtonWidget[1];
        holder[0] = ButtonWidget.builder(label(label, get.getAsBoolean()), b -> {
            set.accept(!get.getAsBoolean());
            b.setMessage(label(label, get.getAsBoolean()));
            KusaiClient.config.save();
        }).dimensions(x, y, w, 20).build();
        addDrawableChild(holder[0]);
    }

    private static Text label(String name, boolean on) {
        return Text.literal(name + ": " + (on ? "§aON" : "§cOFF"));
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.renderBackground(ctx, mouseX, mouseY, delta);
        int accent = KusaiClient.config.accentColor | 0xFF000000;
        // breathing white aura around the panel
        float pulse = 0.5f + 0.5f * (float) Math.sin(System.currentTimeMillis() / 600.0);
        for (int i = 8; i > 0; i -= 2) {
            int a = (int) ((10 + 14 * pulse) * (1f - i / 9f));
            ctx.fill(panelX - i, panelY - i, panelX + panelW + i, panelY + panelH + i, (a << 24) | 0xFFFFFF);
        }
        ctx.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0xF0000000);
        ctx.fill(panelX, panelY, panelX + panelW, panelY + 2, ((int) (150 + 105 * pulse) << 24) | 0xFFFFFF);
        ctx.drawTextWithShadow(textRenderer, Text.literal(KusaiClient.NAME), panelX + 10, panelY + 10, accent);
        ctx.drawTextWithShadow(textRenderer, Text.literal("HUD Modules"), panelX + 10, panelY + 22, 0xFFAAAAAA);
        ctx.drawTextWithShadow(textRenderer, Text.literal("Features"), panelX + 20 + (panelW - 30) / 2, panelY + 22, 0xFFAAAAAA);
    }

    @Override
    public void close() {
        KusaiClient.config.save();
        client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
