package dev.aurora.client.hud.modules;

import dev.aurora.client.AuroraClient;
import dev.aurora.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;

public class KeystrokesModule extends HudModule {
    private static final int S = 22, G = 2;
    private final CpsTracker cps;

    public KeystrokesModule(CpsTracker cps) { super("keystrokes", "Keystrokes", 4, 104); this.cps = cps; }

    @Override
    public void render(DrawContext ctx, MinecraftClient client, int x, int y, boolean preview) {
        var o = client.options;
        key(ctx, client, x + S + G, y, S, S, "W", o.forwardKey);
        key(ctx, client, x, y + S + G, S, S, "A", o.leftKey);
        key(ctx, client, x + S + G, y + S + G, S, S, "S", o.backKey);
        key(ctx, client, x + 2 * (S + G), y + S + G, S, S, "D", o.rightKey);
        int half = (3 * S + 2 * G - G) / 2;
        box(ctx, client, x, y + 2 * (S + G), half, S, cps.left() + " CPS", "LMB", cps.leftDown());
        box(ctx, client, x + half + G, y + 2 * (S + G), half, S, cps.right() + " CPS", "RMB", cps.rightDown());
        int sy = y + 3 * (S + G);
        boolean jump = o.jumpKey.isPressed();
        ctx.fill(x, sy, x + 3 * S + 2 * G, sy + 10, jump ? 0xD0FFFFFF : 0x90000000);
        ctx.fill(x + 16, sy + 4, x + 3 * S + 2 * G - 16, sy + 6, jump ? 0xFF000000 : 0xFFFFFFFF);
        width = 3 * S + 2 * G;
        height = 3 * (S + G) + 10;
    }

    private void key(DrawContext ctx, MinecraftClient c, int x, int y, int w, int h, String label, KeyBinding k) {
        box(ctx, c, x, y, w, h, null, label, k.isPressed());
    }

    private void box(DrawContext ctx, MinecraftClient c, int x, int y, int w, int h, String sub, String label, boolean down) {
        ctx.fill(x, y, x + w, y + h, down ? 0xD0FFFFFF : 0x90000000);
        int color = down ? 0xFF000000 : 0xFFFFFFFF;
        if (sub == null) {
            ctx.drawText(c.textRenderer, label, x + (w - c.textRenderer.getWidth(label)) / 2, y + (h - 8) / 2, color, !down);
        } else {
            ctx.drawText(c.textRenderer, label, x + (w - c.textRenderer.getWidth(label)) / 2, y + 3, color, !down);
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(x + w / 2f, y + 13);
            ctx.getMatrices().scale(0.6f, 0.6f);
            ctx.drawText(c.textRenderer, sub, -c.textRenderer.getWidth(sub) / 2, 0, down ? 0xFF333333 : AuroraClient.config.accentColor | 0xFF000000, false);
            ctx.getMatrices().popMatrix();
        }
    }
}
