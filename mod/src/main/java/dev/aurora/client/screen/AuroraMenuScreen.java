package dev.aurora.client.screen;

import dev.aurora.client.AuroraClient;
import dev.aurora.client.cosmetics.Cosmetics;
import dev.aurora.client.hud.HudModule;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** The Right Shift menu: toggle HUD modules and client features. */
public class AuroraMenuScreen extends Screen {
    private final Screen parent;
    private int panelX, panelY, panelW, panelH;

    public AuroraMenuScreen(Screen parent) {
        super(Text.literal(AuroraClient.NAME));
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
        for (HudModule m : AuroraClient.hud.modules) {
            addToggle(left, y, colW, m.name, () -> m.state().enabled, v -> m.state().enabled = v);
            y += 22;
        }

        // Right column: features
        int ry = panelY + 34;
        addToggle(right, ry, colW, "Toggle Sprint (V)", () -> AuroraClient.config.toggleSprint, v -> AuroraClient.config.toggleSprint = v); ry += 22;
        addToggle(right, ry, colW, "Fullbright (G)", () -> AuroraClient.config.fullbright, v -> {
            AuroraClient.config.fullbright = v;
            AuroraClient.applyFullbright(client);
        }); ry += 22;
        addToggle(right, ry, colW, "Smooth Zoom (C)", () -> AuroraClient.config.zoomSmoothCamera, v -> AuroraClient.config.zoomSmoothCamera = v); ry += 22;
        addToggle(right, ry, colW, "HUD Background", () -> AuroraClient.config.hudBackground, v -> AuroraClient.config.hudBackground = v); ry += 22;
        addToggle(right, ry, colW, "Show Cape", () -> AuroraClient.config.showCape, v -> AuroraClient.config.showCape = v); ry += 22;
        addToggle(right, ry, colW, "Show Custom Skin", () -> AuroraClient.config.showCustomSkin, v -> AuroraClient.config.showCustomSkin = v); ry += 22;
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
            AuroraClient.config.save();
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
        int accent = AuroraClient.config.accentColor | 0xFF000000;
        ctx.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0xE0101018);
        ctx.fill(panelX, panelY, panelX + panelW, panelY + 2, accent);
        ctx.drawTextWithShadow(textRenderer, Text.literal(AuroraClient.NAME), panelX + 10, panelY + 10, accent);
        ctx.drawTextWithShadow(textRenderer, Text.literal("HUD Modules"), panelX + 10, panelY + 22, 0xFFAAAAAA);
        ctx.drawTextWithShadow(textRenderer, Text.literal("Features"), panelX + 20 + (panelW - 30) / 2, panelY + 22, 0xFFAAAAAA);
    }

    @Override
    public void close() {
        AuroraClient.config.save();
        client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
