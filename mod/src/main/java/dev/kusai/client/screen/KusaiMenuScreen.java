package dev.kusai.client.screen;

import dev.kusai.client.FpsBoost;
import dev.kusai.client.KusaiClient;
import dev.kusai.client.cosmetics.Cosmetics;
import dev.kusai.client.hud.HudModule;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.particle.ParticlesMode;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * The KusaiClient menu (Right Shift, or the KusaiClient buttons): a sidebar, a searchable grid of mods
 * you click to switch on and off, a gear on each for its settings, and pages for FPS Boost, cosmetics and settings.
 */
public class KusaiMenuScreen extends Screen {
    private enum Page { MODS, FPS, COSMETICS, SETTINGS, MOD }
    private enum Filter { ALL("All", Icons.GRID), HUD("HUD", Icons.BARS), VISUAL("Visual", Icons.EYE), GAMEPLAY("Gameplay", Icons.PAD);
        final String label; final String icon;
        Filter(String label, String icon) { this.label = label; this.icon = icon; }
    }

    /** One tile in the grid. */
    private record Mod(String name, String icon, Filter category, BooleanSupplier on, Consumer<Boolean> set, Runnable settings) {}

    /** One line on a settings page: a switch, a - value + stepper, or a button. */
    private static final class Row {
        String name, desc;
        BooleanSupplier get; Consumer<Boolean> set;
        IntSupplier value; IntConsumer change; String unit;
        Runnable action; String actionLabel;
        float anim;
    }

    /** Sidebar entries; a null page means Edit HUD. */
    private record Nav(Page page, String icon, String label, int y) {}

    private static Page lastPage = Page.MODS;
    private static Filter lastFilter = Filter.ALL;

    private final Screen parent;
    private Page page = lastPage;
    private Filter filter = lastFilter;
    private Mod openMod;
    private final List<Mod> mods = new ArrayList<>();
    private final List<Mod> shown = new ArrayList<>();
    private final List<Row> rows = new ArrayList<>();
    private TextFieldWidget search;
    private long resetArmedUntil;

    private int px, py, pw, ph, side, cx, cy, cw, ch, gridTop, gridBottom, cols, tileW, tileH;
    private double scroll, scrollTarget;
    private final long opened = System.currentTimeMillis();
    private final Random rnd = new Random();
    private List<int[]> bolt;
    private long boltAt, nextBolt = System.currentTimeMillis() + 700;
    private List<List<int[]>> storm;
    private long stormAt, nextStorm = System.currentTimeMillis() + 1200;
    private List<int[]> hoverBolt;
    private long hoverBoltAt;
    private Mod hoverMod;

    private static final int GAP = 6, ROW_H = 26, HEADER_H = 24;

    public KusaiMenuScreen(Screen parent) {
        super(Text.literal(KusaiClient.NAME));
        this.parent = parent;
    }

    /** Opens on a page: 0 mods, 1 settings, 2 FPS Boost, 3 cosmetics. */
    public KusaiMenuScreen(Screen parent, int pageIndex) {
        this(parent);
        page = lastPage = switch (pageIndex) {
            case 1 -> Page.SETTINGS;
            case 2 -> Page.FPS;
            case 3 -> Page.COSMETICS;
            default -> Page.MODS;
        };
    }

    // ------------------------------------------------------------------ setup

    @Override
    protected void init() {
        pw = Math.min(560, width - 12);
        ph = Math.min(320, height - 12);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        side = 56;
        cx = px + side + 10;
        cy = py + 8;
        cw = pw - side - 18;
        ch = ph - 16;
        gridTop = cy + HEADER_H + 8;
        gridBottom = cy + ch - 26;
        cols = cw >= 400 ? 4 : cw >= 270 ? 3 : 2;
        tileW = (cw - (cols - 1) * GAP) / cols;
        tileH = Math.max(52, Math.min(72, tileW * 6 / 10));

        buildMods();
        String old = search == null ? "" : search.getText();
        int sx = cx + 70;
        search = new TextFieldWidget(textRenderer, sx + 16, cy + 8, Math.max(40, resetX() - 8 - sx - 16), 12, Text.literal("Search"));
        search.setDrawsBackground(false);
        search.setMaxLength(40);
        search.setText(old);
        search.setChangedListener(s -> { scrollTarget = scroll = 0; refilter(); });
        addSelectableChild(search);
        refilter();
        if (page != Page.MODS) buildRows();
    }

