package dev.kusai.client.screen;

import dev.kusai.client.KusaiClient;
import dev.kusai.client.cosmetics.Cosmetics;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerWarningScreen;
import net.minecraft.client.gui.screen.option.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screen.option.LanguageOptionsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.realms.gui.screen.RealmsMainScreen;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** KusaiClient's main menu: the blurred world behind, the pixel KUSAI logo, and clean dark buttons. */
public class KusaiTitleScreen extends Screen {
    /** A clickable box: a label, a small pixel icon, or both. */
    private record Btn(int x, int y, int w, int h, String label, String icon, Runnable action, boolean dropdownItem) {
        boolean hit(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private static final String BOLT = Icons.BOLT, BRUSH = Icons.BRUSH, HUD = Icons.HUD, GRID = Icons.GRID, GEAR = Icons.GEAR,
            DOTS = Icons.MORE, PERSON = Icons.PERSON, PEOPLE = Icons.PEOPLE, GLOBE = Icons.GLOBE, POWER = Icons.POWER,
            LANG = Icons.LANGUAGE, ACCESS = Icons.ACCESSIBILITY;

    private final List<Btn> buttons = new ArrayList<>();
    private final List<Btn> dropdown = new ArrayList<>();
    private boolean dropdownOpen;
    private final Random rnd = new Random();
    private List<int[]> bolt, bolt2;
    private long boltAt, nextBolt = System.currentTimeMillis() + 900;
    private final long opened = System.currentTimeMillis();

    public KusaiTitleScreen() {
        super(Text.translatable("narrator.screen.title"));
    }

    @Override
    protected void init() {
        buttons.clear();
        dropdown.clear();
        int cw = 200, cx = (width - cw) / 2;
        int logoH = 7 * 4 + 14;
        int blockH = logoH + 12 + 24 * 3;
        int y = Math.max(40, (height - blockH) / 2 - 6) + logoH + 12;

        buttons.add(new Btn(cx, y, cw, 20, "Singleplayer", PERSON, () -> client.setScreen(new SelectWorldScreen(this)), false));
        y += 24;
        buttons.add(new Btn(cx, y, cw, 20, "Multiplayer", PEOPLE, () -> client.setScreen(
                client.options.skipMultiplayerWarning ? new MultiplayerScreen(this) : new MultiplayerWarningScreen(this)), false));
        y += 24;
        buttons.add(new Btn(cx, y, 98, 20, "KusaiClient", BOLT, () -> client.setScreen(new KusaiMenuScreen(this)), false));
        buttons.add(new Btn(cx + 102, y, 98, 20, "Options", GEAR, () -> client.setScreen(new OptionsScreen(this, client.options)), false));
        buttons.add(new Btn(cx + cw + 4, y, 20, 20, null, LANG, () -> client.setScreen(new LanguageOptionsScreen(this, client.options, client.getLanguageManager())), false));

        int qw = 120;
        buttons.add(new Btn((width - qw) / 2, height - 42, qw, 20, "Quit Game", POWER, () -> client.scheduleStop(), false));

        // top left: quick tools
        buttons.add(new Btn(8, 8, 20, 20, null, BOLT, () -> client.setScreen(new KusaiMenuScreen(this, 2)), false));
        buttons.add(new Btn(32, 8, 20, 20, null, BRUSH, () -> client.setScreen(new KusaiMenuScreen(this, 3)), false));
        buttons.add(new Btn(56, 8, 20, 20, null, HUD, () -> client.setScreen(new HudEditorScreen(this)), false));

        // top right: player, modules, settings, more
        int rx = width - 8 - 20;
        buttons.add(new Btn(rx, 8, 20, 20, null, DOTS, () -> dropdownOpen = !dropdownOpen, false));
        rx -= 24;
        buttons.add(new Btn(rx, 8, 20, 20, null, GEAR, () -> client.setScreen(new OptionsScreen(this, client.options)), false));
        rx -= 24;
        buttons.add(new Btn(rx, 8, 20, 20, null, GRID, () -> client.setScreen(new KusaiMenuScreen(this, 0)), false));
        String name = client.getSession().getUsername();
        int chipW = 30 + textRenderer.getWidth(name);
        rx -= chipW + 4;
        buttons.add(new Btn(rx, 8, chipW, 20, "\u0000player", null, () -> client.setScreen(new KusaiMenuScreen(this, 3)), false));

        int dw = 120, dx = width - 8 - dw;
        dropdown.add(new Btn(dx, 32, dw, 18, "Minecraft Realms", GLOBE, () -> client.setScreen(new RealmsMainScreen(this)), true));
        dropdown.add(new Btn(dx, 50, dw, 18, "Language", LANG, () -> client.setScreen(new LanguageOptionsScreen(this, client.options, client.getLanguageManager())), true));
        dropdown.add(new Btn(dx, 68, dw, 18, "Accessibility", ACCESS, () -> client.setScreen(new AccessibilityOptionsScreen(this, client.options)), true));
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta); // panorama, blur and darkening come from renderBackground
        long now = System.currentTimeMillis();
        float fade = Math.min(1f, (now - opened) / 400f);

        // logo + lightning
        int px = 4;
        int lw = KusaiDraw.pixelWidth("KUSAI", px);
        int lx = (width - lw) / 2;
        int ly = buttons.get(0).y - 12 - (7 * px + 14);
        if (now >= nextBolt) {
            int bx = lx + rnd.nextInt(Math.max(1, lw));
            bolt = KusaiDraw.bolt(rnd, bx, ly - 40, bx + rnd.nextInt(41) - 20, ly + 7 * px + 6, 5);
            bolt2 = rnd.nextBoolean() ? KusaiDraw.bolt(rnd, bx - 14, ly - 30, bx + rnd.nextInt(51) - 30, ly + 20, 4) : null;
            boltAt = now;
            nextBolt = now + 2500 + rnd.nextInt(4500);
        }
        float flash = bolt == null ? 0 : Math.max(0, 1f - (now - boltAt) / 380f);
        if (flash > 0) {
            ctx.fill(0, 0, width, height, ((int) (flash * 28) << 24) | 0xFFFFFF);
            if (bolt2 != null) KusaiDraw.drawBolt(ctx, bolt2, flash * 0.9f, true);
            KusaiDraw.drawBolt(ctx, bolt, flash, false);
        }
        float pulse = 0.5f + 0.5f * (float) Math.sin(now / 700.0);
        for (int i = 10; i > 0; i -= 2) {
            int a = (int) ((4 + 10 * pulse + 30 * flash) * (1f - i / 11f) * fade);
            ctx.fill(lx - i, ly - i, lx + lw + px + i, ly + 7 * px + px + i, (a << 24) | 0xFFFFFF);
        }
        KusaiDraw.pixelText(ctx, "KUSAI", lx, ly, px, px);
        ctx.drawCenteredTextWithShadow(textRenderer, KusaiDraw.spaced("CLIENT"), width / 2, ly + 7 * px + 6, 0xFFAAAAAA);

        for (Btn b : buttons) drawButton(ctx, b, mouseX, mouseY);
        if (dropdownOpen) {
            Btn first = dropdown.get(0);
            Btn last = dropdown.get(dropdown.size() - 1);
            KusaiDraw.box(ctx, first.x - 2, first.y - 2, first.w + 4, last.y + last.h - first.y + 4, 0xF0121212);
            for (Btn b : dropdown) drawButton(ctx, b, mouseX, mouseY);
        }

        String ver = "KusaiClient " + version() + "  •  Minecraft " + SharedConstants.getGameVersion().name();
        ctx.drawCenteredTextWithShadow(textRenderer, ver, width / 2, height - 14, 0x90FFFFFF);
    }

