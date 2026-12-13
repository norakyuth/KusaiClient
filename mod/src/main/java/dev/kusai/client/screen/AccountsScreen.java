package dev.kusai.client.screen;

import dev.kusai.client.Accounts;
import dev.kusai.client.KusaiClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.text.Text;

import java.util.List;
import java.util.UUID;

/** Switch account inside the game: your launcher accounts, or any cracked name. No restart. */
public class AccountsScreen extends Screen {
    private final Screen parent;
    private List<Accounts.Entry> accounts;
    private TextFieldWidget name;
    private String message;
    private int msgColor = 0xFFBBBBBB;

    public AccountsScreen(Screen parent) {
        super(Text.literal("Accounts"));
        this.parent = parent;
    }

    private int[] box() {
        int w = Math.min(300, width - 40);
        int rows = Math.max(1, Math.min(accounts.size(), 6));
        int h = 64 + rows * 26 + 58;
        return new int[]{(width - w) / 2, Math.max(10, (height - h) / 2), w, h};
    }

    @Override
    protected void init() {
        accounts = Accounts.list();
        int[] b = box();
        name = new TextFieldWidget(textRenderer, b[0] + 12, b[1] + b[3] - 50, b[2] - 24 - 70, 18, Text.literal("Name"));
        name.setMaxLength(16);
        name.setPlaceholder(Text.literal("Cracked name…"));
        addSelectableChild(name);
    }

    private int[] row(int i) {
        int[] b = box();
        return new int[]{b[0] + 10, b[1] + 34 + i * 26, b[2] - 20, 24};
    }

    private int[] useBtn() { int[] b = box(); return new int[]{b[0] + b[2] - 12 - 64, b[1] + b[3] - 50, 64, 18}; }
    private int[] backBtn() { int[] b = box(); return new int[]{b[0] + 12, b[1] + b[3] - 26, b[2] - 24, 18}; }

    private static boolean in(int[] r, double x, double y) { return x >= r[0] && x < r[0] + r[2] && y >= r[1] && y < r[1] + r[3]; }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int[] b = box();
        KusaiDraw.box(ctx, b[0], b[1], b[2], b[3], 0xF00C0C0C);
        KusaiDraw.outline(ctx, b[0], b[1], b[2], b[3], 0x40FFFFFF);
        ctx.drawText(textRenderer, "Switch account", b[0] + 12, b[1] + 12, 0xFFFFFFFF, true);
        ctx.drawText(textRenderer, "Playing as " + client.getSession().getUsername(), b[0] + 12, b[1] + 22, 0xFF8C8C8C, false);
        if (accounts.isEmpty())
            ctx.drawText(textRenderer, "No launcher accounts found. Type a cracked name below.", b[0] + 12, b[1] + 40, 0xFF8C8C8C, false);
        String current = client.getSession().getUsername();
        for (int i = 0; i < Math.min(6, accounts.size()); i++) {
            Accounts.Entry e = accounts.get(i);
            int[] r = row(i);
            boolean on = e.name().equals(current);
            boolean hover = in(r, mouseX, mouseY);
            KusaiDraw.box(ctx, r[0], r[1], r[2], r[3], on ? 0xF0FFFFFF : hover ? 0xF0303030 : 0xE01A1A1A);
            UUID id;
            try { id = UUID.fromString(e.uuid()); } catch (Exception ex) { id = UUID.nameUUIDFromBytes(e.name().getBytes()); }
            PlayerSkinDrawer.draw(ctx, on ? Avatar.skin(client) : DefaultSkinHelper.getSkinTextures(id), r[0] + 5, r[1] + 4, 16);
            int fg = on ? 0xFF000000 : 0xFFFFFFFF;
            ctx.drawText(textRenderer, e.name(), r[0] + 28, r[1] + 4, fg, false);
            String kind = e.premium() ? (e.expired() ? "Premium • sign-in expired" : "Premium") : "Cracked";
            ctx.drawText(textRenderer, on ? "Playing now" : kind, r[0] + 28, r[1] + 14, on ? 0xFF555555 : 0xFF8C8C8C, false);
        }
        name.render(ctx, mouseX, mouseY, delta);
        int[] u = useBtn(), k = backBtn();
        KusaiDraw.box(ctx, u[0], u[1], u[2], u[3], in(u, mouseX, mouseY) ? 0xF0FFFFFF : 0xF0D8D8D8);
        ctx.drawCenteredTextWithShadow(textRenderer, "Use", u[0] + u[2] / 2, u[1] + 5, 0xFF000000);
        KusaiDraw.box(ctx, k[0], k[1], k[2], k[3], in(k, mouseX, mouseY) ? 0xF0303030 : 0xE01A1A1A);
        ctx.drawCenteredTextWithShadow(textRenderer, "Back", k[0] + k[2] / 2, k[1] + 5, 0xFFFFFFFF);
        if (message != null) ctx.drawCenteredTextWithShadow(textRenderer, message, width / 2, b[1] + b[3] + 8, msgColor);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        try {
            double x = click.x(), y = click.y();
            for (int i = 0; i < Math.min(6, accounts.size()); i++) {
                if (in(row(i), x, y)) { use(accounts.get(i)); return true; }
            }
            if (in(useBtn(), x, y)) { useTyped(); return true; }
            if (in(backBtn(), x, y)) { close(); return true; }
        } catch (Throwable e) {
            KusaiClient.LOG.error("Account switch failed", e);
            say("Could not switch: " + e.getClass().getSimpleName(), 0xFFFF7777);
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (name.isFocused() && (input.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || input.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER)) {
            useTyped();
            return true;
        }
        return super.keyPressed(input);
    }

    private void useTyped() {
        String n = name.getText().trim();
        if (!n.matches("[A-Za-z0-9_]{3,16}")) { say("Names are 3-16 letters, numbers or _", 0xFFFF7777); return; }
        use(Accounts.offline(n));
    }

    private void use(Accounts.Entry e) {
        if (e.premium() && (e.token() == null || e.expired())) {
            say("This Microsoft sign-in expired. Open the KusaiClient launcher once to refresh it.", 0xFFFFCC77);
            return;
        }
        Accounts.use(e);
        say("Now playing as " + e.name(), 0xFFFFFFFF);
    }

    private void say(String m, int color) { message = m; msgColor = color; }

    @Override
    public void close() { client.setScreen(parent); }
}