    private void buildMods() {
        mods.clear();
        var cfg = KusaiClient.config;
        for (HudModule m : KusaiClient.hud.modules) {
            mods.add(new Mod(m.name, iconFor(m.id), Filter.HUD, () -> m.state().enabled, v -> m.state().enabled = v, () -> {
                toggle("Show on screen", "Turn " + m.name + " on or off", () -> m.state().enabled, v -> m.state().enabled = v);
                toggle("Dark background", "A box behind every HUD item", () -> cfg.hudBackground, v -> cfg.hudBackground = v);
                button("Move it", "Drag HUD items anywhere", "Edit HUD", () -> client.setScreen(new HudEditorScreen(this)));
                button("Reset position", "Put " + m.name + " back where it started", "Reset", () -> { m.state().x = -1; m.state().y = -1; });
            }));
        }
        mods.add(new Mod("Toggle Sprint", Icons.RUN, Filter.GAMEPLAY, () -> cfg.toggleSprint, v -> cfg.toggleSprint = v, null));
        mods.add(new Mod("Zoom", Icons.ZOOM, Filter.VISUAL, () -> cfg.zoom, v -> cfg.zoom = v, () -> {
            toggle("Zoom", "Hold C to zoom in", () -> cfg.zoom, v -> cfg.zoom = v);
            stepper("Zoom strength", "How close the zoom gets", () -> Math.round(cfg.zoomFactor), v -> cfg.zoomFactor = clamp(v, 2, 10), "x");
            toggle("Smooth zoom", "Cinematic camera while zooming", () -> cfg.zoomSmoothCamera, v -> cfg.zoomSmoothCamera = v);
        }));
        mods.add(new Mod("Fullbright", Icons.BULB, Filter.VISUAL, () -> cfg.fullbright, v -> {
            cfg.fullbright = v;
            KusaiClient.applyFullbright(client);
        }, null));
        mods.add(new Mod("FPS Boost", Icons.BOLT12, Filter.VISUAL, () -> cfg.fpsBoost, FpsBoost::setBoost, () -> select(Page.FPS)));
        mods.add(new Mod("Cape", Icons.CAPE, Filter.VISUAL, () -> cfg.showCape, v -> cfg.showCape = v, () -> select(Page.COSMETICS)));
        mods.add(new Mod("Custom Skin", Icons.SKIN, Filter.VISUAL, () -> cfg.showCustomSkin, v -> cfg.showCustomSkin = v, () -> select(Page.COSMETICS)));
    }

    private static String iconFor(String id) {
        return switch (id) {
            case "fps" -> Icons.FPS;
            case "cps" -> Icons.MOUSE;
            case "ping" -> Icons.PING;
            case "coords" -> Icons.AXES;
            case "clock" -> Icons.CLOCK;
            case "sprint" -> Icons.SPRINT;
            case "keystrokes" -> Icons.KEYS;
            case "armor" -> Icons.ARMOR;
            case "potions" -> Icons.POTION;
            case "direction" -> Icons.COMPASS;
            case "memory" -> Icons.CHIP;
            case "day" -> Icons.SUN;
            case "speed" -> Icons.SPEED;
            case "server" -> Icons.SERVER;
            default -> Icons.GRID;
        };
    }

    private void refilter() {
        shown.clear();
        String q = search == null ? "" : search.getText().trim().toLowerCase(Locale.ROOT);
        for (Mod m : mods) {
            if (filter != Filter.ALL && m.category != filter) continue;
            if (!q.isEmpty() && !m.name.toLowerCase(Locale.ROOT).contains(q)) continue;
            shown.add(m);
        }
    }

    private void select(Page p) {
        page = p;
        if (p != Page.MOD) lastPage = p;
        scroll = scrollTarget = 0;
        if (search != null) search.setFocused(false);
        if (p != Page.MODS) buildRows();
    }

