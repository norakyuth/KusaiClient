package dev.kusai.client.screen;

import dev.kusai.client.KusaiClient;
import dev.kusai.client.hud.HudModule;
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
            for (HudModule m : KusaiClient.hud.modules) { m.state().x = -1; m.state().y = -1; }
            KusaiClient.config.save();
        }).dimensions(width / 2 - 105, height - 28, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close())
                .dimensions(width / 2 + 5, height - 28, 100, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, width, height, 0x60000000);
        int accent = KusaiClient.config.accentColor | 0xFF000000;
        float f = HudModule.factor();
        mouseX = (int) (mouseX / f); mouseY = (int) (mouseY / f);
        ctx.getMatrices().pushMatrix();
        if (f != 1f) ctx.getMatrices().scale(f, f);
        for (HudModule m : KusaiClient.hud.modules) {
            int x = m.x(), y = m.y();
            m.draw(ctx, client, true);
            boolean hover = mouseX >= x && mouseX < x + m.w() && mouseY >= y && mouseY < y + m.h();
            int border = !m.enabled() ? 0x80FF5555 : (hover || m == dragging ? accent : 0x80FFFFFF);
            ctx.drawStrokedRectangle(x - 1, y - 1, m.w() + 2, m.h() + 2, border);
            if (!m.enabled()) ctx.fill(x, y, x + m.w(), y + m.h(), 0x80300000);
        }
        ctx.getMatrices().popMatrix();
        mouseX = (int) (mouseX * f); mouseY = (int) (mouseY * f);
        ctx.drawCenteredTextWithShadow(textRenderer, "Drag to move • Right-click to hide/show", width / 2, 8, 0xFFFFFFFF);
        super.render(ctx, mouseX, mouseY, delta);
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        // transparent: show the game behind
    }

    private HudModule at(double mx, double my) {
        for (int i = KusaiClient.hud.modules.size() - 1; i >= 0; i--) {
            HudModule m = KusaiClient.hud.modules.get(i);
            if (mx >= m.x() && mx < m.x() + m.w() && my >= m.y() && my < m.y() + m.h()) return m;
        }
        return null;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (super.mouseClicked(click, doubled)) return true;
        float f = HudModule.factor();
        double mx = click.x() / f, my = click.y() / f;
        HudModule m = at(mx, my);
        if (m == null) return false;
        if (click.button() == 1) {
            m.state().enabled = !m.state().enabled;
            KusaiClient.config.save();
            return true;
        }
        dragging = m;
        grabX = mx - m.x();
        grabY = my - m.y();
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (dragging != null) {
            float f = HudModule.factor();
            dragging.state().x = (int) Math.round(click.x() / f - grabX);
            dragging.state().y = (int) Math.round(click.y() / f - grabY);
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
            KusaiClient.config.save();
            return true;
        }
        return super.mouseReleased(click);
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
