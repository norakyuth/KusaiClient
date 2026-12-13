package dev.aurora.client.screen;

import dev.aurora.client.AuroraClient;
import dev.aurora.client.hud.HudModule;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Drag HUD modules around. Right-click a module to hide/show it. */
public class HudEditorScreen extends Screen {
    private final Screen parent;
    private HudModule dragging;
    private double grabX, grabY;

    public HudEditorScreen(Screen parent) {
        super(Text.literal("Edit HUD"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        addDrawableChild(ButtonWidget.builder(Text.literal("Reset Layout"), b -> {
            for (HudModule m : AuroraClient.hud.modules) { m.state().x = -1; m.state().y = -1; }
            AuroraClient.config.save();
        }).dimensions(width / 2 - 105, height - 28, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close())
                .dimensions(width / 2 + 5, height - 28, 100, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, width, height, 0x60000000);
        int accent = AuroraClient.config.accentColor | 0xFF000000;
        for (HudModule m : AuroraClient.hud.modules) {
            int x = m.x(), y = m.y();
            m.render(ctx, client, x, y, true);
            boolean hover = mouseX >= x && mouseX < x + m.width && mouseY >= y && mouseY < y + m.height;
            int border = !m.enabled() ? 0x80FF5555 : (hover || m == dragging ? accent : 0x80FFFFFF);
            ctx.drawStrokedRectangle(x - 1, y - 1, m.width + 2, m.height + 2, border);
            if (!m.enabled()) ctx.fill(x, y, x + m.width, y + m.height, 0x80300000);
        }
        ctx.drawCenteredTextWithShadow(textRenderer, "Drag to move • Right-click to hide/show", width / 2, 8, 0xFFFFFFFF);
        super.render(ctx, mouseX, mouseY, delta);
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        // transparent: show the game behind
    }

    private HudModule at(double mx, double my) {
        for (int i = AuroraClient.hud.modules.size() - 1; i >= 0; i--) {
            HudModule m = AuroraClient.hud.modules.get(i);
            if (mx >= m.x() && mx < m.x() + m.width && my >= m.y() && my < m.y() + m.height) return m;
        }
        return null;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (super.mouseClicked(click, doubled)) return true;
        HudModule m = at(click.x(), click.y());
        if (m == null) return false;
        if (click.button() == 1) {
            m.state().enabled = !m.state().enabled;
            AuroraClient.config.save();
            return true;
        }
        dragging = m;
        grabX = click.x() - m.x();
        grabY = click.y() - m.y();
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (dragging != null) {
            dragging.state().x = (int) Math.round(click.x() - grabX);
            dragging.state().y = (int) Math.round(click.y() - grabY);
            dragging.state().x = dragging.x();
            dragging.state().y = dragging.y();
            return true;
        }
        return super.mouseDragged(click, offsetX, offsetY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (dragging != null) {
            dragging = null;
            AuroraClient.config.save();
            return true;
        }
        return super.mouseReleased(click);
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