    private void buildRows() {
        rows.clear();
        var cfg = KusaiClient.config;
        var o = client.options;
        switch (page) {
            case MOD -> { if (openMod != null && openMod.settings != null) openMod.settings.run(); }
            case FPS -> {
                toggle("FPS Boost mode", "Switches everything below to the fastest setting", () -> cfg.fpsBoost, FpsBoost::setBoost);
                toggle("Unlimited FPS", "No frame cap and VSync off", FpsBoost::unlimited, FpsBoost::setUnlimited);
                optionToggle("VSync", "Caps FPS at your monitor's refresh rate", o.getEnableVsync());
                toggle("Clouds", "Off is faster", () -> o.getCloudRenderMode().getValue() != CloudRenderMode.OFF,
                        v -> o.getCloudRenderMode().setValue(v ? CloudRenderMode.FAST : CloudRenderMode.OFF));
                toggle("All particles", "Off shows only the important ones", () -> o.getParticles().getValue() == ParticlesMode.ALL,
                        v -> o.getParticles().setValue(v ? ParticlesMode.ALL : ParticlesMode.MINIMAL));
                optionToggle("Entity shadows", "Off is faster", o.getEntityShadows());
                optionToggle("Smooth lighting", "Off is faster", o.getAo());
                stepper("Render distance", "Fewer chunks = much more FPS", () -> o.getViewDistance().getValue(),
                        v -> o.getViewDistance().setValue(clamp(v, 2, 32)), " chunks");
                stepper("Simulation distance", "How far the world keeps moving", () -> o.getSimulationDistance().getValue(),
                        v -> o.getSimulationDistance().setValue(clamp(v, 5, 32)), " chunks");
            }
            case COSMETICS -> {
                toggle("Show cape", "The free cape you picked in the launcher", () -> cfg.showCape, v -> cfg.showCape = v);
                toggle("Show custom skin", "The skin you set in the launcher", () -> cfg.showCustomSkin, v -> cfg.showCustomSkin = v);
                button("Reload cosmetics", "After changing them in the launcher", "Reload", () -> Cosmetics.load(client));
            }
            case SETTINGS -> {
                toggle("KusaiClient main menu", "The Kusai title screen (off = normal Minecraft)", () -> cfg.customTitleScreen, v -> cfg.customTitleScreen = v);
                toggle("Button in pause menu", "A KusaiClient button when you press Esc", () -> cfg.pauseMenuButton, v -> cfg.pauseMenuButton = v);
                toggle("HUD background", "A dark box behind every HUD item", () -> cfg.hudBackground, v -> cfg.hudBackground = v);
                toggle("Thunder sound", "A rumble with the lightning in the menus", () -> cfg.thunderSound, v -> cfg.thunderSound = v);
                button("Edit HUD", "Drag HUD items anywhere on screen", "Open", () -> client.setScreen(new HudEditorScreen(this)));
            }
            default -> {}
        }
        for (Row r : rows) if (r.get != null) r.anim = r.get.getAsBoolean() ? 1 : 0;
    }

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    private void toggle(String name, String desc, BooleanSupplier get, Consumer<Boolean> set) {
        Row r = new Row();
        r.name = name; r.desc = desc; r.get = get; r.set = set;
        rows.add(r);
    }

    private void optionToggle(String name, String desc, SimpleOption<Boolean> opt) {
        toggle(name, desc, opt::getValue, opt::setValue);
    }

    private void stepper(String name, String desc, IntSupplier value, IntConsumer change, String unit) {
        Row r = new Row();
        r.name = name; r.desc = desc; r.value = value; r.change = change; r.unit = unit;
        rows.add(r);
    }

    private void button(String name, String desc, String label, Runnable action) {
        Row r = new Row();
        r.name = name; r.desc = desc; r.action = action; r.actionLabel = label;
        rows.add(r);
    }

    // ------------------------------------------------------------------ layout helpers

    private int listTop() { return gridTop; }
    private int listBottom() { return page == Page.MODS ? gridBottom : cy + ch; }

    private int contentHeight() {
        if (page == Page.MODS) {
            int r = (shown.size() + cols - 1) / cols;
            return r * tileH + Math.max(0, r - 1) * GAP;
        }
        return rows.size() * ROW_H + (page == Page.COSMETICS ? 50 : 0);
    }

    private int maxScroll() { return Math.max(0, contentHeight() - (listBottom() - listTop())); }

