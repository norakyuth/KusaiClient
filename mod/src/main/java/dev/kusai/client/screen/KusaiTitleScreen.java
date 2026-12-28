package dev.kusai.client.screen;

import dev.kusai.client.KusaiClient;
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
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Supplier;

/**
 * KusaiClient's main menu: a background you choose (Minecraft world, aura with lightning, or your own picture),
 * the KUSAI logo, clean dark buttons, and your animated avatar that you can click to dress up.
 */
public class KusaiTitleScreen extends Screen {
    /** A clickable box: a label, an icon, or both. {@code tip} shows when you hover an icon. */
    private record Btn(int x, int y, int w, int h, String label, String icon, Runnable action, boolean menuItem, String tip) {
        boolean hit(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private static final String BOLT = Icons.BOLT, HUD = Icons.HUD, GRID = Icons.GRID, GEAR = Icons.GEAR,
            DOTS = Icons.MORE, PERSON = Icons.PERSON, PEOPLE = Icons.PEOPLE, GLOBE = Icons.GLOBE, POWER = Icons.POWER,
            LANG = Icons.LANGUAGE, ACCESS = Icons.ACCESSIBILITY;

    private final List<Btn> buttons = new ArrayList<>();
    /** The open drop-down menu (the "more" menu or the background menu), or empty. */
    private final List<Btn> menu = new ArrayList<>();
    private String menuOwner;
    private final Random rnd = new Random();
    private final Avatar avatar = new Avatar();
    private List<List<int[]>> storm;
    private long boltAt, nextBolt = System.currentTimeMillis() + 900;
    private final long opened = System.currentTimeMillis();
    private int blockX, stageX, stageW;
    /** When the intro started (0 = not decided yet, -1 = not playing). Plays once each time the game starts. */
    private long introStart;
    private static boolean introPlayed;
    private float lastIntro = -1;
    private float flashNow;
    private final Choreo.Cam cam = new Choreo.Cam();
    private String error;
    private long errorUntil;

    public KusaiTitleScreen() {
        super(Text.translatable("narrator.screen.title"));
    }

    private int logoWidth() { return Math.min(92, width - 40); }

    @Override
    protected void init() {
        buttons.clear();
        menu.clear();
        menuOwner = null;
        int cw = 200;
        boolean stage = KusaiClient.config.avatarShow && width >= 420;
        int cx = stage ? Math.max(24, (int) (width * 0.10f)) : (width - cw) / 2;
        blockX = cx;
        int logoH = KusaiDraw.titleHeight(logoWidth()) + 14;
        int blockH = logoH + 12 + 24 * 4;
        int y = Math.max(40, (height - blockH) / 2 - 6) + logoH + 12;

        buttons.add(new Btn(cx, y, cw, 20, "Singleplayer", PERSON, () -> client.setScreen(new SelectWorldScreen(this)), false, null));
        y += 24;
        buttons.add(new Btn(cx, y, cw, 20, "Multiplayer", PEOPLE, () -> client.setScreen(
                client.options.skipMultiplayerWarning ? new MultiplayerScreen(this) : new MultiplayerWarningScreen(this)), false, null));
        y += 24;
        buttons.add(new Btn(cx, y, 98, 20, "KusaiClient", BOLT, () -> client.setScreen(new KusaiMenuScreen(this)), false, null));
        buttons.add(new Btn(cx + 102, y, 98, 20, "Options", GEAR, () -> client.setScreen(new OptionsScreen(this, client.options)), false, null));
        buttons.add(new Btn(cx + cw + 4, y, 20, 20, null, LANG, () -> client.setScreen(new LanguageOptionsScreen(this, client.options, client.getLanguageManager())), false, "Language"));
        y += 24;
        buttons.add(new Btn(cx, y, cw, 20, "Quit Game", POWER, () -> client.scheduleStop(), false, null));

        // top left: mods, profile, avatar & skin, background, screenshots
        int lx = 8;
        buttons.add(new Btn(lx, 8, 20, 20, null, GRID, () -> client.setScreen(new KusaiMenuScreen(this, 0)), false, "Mods"));
        lx += 24;
        buttons.add(new Btn(lx, 8, 20, 20, null, "account", () -> client.setScreen(new AccountsScreen(this)), false, "Switch account"));
        lx += 24;
        buttons.add(new Btn(lx, 8, 20, 20, null, Icons.HANGER, () -> client.setScreen(new WardrobeScreen(this)), false, "Avatar, skin, cape & shield"));
        lx += 24;
        int bgX = lx;
        buttons.add(new Btn(lx, 8, 20, 20, null, "image", () -> toggleMenu("bg", () -> backgroundMenu(bgX)), false, "Background"));
        lx += 24;
        buttons.add(new Btn(lx, 8, 20, 20, null, "camera", () -> client.setScreen(new ScreenshotsScreen(this)), false, "Screenshots"));

        // top right: player, FPS boost, settings, more
        int rx = width - 8 - 20;
        buttons.add(new Btn(rx, 8, 20, 20, null, DOTS, () -> toggleMenu("more", this::moreMenu), false, "More"));
        rx -= 24;
        buttons.add(new Btn(rx, 8, 20, 20, null, GEAR, () -> client.setScreen(new KusaiMenuScreen(this, 1)), false, "KusaiClient settings"));
        rx -= 24;
        buttons.add(new Btn(rx, 8, 20, 20, null, BOLT, () -> client.setScreen(new KusaiMenuScreen(this, 2)), false, "FPS boost"));
        String name = client.getSession().getUsername();
        int chipW = 30 + textRenderer.getWidth(name);
        rx -= chipW + 4;
        buttons.add(new Btn(rx, 8, chipW, 20, "\u0000player", null, () -> client.setScreen(new ProfileScreen(this)), false, null));

        // the avatar stands on its ring to the right of the menu
        int left = cx + cw + 30;
        stageW = width - 16 - left;
        stageX = left + stageW / 2;
        if (!stage || stageW < 110) stageW = 0;
        if (introStart == 0) {
            introStart = !introPlayed && KusaiClient.config.titleIntro && stageW > 0 ? System.currentTimeMillis() : -1;
            introPlayed = true;
        }
    }

    /** Where the player normally stands: feet on the ring, as big as fits. */
    private Choreo.Cam restCam() {
        float size = Math.min(0.34f, stageW * 0.85f / (0.95f * height));
        float feet = 0.86f;
        // the camera drifts slowly around the player, like a showcase stage
        float drift = (float) Math.sin(System.currentTimeMillis() / 1000.0 * 0.35) * 0.14f;
        return new Choreo.Cam().set(stageX / (float) width, feet - 0.9f * size, size, 0.9f, 0.32f + drift);
    }

    /** Seconds into the intro, or -1 when it is not playing. */
    private float introTime() {
        if (introStart <= 0) return -1;
        float s = (System.currentTimeMillis() - introStart) / 1000f;
        if (s >= Choreo.LENGTH) { introStart = -1; return -1; }
        return s;
    }

    private void skipIntro() { introStart = -1; }

    private List<Btn> moreMenu() {
        int dw = 130, dx = width - 8 - dw;
        return List.of(
                new Btn(dx, 32, dw, 18, "Minecraft Realms", GLOBE, () -> client.setScreen(new RealmsMainScreen(this)), true, null),
                new Btn(dx, 50, dw, 18, "Edit HUD", HUD, () -> client.setScreen(new HudEditorScreen(this)), true, null),
                new Btn(dx, 68, dw, 18, "Language", LANG, () -> client.setScreen(new LanguageOptionsScreen(this, client.options, client.getLanguageManager())), true, null),
                new Btn(dx, 86, dw, 18, "Accessibility", ACCESS, () -> client.setScreen(new AccessibilityOptionsScreen(this, client.options)), true, null));
    }

    private List<Btn> backgroundMenu(int x) {
        var cfg = KusaiClient.config;
        int dw = 150;
        boolean hasPic = cfg.titleBackgroundPath != null && !cfg.titleBackgroundPath.isBlank();
        List<Btn> l = new ArrayList<>();
        int y = 32;
        l.add(new Btn(x, y, dw, 18, mark("panorama") + "Minecraft world", "globe", () -> setBg("panorama"), true, null));
        l.add(new Btn(x, y += 18, dw, 18, mark("aura") + "Aura & lightning", BOLT, () -> setBg("aura"), true, null));
        if (hasPic) l.add(new Btn(x, y += 18, dw, 18, mark("custom") + "My picture", "image", () -> setBg("custom"), true, null));
        l.add(new Btn(x, y += 18, dw, 18, hasPic ? "Choose another picture…" : "Choose my picture…", "folder", TitleBackground::choose, true, null));
        l.add(new Btn(x, y += 18, dw, 18, "Lightning: " + (cfg.titleLightning ? "ON" : "OFF"), BOLT,
                () -> { cfg.titleLightning = !cfg.titleLightning; cfg.save(); }, true, null));
        l.add(new Btn(x, y += 18, dw, 18, "Black & white picture: " + (cfg.titleBackgroundMono ? "ON" : "OFF"), "image",
                () -> { cfg.titleBackgroundMono = !cfg.titleBackgroundMono; cfg.save(); }, true, null));
        l.add(new Btn(x, y += 18, dw, 18, "Intro at start: " + (cfg.titleIntro ? "ON" : "OFF"), "account",
                () -> { cfg.titleIntro = !cfg.titleIntro; cfg.save(); }, true, null));
        l.add(new Btn(x, y += 18, dw, 18, "Play the intro now", "account",
                () -> { if (stageW > 0) { introStart = System.currentTimeMillis(); lastIntro = -1; menu.clear(); menuOwner = null; } }, true, null));
        return l;
    }

    private static String mark(String mode) {
        return mode.equals(KusaiClient.config.titleBackground) ? "● " : "○ ";
    }

    private static void setBg(String mode) {
        KusaiClient.config.titleBackground = mode;
        KusaiClient.config.save();
    }

    private void toggleMenu(String owner, Supplier<List<Btn>> items) {
        boolean wasOpen = owner.equals(menuOwner);
        menu.clear();
        menuOwner = null;
        if (!wasOpen) {
            menu.addAll(items.get());
            menuOwner = owner;
        }
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        String mode = KusaiClient.config.titleBackground;
        if ("custom".equals(mode)) {
            ctx.fill(0, 0, width, height, 0xFF000000);
            if (TitleBackground.draw(ctx, width, height)) {
                ctx.fill(0, 0, width, height, 0x70000000);
                return;
            }
            mode = "aura";
        }
        if ("aura".equals(mode)) {
            TitleScene.draw(ctx, width, height, flashNow, mouseX);
            return;
        }
        super.renderBackground(ctx, mouseX, mouseY, delta); // the Minecraft world panorama
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        var cfg = KusaiClient.config;
        long now = System.currentTimeMillis();
        float fade = Math.min(1f, (now - opened) / 400f);

        float pulse = 0.5f + 0.5f * (float) Math.sin(now / 700.0);
        int lw = logoWidth();
        int lh = KusaiDraw.titleHeight(lw);
        int cw = 200;
        int lx = blockX + (cw - lw) / 2;
        int ly = buttons.get(0).y - 14 - lh - 10;
        int lcx = blockX + cw / 2;
        float s = introTime();
        boolean stage = stageW > 0;

        // a storm: branching bolts from the sky down to the horizon behind the player (or to the logo)
        boolean introBolt = s >= Choreo.BOLT_AT && lastIntro >= 0 && lastIntro < Choreo.BOLT_AT;
        lastIntro = s;
        if ((cfg.titleLightning && now >= nextBolt) || introBolt) {
            int tx = stage ? stageX + (rnd.nextBoolean() ? -1 : 1) * (stageW / 4 + rnd.nextInt(Math.max(1, stageW / 4))) : lx + rnd.nextInt(Math.max(1, lw));
            int ty = stage ? TitleScene.horizon(height) : ly + lh / 2;
            storm = KusaiDraw.storm(rnd, tx + rnd.nextInt(81) - 40, -10, tx, ty);
            boltAt = now;
            nextBolt = now + 4500 + rnd.nextInt(6000);
            KusaiDraw.thunder(introBolt ? 1f : 0.5f + rnd.nextFloat() * 0.5f);
        }
        float flash = storm == null ? 0 : Math.max(0, 1f - (now - boltAt) / 420f);
        if (storm != null && now - boltAt > 90 && now - boltAt < 160) flash = Math.max(flash, 0.35f);
        flashNow = flash;

        if (flash > 0) {
            ctx.fill(0, 0, width, height, ((int) (flash * 34) << 24) | 0xFFFFFF);
            for (List<int[]> bl : storm) {
                List<int[]> shadow = new ArrayList<>();
                for (int[] pt : bl) shadow.add(new int[]{pt[0] + 3, pt[1] + 2});
                KusaiDraw.drawBolt(ctx, shadow, flash * 0.8f, true);
            }
            for (List<int[]> bl : storm) KusaiDraw.drawBolt(ctx, bl, flash * (bl == storm.get(0) ? 1f : 0.6f), false);
        }

        drawAvatar(ctx, mouseX, mouseY, flash, s);

        KusaiDraw.glow(ctx, lcx, ly + lh / 2, lw * 3 / 4, ((int) ((50 + 40 * pulse + 120 * flash) * fade) << 24) | 0xFFFFFF);
        KusaiDraw.title(ctx, lx, ly, lw);
        ctx.drawCenteredTextWithShadow(textRenderer, KusaiDraw.spaced("CLIENT"), lcx, ly + lh + 2, 0xFFCCCCCC);

        String tip = null;
        for (Btn b : buttons) {
            drawButton(ctx, b, mouseX, mouseY);
            if (b.tip != null && menu.isEmpty() && b.hit(mouseX, mouseY)) tip = b.tip;
        }
        if (!menu.isEmpty()) {
            Btn first = menu.get(0), last = menu.get(menu.size() - 1);
            KusaiDraw.box(ctx, first.x - 2, first.y - 2, first.w + 4, last.y + last.h - first.y + 4, 0xF0121212);
            KusaiDraw.outline(ctx, first.x - 2, first.y - 2, first.w + 4, last.y + last.h - first.y + 4, 0x30FFFFFF);
            for (Btn b : menu) drawButton(ctx, b, mouseX, mouseY);
        }
        if (tip != null) ctx.drawTooltip(textRenderer, Text.literal(tip), mouseX, mouseY);

        String ver = "KusaiClient " + version() + "  •  Minecraft " + SharedConstants.getGameVersion().name();
        ctx.drawCenteredTextWithShadow(textRenderer, ver, width / 2, height - 14, 0x90FFFFFF);
        if (error != null && now < errorUntil) ctx.drawCenteredTextWithShadow(textRenderer, error, width / 2, height - 58, 0xFFFF7777);
    }

    /** The player's clickable area (when standing on the ring). */
    private int[] avatarBox() {
        Choreo.Cam r = restCam();
        int size = (int) (r.size * height);
        int feet = (int) (height * 0.86f);
        return new int[]{stageX - size / 2, feet - size * 2, stageX + size / 2, feet};
    }

    private void drawAvatar(DrawContext ctx, int mouseX, int mouseY, float flash, float s) {
        if (!KusaiClient.config.avatarShow || stageW <= 0) return;
        Choreo.Cam rest = restCam();
        int[] box = avatarBox();
        boolean hover = s < 0 && mouseX >= box[0] && mouseX < box[2] && mouseY >= box[1] && mouseY < box[3] && menu.isEmpty();
        int ringR = (int) (rest.size * height * 0.75f);
        int feet = (int) (height * 0.86f);
        // the ring fades in as the camera pulls back at the end of the intro
        float ringA = s < 0 ? 1 : Choreo.k(s, 9.0f, Choreo.LENGTH);
        float bright = (hover ? 1f : 0.4f) + flash;
        if (ringA > 0) TitleScene.ring(ctx, stageX, feet, ringR, false, bright * ringA);
        cam.set(rest.x, rest.y, rest.size, rest.focus, rest.yaw);
        try {
            avatar.render(ctx, 0, 0, width, height, cam, s, mouseX, mouseY);
        } catch (Throwable e) {
            KusaiClient.LOG.error("Could not draw the avatar; hiding it", e);
            KusaiClient.config.avatarShow = false;
        }
        if (ringA > 0) TitleScene.ring(ctx, stageX, feet, ringR, true, bright * ringA);
        if (hover) ctx.drawCenteredTextWithShadow(textRenderer, "Click to customise", stageX, feet + 8, 0xFFFFFFFF);
        if (s >= 0) {
            // cinematic: fade in from black, white flash on each cut, a skip hint
            if (cam.black > 0) ctx.fill(0, 0, width, height, ((int) (cam.black * 255) << 24));
            if (cam.flash > 0) ctx.fill(0, 0, width, height, ((int) (cam.flash * 150) << 24) | 0xFFFFFF);
            int a = (int) (110 + 80 * Math.sin(System.currentTimeMillis() / 300.0));
            ctx.drawCenteredTextWithShadow(textRenderer, "Press SPACE to skip", stageX, height - 30, (a << 24) | 0xFFFFFF);
        }
    }

    private void drawButton(DrawContext ctx, Btn b, int mx, int my) {
        boolean hover = b.hit(mx, my) && (menu.isEmpty() || b.menuItem || !overMenu(mx, my));
        if (b.menuItem) {
            if (hover) ctx.fill(b.x, b.y, b.x + b.w, b.y + b.h, 0x24FFFFFF);
        } else {
            boolean open = b.icon != null && menuOwner != null && b.tip != null
                    && (("bg".equals(menuOwner) && "image".equals(b.icon)) || ("more".equals(menuOwner) && DOTS.equals(b.icon)));
            KusaiDraw.box(ctx, b.x, b.y, b.w, b.h, open ? 0xF0FFFFFF : hover ? 0xF0303030 : 0xE0121212);
            if (hover && !open) KusaiDraw.outline(ctx, b.x, b.y, b.w, b.h, 0x70FFFFFF);
            if (open) {
                KusaiDraw.icon(ctx, b.icon, b.x + (b.w - 12) / 2, b.y + (b.h - 12) / 2, 12, 0xFF000000);
                return;
            }
        }

        if ("\u0000player".equals(b.label)) {
            PlayerSkinDrawer.draw(ctx, Avatar.skin(client), b.x + 5, b.y + 4, 12);
            ctx.drawText(textRenderer, client.getSession().getUsername(), b.x + 22, b.y + 6, 0xFFFFFFFF, false);
            return;
        }
        int color = 0xFFFFFFFF;
        if (b.label == null) {
            KusaiDraw.icon(ctx, b.icon, b.x + (b.w - 12) / 2, b.y + (b.h - 12) / 2, 12, color);
            return;
        }
        int tw = textRenderer.getWidth(b.label);
        if (b.menuItem) {
            KusaiDraw.icon(ctx, b.icon, b.x + 5, b.y + (b.h - 11) / 2, 11, color);
            ctx.drawText(textRenderer, b.label, b.x + 22, b.y + (b.h - 8) / 2 + 1, color, false);
            return;
        }
        int total = (b.icon != null ? 15 : 0) + tw;
        int sx = b.x + (b.w - total) / 2;
        if (b.icon != null) KusaiDraw.icon(ctx, b.icon, sx - 1, b.y + (b.h - 12) / 2, 12, color);
        ctx.drawText(textRenderer, b.label, sx + (b.icon != null ? 15 : 0), b.y + (b.h - 8) / 2 + 1, color, false);
    }

    private static String version() {
        return FabricLoader.getInstance().getModContainer("kusai").map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("");
    }

    private boolean overMenu(double mx, double my) {
        if (menu.isEmpty()) return false;
        Btn first = menu.get(0), last = menu.get(menu.size() - 1);
        return mx >= first.x && mx < first.x + first.w && my >= first.y && my < last.y + last.h;
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) return super.mouseClicked(click, doubled);
        double mx = click.x(), my = click.y();
        if (!menu.isEmpty()) {
            for (Btn b : menu) {
                if (b.hit(mx, my)) {
                    String owner = menuOwner;
                    run(b);
                    // the background menu stays open so you can see the change; rebuild its labels
                    if ("bg".equals(owner) && client.currentScreen == this) {
                        int x = menu.isEmpty() ? 8 : menu.get(0).x;
                        menu.clear();
                        menu.addAll(backgroundMenu(x));
                        menuOwner = owner;
                    } else {
                        menu.clear();
                        menuOwner = null;
                    }
                    return true;
                }
            }
            boolean onOwner = buttons.stream().anyMatch(b -> b.hit(mx, my) && b.tip != null
                    && (("bg".equals(menuOwner) && "image".equals(b.icon)) || ("more".equals(menuOwner) && DOTS.equals(b.icon))));
            if (!onOwner) { menu.clear(); menuOwner = null; return true; }
        }
        for (Btn b : buttons) {
            if (b.hit(mx, my)) {
                run(b);
                return true;
            }
        }
        if (KusaiClient.config.avatarShow && stageW > 0) {
            if (introTime() >= 0 && mx > blockX + 230) { skipIntro(); return true; }
            int[] box = avatarBox();
            if (mx >= box[0] && mx < box[2] && my >= box[1] && my < box[3]) {
                client.setScreen(new WardrobeScreen(this));
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    public void showError(String msg) {
        error = msg;
        errorUntil = System.currentTimeMillis() + 8000;
    }

    /** Runs a button; if something goes wrong it shows a message instead of closing the game. */
    private void run(Btn b) {
        try {
            b.action.run();
        } catch (Throwable e) {
            KusaiClient.LOG.error("Main menu button '{}' failed", b.label != null ? b.label : b.tip, e);
            error = "That didn't work: " + e.getClass().getSimpleName() + ". Send latest.log to KusaiClient.";
            errorUntil = System.currentTimeMillis() + 6000;
            if (client.currentScreen != this) client.setScreen(this);
        }
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyInput input) {
        if (introTime() >= 0 && (input.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_SPACE || input.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE)) {
            skipIntro();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