    private void drawButton(DrawContext ctx, Btn b, int mx, int my) {
        boolean hover = b.hit(mx, my) && (!dropdownOpen || b.dropdownItem || !overDropdown(mx, my));
        if (b.dropdownItem) {
            if (hover) ctx.fill(b.x, b.y, b.x + b.w, b.y + b.h, 0x24FFFFFF);
        } else {
            KusaiDraw.box(ctx, b.x, b.y, b.w, b.h, hover ? 0xF0303030 : 0xE0121212);
            if (hover) KusaiDraw.outline(ctx, b.x, b.y, b.w, b.h, 0x70FFFFFF);
        }

        if ("\u0000player".equals(b.label)) {
            PlayerSkinDrawer.draw(ctx, skin(), b.x + 5, b.y + 4, 12);
            ctx.drawText(textRenderer, client.getSession().getUsername(), b.x + 22, b.y + 6, 0xFFFFFFFF, false);
            return;
        }
        int color = 0xFFFFFFFF;
        if (b.label == null) {
            KusaiDraw.icon(ctx, b.icon, b.x + (b.w - 12) / 2, b.y + (b.h - 12) / 2, 12, color);
            return;
        }
        int tw = textRenderer.getWidth(b.label);
        if (b.dropdownItem) {
            KusaiDraw.icon(ctx, b.icon, b.x + 5, b.y + (b.h - 11) / 2, 11, color);
            ctx.drawText(textRenderer, b.label, b.x + 22, b.y + (b.h - 8) / 2 + 1, color, false);
            return;
        }
        int total = (b.icon != null ? 15 : 0) + tw;
        int sx = b.x + (b.w - total) / 2;
        if (b.icon != null) KusaiDraw.icon(ctx, b.icon, sx - 1, b.y + (b.h - 12) / 2, 12, color);
        ctx.drawText(textRenderer, b.label, sx + (b.icon != null ? 15 : 0), b.y + (b.h - 8) / 2 + 1, color, false);
    }

    private SkinTextures skin() {
        var uuid = client.getSession().getUuidOrNull();
        return Cosmetics.apply(uuid == null ? DefaultSkinHelper.getSteve() : DefaultSkinHelper.getSkinTextures(uuid));
    }

    private static String version() {
        return FabricLoader.getInstance().getModContainer("kusai").map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("");
    }

    private boolean overDropdown(double mx, double my) {
        Btn first = dropdown.get(0), last = dropdown.get(dropdown.size() - 1);
        return mx >= first.x && mx < first.x + first.w && my >= first.y && my < last.y + last.h;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) return super.mouseClicked(click, doubled);
        double mx = click.x(), my = click.y();
        if (dropdownOpen) {
            for (Btn b : dropdown) if (b.hit(mx, my)) { dropdownOpen = false; b.action.run(); return true; }
            Btn dots = buttons.stream().filter(b -> b.icon == DOTS).findFirst().orElse(null);
            if (dots == null || !dots.hit(mx, my)) { dropdownOpen = false; return true; }
        }
        for (Btn b : buttons) {
            if (b.hit(mx, my)) {
                b.action.run();
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