    private List<Nav> nav() {
        List<Nav> n = new ArrayList<>();
        int y = py + 44;
        n.add(new Nav(Page.MODS, Icons.GRID, "Mods", y));
        n.add(new Nav(Page.FPS, Icons.BOLT, "FPS", y + 42));
        n.add(new Nav(Page.COSMETICS, Icons.HANGER, "Cosmetics", y + 84));
        int by = py + ph - 84;
        n.add(new Nav(null, Icons.PENCIL, "Edit HUD", by));
        n.add(new Nav(Page.SETTINGS, Icons.GEAR, "Settings", by + 42));
        return n;
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private int closeX() { return cx + cw - 24; }
    private int resetX() { return closeX() - 4 - 46; }

    private int[] filterWidths() {
        Filter[] all = Filter.values();
        int[] w = new int[all.length + 1];
        int total = 4;
        for (int i = 0; i < all.length; i++) { w[i] = 13 + textRenderer.getWidth(all[i].label) + 14; total += w[i] + 2; }
        w[all.length] = total;
        return w;
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (client.world == null) super.renderBackground(ctx, mouseX, mouseY, delta); // blurred panorama
        ctx.fillGradient(0, 0, width, height, 0x90000000, 0xC0000000);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        renderBackground(ctx, mouseX, mouseY, delta);
        long now = System.currentTimeMillis();
        float pulse = 0.5f + 0.5f * (float) Math.sin(now / 650.0);
        scroll += (scrollTarget - scroll) * 0.35;

        // lightning across the whole panel every few seconds, with a rumble
        if (now >= nextStorm) {
            int sx = cx + rnd.nextInt(Math.max(1, cw));
            storm = KusaiDraw.storm(rnd, sx, py - 10, sx + rnd.nextInt(161) - 80, py + ph * 2 / 3 + rnd.nextInt(ph / 3));
            stormAt = now;
            nextStorm = now + 3500 + rnd.nextInt(5000);
            KusaiDraw.thunder(0.4f + rnd.nextFloat() * 0.6f);
        }
        float sf = storm == null ? 0 : Math.max(0, 1f - (now - stormAt) / 420f);
        // a second quick flicker, like real lightning
        if (storm != null && now - stormAt > 90 && now - stormAt < 160) sf = Math.max(sf, 0.35f);
        float open = Math.min(1f, (now - opened) / 250f);

        KusaiDraw.glow(ctx, px + pw / 2, py + ph / 2, Math.max(pw, ph) * 3 / 4, ((int) ((50 + 40 * pulse + 80 * sf) * open) << 24) | 0xFFFFFF);
        KusaiDraw.aura(ctx, px, py, pw, ph, Math.min(1f, (pulse + sf) * open));
        KusaiDraw.box(ctx, px, py, pw, ph, 0xF5070707);
        ctx.enableScissor(px + 1, py + 1, px + pw - 1, py + ph - 1);
        KusaiDraw.auraFill(ctx, px, py, pw, ph, sf);
        if (storm != null && sf > 0) {
            for (List<int[]> b : storm) {
                List<int[]> shadow = new ArrayList<>();
                for (int[] pt : b) shadow.add(new int[]{pt[0] + 3, pt[1] + 2});
                KusaiDraw.drawBolt(ctx, shadow, sf * 0.8f, true);
            }
            for (List<int[]> b : storm) KusaiDraw.drawBolt(ctx, b, sf * (b == storm.get(0) ? 0.9f : 0.55f), false);
            ctx.fill(px, py, px + pw, py + ph, ((int) (sf * 30) << 24) | 0xFFFFFF);
        }
        ctx.disableScissor();
        ctx.fill(px, py + 2, px + side, py + ph - 2, 0xB0000000);
        ctx.fill(px + side, py, px + side + 1, py + ph, 0x30FFFFFF);
        KusaiDraw.outline(ctx, px, py, pw, ph, ((int) (60 + 60 * pulse + 130 * sf) << 24) | 0xFFFFFF);

        drawSidebar(ctx, mouseX, mouseY, now);
        drawHeader(ctx, mouseX, mouseY, delta);

        ctx.enableScissor(cx - 2, listTop(), cx + cw + 2, listBottom());
        if (page == Page.MODS) drawGrid(ctx, mouseX, mouseY);
        else drawRows(ctx, mouseX, mouseY, delta);
        ctx.disableScissor();

        int max = maxScroll();
        if (max > 0) {
            int h = listBottom() - listTop();
            int barH = Math.max(14, h * h / contentHeight());
            int barY = listTop() + (int) ((h - barH) * (scroll / max));
            ctx.fill(px + pw - 5, barY, px + pw - 3, barY + barH, 0x90FFFFFF);
        }
        if (page == Page.MODS) drawFilters(ctx, mouseX, mouseY);
    }

    private void drawSidebar(DrawContext ctx, int mx, int my, long now) {
        int ky = py + 6;
        if (now >= nextBolt) {
            int bx = px + side / 2 + rnd.nextInt(21) - 10;
            bolt = KusaiDraw.bolt(rnd, bx, py + 1, bx + rnd.nextInt(17) - 8, py + 42, 4);
            boltAt = now;
            nextBolt = now + 2500 + rnd.nextInt(4000);
        }
        float flash = bolt == null ? 0 : Math.max(0, 1f - (now - boltAt) / 350f);
        if (flash > 0) {
            ctx.enableScissor(px, py, px + side, py + 44);
            KusaiDraw.drawBolt(ctx, bolt, flash, false);
            ctx.disableScissor();
        }
        int ls = 34, lx = px + (side - ls) / 2;
        KusaiDraw.glow(ctx, lx + ls / 2, ky + ls / 2, 30, ((int) (70 + 90 * flash) << 24) | 0xFFFFFF);
        KusaiDraw.logo(ctx, lx, ky, ls);

        for (Nav n : nav()) {
            boolean sel = n.page != null && (page == n.page || (page == Page.MOD && n.page == Page.MODS));
            boolean hover = in(mx, my, px + 5, n.y, side - 10, 38);
            if (sel) {
                KusaiDraw.glow(ctx, px + side / 2, n.y + 19, 30, 0x40FFFFFF);
                KusaiDraw.box(ctx, px + 5, n.y, side - 10, 38, 0x38FFFFFF);
                ctx.fill(px + 1, n.y + 8, px + 3, n.y + 30, 0xFFFFFFFF);
            }
            else if (hover) KusaiDraw.box(ctx, px + 5, n.y, side - 10, 38, 0x16FFFFFF);
            int col = sel || hover ? 0xFFFFFFFF : 0xFF9A9A9A;
            KusaiDraw.icon(ctx, n.icon, px + side / 2 - 9, n.y + 4, 18, col);
            String label = textRenderer.trimToWidth(n.label, side - 6);
            ctx.drawCenteredTextWithShadow(textRenderer, label, px + side / 2, n.y + 27, col);
            if (n.page == Page.MODS) {
                String c = String.valueOf(mods.size());
                ctx.drawText(textRenderer, c, px + side - 8 - textRenderer.getWidth(c), n.y + 2, 0xFF8A8A8A, false);
            }
        }
        ctx.fill(px + 10, py + ph - 92, px + side - 10, py + ph - 91, 0x22FFFFFF);
    }

    private void drawHeader(DrawContext ctx, int mx, int my, float delta) {
        int hy = cy, hh = HEADER_H;
        String title = switch (page) {
            case MODS -> "Mods";
            case FPS -> "FPS Boost";
            case COSMETICS -> "Cosmetics";
            case SETTINGS -> "Settings";
            case MOD -> openMod == null ? "" : openMod.name;
        };
        int barW = (page == Page.MODS ? resetX() : closeX()) - 4 - cx;
        KusaiDraw.box(ctx, cx, hy, barW, hh, 0xE0161616);
        KusaiDraw.outline(ctx, cx, hy, barW, hh, 0x22FFFFFF);
        int tx = cx + 8;
        if (page == Page.MOD) {
            boolean bh = in(mx, my, cx + 4, hy + 4, 16, 16);
            KusaiDraw.icon(ctx, Icons.BACK, cx + 6, hy + 6, 12, bh ? 0xFFFFFFFF : 0xFFAAAAAA);
            tx = cx + 24;
        }
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(tx, hy + 6);
        ctx.getMatrices().scale(1.35f, 1.35f);
        ctx.drawText(textRenderer, title, 0, 0, 0xFFFFFFFF, false);
        ctx.getMatrices().popMatrix();

        if (page == Page.MODS) {
            int sx = cx + 70;
            ctx.fill(sx - 6, hy + 5, sx - 5, hy + hh - 5, 0x30FFFFFF);
            KusaiDraw.icon(ctx, Icons.SEARCH, sx + 1, hy + 6, 12, 0xFFBBBBBB);
            search.render(ctx, mx, my, delta);
            if (search.getText().isEmpty() && !search.isFocused())
                ctx.drawText(textRenderer, "Search " + mods.size() + " mods...", sx + 16, hy + 8, 0xFF777777, false);

            boolean armed = System.currentTimeMillis() < resetArmedUntil;
            boolean rh = in(mx, my, resetX(), hy, 46, hh);
            KusaiDraw.box(ctx, resetX(), hy, 46, hh, rh || armed ? 0xF0FFFFFF : 0xE0161616);
            KusaiDraw.outline(ctx, resetX(), hy, 46, hh, 0x22FFFFFF);
            ctx.drawCenteredTextWithShadow(textRenderer, armed ? "Sure?" : "Reset", resetX() + 23, hy + 8, rh || armed ? 0xFF000000 : 0xFFFFFFFF);
        } else if (page == Page.FPS) {
            String fps = client.getCurrentFps() + " FPS";
            int fw = textRenderer.getWidth(fps) + 10;
            int fx = cx + barW - fw - 5;
            KusaiDraw.box(ctx, fx, hy + 5, fw, 14, 0xFFFFFFFF);
            ctx.drawText(textRenderer, fps, fx + 5, hy + 8, 0xFF000000, false);
        }

        boolean ch = in(mx, my, closeX(), hy, 24, hh);
        KusaiDraw.box(ctx, closeX(), hy, 24, hh, ch ? 0xF0FFFFFF : 0xE0161616);
        KusaiDraw.outline(ctx, closeX(), hy, 24, hh, 0x22FFFFFF);
        KusaiDraw.icon(ctx, Icons.CLOSE, closeX() + 6, hy + 6, 12, ch ? 0xFF000000 : 0xFFFFFFFF);
    }

    private int tileX(int i) { return cx + (i % cols) * (tileW + GAP); }
    private int tileY(int i) { return listTop() + (i / cols) * (tileH + GAP) - (int) Math.round(scroll); }

    private void drawGrid(DrawContext ctx, int mx, int my) {
        if (shown.isEmpty()) {
            ctx.drawCenteredTextWithShadow(textRenderer, "No mods found", cx + cw / 2, listTop() + 30, 0xFF888888);
            return;
        }
        boolean mouseInList = my >= listTop() && my < listBottom();
        for (int i = 0; i < shown.size(); i++) {
            Mod m = shown.get(i);
            int x = tileX(i), y = tileY(i);
            if (y + tileH < listTop() || y > listBottom()) continue;
            boolean on = m.on.getAsBoolean();
            boolean hover = mouseInList && in(mx, my, x, y, tileW, tileH);
            int strip = 16;
            KusaiDraw.box(ctx, x, y, tileW, tileH, hover ? 0xE0262626 : 0xD8141414);
            if (on) {
                ctx.enableScissor(x, y, x + tileW, y + tileH); // intersects with the list area
                KusaiDraw.glow(ctx, x + tileW / 2, y + (tileH - 16) / 2, tileW * 2 / 3, 0x38FFFFFF);
                ctx.disableScissor();
            }
            int sc = on ? 0xFFFFFFFF : hover ? 0xFF333333 : 0xFF262626;
            ctx.fill(x, y + tileH - strip, x + tileW, y + tileH - 2, sc);
            ctx.fill(x + 1, y + tileH - 2, x + tileW - 1, y + tileH - 1, sc);
            ctx.fill(x + 2, y + tileH - 1, x + tileW - 2, y + tileH, sc);
            String name = textRenderer.trimToWidth(m.name, tileW - 6);
            int nw = textRenderer.getWidth(name);
            ctx.drawText(textRenderer, name, x + (tileW - nw) / 2, y + tileH - strip + 4, on ? 0xFF000000 : 0xFFDDDDDD, false);
            KusaiDraw.outline(ctx, x, y, tileW, tileH, on ? 0x90FFFFFF : hover ? 0x40FFFFFF : 0x18FFFFFF);
            int area = tileH - strip;
            int iw = area >= 48 ? 40 : 30;
            KusaiDraw.tileIcon(ctx, m.icon, x + (tileW - iw) / 2, y + (area - iw) / 2 + 1, iw, on ? 0xFFFFFFFF : 0xFF7A7A7A);
            if (hover) {
                long now = System.currentTimeMillis();
                if (hoverMod != m || now - hoverBoltAt > 110) {
                    int bx = x + 8 + rnd.nextInt(Math.max(1, tileW - 16));
                    hoverBolt = KusaiDraw.bolt(rnd, bx, y + 2, bx + rnd.nextInt(31) - 15, y + area - 2, 3);
                    hoverBoltAt = now;
                    hoverMod = m;
                }
                KusaiDraw.drawBolt(ctx, hoverBolt, 0.45f, false);
            }
            if (m.settings != null) {
                boolean gh = mouseInList && in(mx, my, x + tileW - 16, y + 2, 15, 15);
                KusaiDraw.icon(ctx, Icons.GEAR, x + tileW - 14, y + 4, 11, gh ? 0xFFFFFFFF : 0xFF8A8A8A);
            }
        }
    }

    private void drawFilters(DrawContext ctx, int mx, int my) {
        Filter[] all = Filter.values();
        int[] w = filterWidths();
        int total = w[all.length];
        int x = cx + (cw - total) / 2, y = gridBottom + 4;
        KusaiDraw.box(ctx, x, y, total, 20, 0xF0121212);
        KusaiDraw.outline(ctx, x, y, total, 20, 0x22FFFFFF);
        int bx = x + 3;
        for (int i = 0; i < all.length; i++) {
            Filter f = all[i];
            boolean sel = f == filter, hover = in(mx, my, bx, y + 2, w[i], 16);
            if (sel) KusaiDraw.box(ctx, bx, y + 2, w[i], 16, 0xFFFFFFFF);
            else if (hover) KusaiDraw.box(ctx, bx, y + 2, w[i], 16, 0x22FFFFFF);
            int col = sel ? 0xFF000000 : 0xFFCCCCCC;
            KusaiDraw.icon(ctx, f.icon, bx + 5, y + 4, 11, col);
            ctx.drawText(textRenderer, f.label, bx + 19, y + 6, col, false);
            bx += w[i] + 2;
        }
    }

    private void drawRows(DrawContext ctx, int mx, int my, float delta) {
        int y = listTop() - (int) Math.round(scroll);
        for (Row r : rows) {
            boolean hover = in(mx, my, cx, y, cw, ROW_H - 3) && my >= listTop() && my < listBottom();
            KusaiDraw.box(ctx, cx, y, cw, ROW_H - 3, hover ? 0x1EFFFFFF : 0x0CFFFFFF);
            ctx.drawText(textRenderer, r.name, cx + 7, y + 3, 0xFFFFFFFF, false);
            ctx.drawText(textRenderer, textRenderer.trimToWidth(r.desc, cw - 100), cx + 7, y + 13, 0xFF7A7A7A, false);
            int right = cx + cw - 7;
            if (r.get != null) {
                boolean on = r.get.getAsBoolean();
                r.anim += ((on ? 1 : 0) - r.anim) * Math.min(1f, 0.4f * Math.max(1f, delta));
                KusaiDraw.toggle(ctx, right - 22, y + 6, on, r.anim);
            } else if (r.value != null) {
                String v = r.value.getAsInt() + r.unit;
                int vw = Math.max(textRenderer.getWidth(v), 30);
                int bx = right - 14 - vw - 6 - 14;
                stepButton(ctx, bx, y + 5, "-", in(mx, my, bx, y + 5, 14, 13));
                ctx.drawCenteredTextWithShadow(textRenderer, v, bx + 14 + 3 + vw / 2, y + 8, 0xFFFFFFFF);
                stepButton(ctx, right - 14, y + 5, "+", in(mx, my, right - 14, y + 5, 14, 13));
            } else if (r.action != null) {
                int bw = textRenderer.getWidth(r.actionLabel) + 14;
                boolean bh = in(mx, my, right - bw, y + 4, bw, 15);
                KusaiDraw.box(ctx, right - bw, y + 4, bw, 15, bh ? 0xFFFFFFFF : 0xFFDDDDDD);
                ctx.drawText(textRenderer, r.actionLabel, right - bw + 7, y + 8, 0xFF000000, false);
            }
            y += ROW_H;
        }
        if (page == Page.COSMETICS) {
            PlayerSkinDrawer.draw(ctx, skin(), cx + 7, y + 6, 32);
            ctx.drawText(textRenderer, client.getSession().getUsername(), cx + 46, y + 18, 0xFFFFFFFF, false);
        }
    }

    private void stepButton(DrawContext ctx, int x, int y, String s, boolean hover) {
        KusaiDraw.box(ctx, x, y, 14, 13, hover ? 0xFFFFFFFF : 0xFF2A2A2A);
        ctx.drawCenteredTextWithShadow(textRenderer, s, x + 7, y + 3, hover ? 0xFF000000 : 0xFFFFFFFF);
    }

    private SkinTextures skin() {
        if (client.player != null) return client.player.getSkin();
        var uuid = client.getSession().getUuidOrNull();
        return Cosmetics.apply(uuid == null ? DefaultSkinHelper.getSteve() : DefaultSkinHelper.getSkinTextures(uuid));
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        if (click.button() != 0) return super.mouseClicked(click, doubled);

        for (Nav n : nav()) {
            if (in(mx, my, px + 5, n.y, side - 10, 38)) {
                if (n.page == null) client.setScreen(new HudEditorScreen(this));
                else select(n.page);
                return true;
            }
        }
        if (in(mx, my, closeX(), cy, 24, HEADER_H)) { close(); return true; }
        if (page == Page.MOD && in(mx, my, cx + 4, cy + 4, 16, 16)) { select(Page.MODS); return true; }
        if (page == Page.MODS) return clickMods(click, doubled, mx, my);

        if (my >= listTop() && my < listBottom()) {
            int y = listTop() - (int) Math.round(scroll);
            for (Row r : rows) {
                if (in(mx, my, cx, y, cw, ROW_H - 3)) {
                    clickRow(r, mx);
                    return true;
                }
                y += ROW_H;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    private boolean clickMods(Click click, boolean doubled, double mx, double my) {
        if (in(mx, my, resetX(), cy, 46, HEADER_H)) {
            if (System.currentTimeMillis() < resetArmedUntil) { resetAll(); resetArmedUntil = 0; }
            else resetArmedUntil = System.currentTimeMillis() + 3000;
            return true;
        }
        if (in(mx, my, cx + 60, cy, resetX() - cx - 64, HEADER_H)) {
            setFocused(search);
            search.setFocused(true);
            return true;
        }
        search.setFocused(false);

        Filter[] all = Filter.values();
        int[] w = filterWidths();
        int bx = cx + (cw - w[all.length]) / 2 + 3;
        for (int i = 0; i < all.length; i++) {
            if (in(mx, my, bx, gridBottom + 6, w[i], 16)) {
                filter = lastFilter = all[i];
                scroll = scrollTarget = 0;
                refilter();
                return true;
            }
            bx += w[i] + 2;
        }

        if (my >= listTop() && my < listBottom()) {
            for (int i = 0; i < shown.size(); i++) {
                Mod m = shown.get(i);
                int x = tileX(i), y = tileY(i);
                if (!in(mx, my, x, y, tileW, tileH)) continue;
                if (m.settings != null && in(mx, my, x + tileW - 16, y + 2, 15, 15)) {
                    openMod = m;
                    select(Page.MOD);
                    if (page == Page.MOD && rows.isEmpty()) select(Page.MODS);
                } else {
                    m.set.accept(!m.on.getAsBoolean());
                    KusaiClient.config.save();
                }
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    private void clickRow(Row r, double mx) {
        int right = cx + cw - 7;
        if (r.get != null) {
            r.set.accept(!r.get.getAsBoolean());
        } else if (r.value != null) {
            int vw = Math.max(textRenderer.getWidth(r.value.getAsInt() + r.unit), 30);
            if (mx >= right - 14) r.change.accept(r.value.getAsInt() + 1);
            else if (mx < right - 20 - vw) r.change.accept(r.value.getAsInt() - 1);
            else return;
        } else if (r.action != null) {
            r.action.run();
        }
        KusaiClient.config.save();
        FpsBoost.save();
    }

    private void resetAll() {
        var cfg = KusaiClient.config;
        cfg.modules.clear();
        cfg.toggleSprint = false;
        cfg.zoom = true;
        cfg.zoomFactor = 4;
        cfg.zoomSmoothCamera = true;
        cfg.hudBackground = true;
        if (cfg.fullbright) { cfg.fullbright = false; KusaiClient.applyFullbright(client); }
        cfg.save();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        scrollTarget = Math.max(0, Math.min(maxScroll(), scrollTarget - verticalAmount * 24));
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (page == Page.MODS && search != null && search.isFocused()) {
            if (input.key() == GLFW.GLFW_KEY_ESCAPE) { search.setFocused(false); return true; }
            search.keyPressed(input);
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            close();
            return true;
        }
        return super.keyPressed(input);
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
