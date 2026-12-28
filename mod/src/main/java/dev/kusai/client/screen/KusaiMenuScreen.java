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
    private enum Page { MODS, FPS, VIDEO, CONTROLS, CHAT, SOUND, COSMETICS, SETTINGS, MOD }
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
        String unit;
        Runnable action; String actionLabel;
        java.util.function.Supplier<String> choice; Runnable prev, next;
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
        try {
            initSafe();
        } catch (Throwable e) {
            fail("open this page", e);
        }
    }

    /** Something broke: log it and go back with a message, instead of crashing the whole game. */
    private void fail(String what, Throwable e) {
        KusaiClient.LOG.error("KusaiClient menu could not {} (page {})", what, page, e);
        if (page != Page.MODS) {
            // try again on the plain mods page first
            page = lastPage = Page.MODS;
            if (client != null) client.execute(() -> client.setScreen(this));
            return;
        }
        if (client != null) client.execute(() -> client.setScreen(parent));
        if (parent instanceof KusaiTitleScreen ts) ts.showError("KusaiClient menu error: " + e.getClass().getSimpleName() + ". Send latest.log to KusaiClient.");
    }

    private void initSafe() {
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
        countOptions();
        String old = search == null ? "" : search.getText();
        int sx = cx + 70;
        search = new TextFieldWidget(textRenderer, sx + 16, cy + 8, Math.max(40, resetX() - 8 - sx - 16), 12, Text.literal("Search"));
        search.setDrawsBackground(false);
        search.setMaxLength(40);
        search.setText(old);
        search.setChangedListener(s -> {
            scrollTarget = scroll = 0;
            if (page == Page.MODS) refilter();
            else if (page != Page.MOD) buildRows();
        });
        addSelectableChild(search);
        refilter();
        if (page != Page.MODS) buildRows();
    }

    private void buildMods() {
        mods.clear();
        var cfg = KusaiClient.config;
        var o = client.options;
        for (HudModule m : KusaiClient.hud.modules) {
            mods.add(new Mod(m.name, iconFor(m.id), Filter.HUD, () -> m.state().enabled, v -> m.state().enabled = v, () -> hudSettings(m)));
        }
        mods.add(new Mod("Toggle Sprint", Icons.RUN, Filter.GAMEPLAY, () -> cfg.toggleSprint, v -> cfg.toggleSprint = v, null));
        mods.add(new Mod("Toggle Sneak", "sneak", Filter.GAMEPLAY, () -> cfg.toggleSneak, v -> {
            cfg.toggleSneak = v;
            if (!v) o.sneakKey.setPressed(false);
        }, null));
        mods.add(new Mod("Hold Perspective", "perspective", Filter.GAMEPLAY, () -> cfg.holdPerspective, v -> cfg.holdPerspective = v, () -> {
            toggle("Hold Perspective", "Hold F4 to look at yourself from behind", () -> cfg.holdPerspective, v -> cfg.holdPerspective = v);
        }));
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
        mods.add(new Mod("No Hurt Cam", "hurtcam", Filter.VISUAL, () -> o.getDamageTiltStrength().getValue() == 0, v -> o.getDamageTiltStrength().setValue(v ? 0.0 : 1.0),
                () -> optPct("Hurt shake", "How much the camera shakes when you get hit", o.getDamageTiltStrength(), 0, 100, 10)));
        mods.add(vanillaTile("View Bobbing", "bobbing", Filter.VISUAL, o.getBobView()));
        mods.add(vanillaTile("VSync", "vsync", Filter.VISUAL, o.getEnableVsync()));
        mods.add(new Mod("Clouds", "clouds", Filter.VISUAL, () -> o.getCloudRenderMode().getValue() != CloudRenderMode.OFF,
                v -> o.getCloudRenderMode().setValue(v ? CloudRenderMode.FANCY : CloudRenderMode.OFF), () -> {
            optEnum("Clouds", "Off, fast or fancy", o.getCloudRenderMode());
            optInt("Cloud distance", "How far away clouds show", o.getCloudRenderDistance(), 2, 128, 2, " chunks");
        }));
        mods.add(new Mod("Particles", "particles", Filter.VISUAL, () -> o.getParticles().getValue() == ParticlesMode.ALL,
                v -> o.getParticles().setValue(v ? ParticlesMode.ALL : ParticlesMode.MINIMAL), () -> optEnum("Particles", "All, decreased or minimal", o.getParticles())));
        mods.add(vanillaTile("Entity Shadows", "shadows", Filter.VISUAL, o.getEntityShadows()));
        mods.add(vanillaTile("Smooth Lighting", "smooth", Filter.VISUAL, o.getAo()));
        mods.add(vanillaTile("Fullscreen", "fullscreen", Filter.VISUAL, o.getFullscreen()));
        mods.add(vanillaTile("Hide Lightning Flash", "flash", Filter.VISUAL, o.getHideLightningFlashes()));
        mods.add(vanillaTile("Subtitles", "subtitles", Filter.GAMEPLAY, o.getShowSubtitles()));
        mods.add(vanillaTile("Auto Jump", "autojump", Filter.GAMEPLAY, o.getAutoJump()));
        mods.add(vanillaTile("Raw Mouse Input", "rawmouse", Filter.GAMEPLAY, o.getRawMouseInput()));
        mods.add(new Mod("Cape", Icons.CAPE, Filter.VISUAL, () -> cfg.showCape, v -> cfg.showCape = v, () -> select(Page.COSMETICS)));
        mods.add(new Mod("Custom Skin", Icons.SKIN, Filter.VISUAL, () -> cfg.showCustomSkin, v -> cfg.showCustomSkin = v, () -> select(Page.COSMETICS)));
    }

    private Mod vanillaTile(String name, String icon, Filter f, SimpleOption<Boolean> opt) {
        return new Mod(name, icon, f, opt::getValue, opt::setValue, null);
    }

    private static final String[] COLOR_NAMES = {"White", "Light Grey", "Grey", "Red", "Orange", "Gold", "Yellow", "Lime", "Green", "Aqua", "Blue", "Purple", "Pink", "Rainbow"};
    private static final int[] COLORS = {0xFFFFFF, 0xCCCCCC, 0x888888, 0xFF5555, 0xFF9933, 0xFFAA00, 0xFFFF55, 0x88FF55, 0x55CC55, 0x55FFFF, 0x5599FF, 0xAA66FF, 0xFF77CC, -1};
    private static final String[] CORNERS = {"Top left", "Top right", "Bottom left", "Bottom right", "Top middle"};

    /** The settings every HUD mod has, plus a few of its own. */
    private void hudSettings(HudModule m) {
        var cfg = KusaiClient.config;
        var st = m.state();
        toggle("Show on screen", "Turn " + m.name + " on or off", () -> st.enabled, v -> st.enabled = v);
        stepper("Size", "Make it bigger or smaller", () -> Math.round(st.scale * 100), v -> st.scale = clamp(v, 50, 300) / 100f, "%", 10);
        choice("Text colour", "Pick a colour, or a moving rainbow", () -> COLOR_NAMES[colorIndex(st)], () -> setColor(st, colorIndex(st) - 1), () -> setColor(st, colorIndex(st) + 1));
        toggle("Background", "A dark box behind it", () -> st.background, v -> st.background = v);
        toggle("Text shadow", "A soft shadow under the text", () -> st.shadow, v -> st.shadow = v);
        toggle("Bold text", "Thicker letters", () -> st.bold, v -> st.bold = v);
        toggle("Brackets", "Show it as [ text ]", () -> st.brackets, v -> st.brackets = v);
        choice("Snap to", "Move it to a corner of the screen", () -> CORNERS[Math.floorMod(st.corner, CORNERS.length)],
                () -> m.snap(Math.floorMod(st.corner - 1, CORNERS.length)), () -> m.snap(Math.floorMod(st.corner + 1, CORNERS.length)));
        switch (m.id) {
            case "fps" -> toggle("Show \"FPS\" word", "120 FPS or just 120", () -> cfg.fpsLabel, v -> cfg.fpsLabel = v);
            case "clock" -> {
                toggle("24-hour clock", "Off shows 3:45 PM", () -> cfg.clock24h, v -> cfg.clock24h = v);
                toggle("Show seconds", "Add the seconds", () -> cfg.clockSeconds, v -> cfg.clockSeconds = v);
            }
            case "coords" -> toggle("Show direction", "North, south, east or west", () -> cfg.coordsDirection, v -> cfg.coordsDirection = v);
            default -> {}
        }
        button("Move it", "Drag HUD items anywhere", "Edit HUD", () -> client.setScreen(new HudEditorScreen(this)));
        button("Reset", "Size, colour, style and position back to normal", "Reset", () -> {
            st.scale = 1; st.color = 0xFFFFFF; st.rainbow = false; st.background = true; st.shadow = true;
            st.bold = false; st.brackets = false; st.x = -1; st.y = -1;
        });
    }

    private static int colorIndex(dev.kusai.client.KusaiConfig.ModuleState st) {
        if (st.rainbow) return COLORS.length - 1;
        for (int i = 0; i < COLORS.length - 1; i++) if (COLORS[i] == st.color) return i;
        return 0;
    }

    private static void setColor(dev.kusai.client.KusaiConfig.ModuleState st, int i) {
        i = Math.floorMod(i, COLORS.length);
        st.rainbow = COLORS[i] == -1;
        if (!st.rainbow) st.color = COLORS[i];
    }

    private static String iconFor(String id) {
        return switch (id) {
            case "potions" -> Icons.POTION;
            default -> id; // the tile picture has the same name as the mod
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

    private boolean counting;

    private void select(Page p) {
        if (counting) return;
        page = p;
        if (p != Page.MOD) lastPage = p;
        scroll = scrollTarget = 0;
        if (search != null) { search.setFocused(false); search.setText(""); }
        if (p != Page.MODS) buildRows();
    }

    private void buildRows() {
        rows.clear();
        addRows(page);
        String q = search == null ? "" : search.getText().trim().toLowerCase(Locale.ROOT);
        if (!q.isEmpty()) rows.removeIf(r -> !(r.name + " " + r.desc).toLowerCase(Locale.ROOT).contains(q));
        for (Row r : rows) if (r.get != null) r.anim = r.get.getAsBoolean() ? 1 : 0;
    }

    /** How many options the menu has in all, for the search hint. */
    private int optionCount;

    private void countOptions() {
        int n = 0;
        for (Page p : Page.values()) {
            if (p == Page.MODS || p == Page.MOD) continue;
            rows.clear();
            addRows(p);
            n += rows.size();
        }
        Mod keep = openMod;
        counting = true;
        for (Mod m : mods) {
            n++; // the tile's own switch
            if (m.settings == null) continue;
            rows.clear();
            Page before = page;
            openMod = m;
            m.settings.run();
            page = before;
            n += rows.size();
        }
        openMod = keep;
        counting = false;
        rows.clear();
        optionCount = n;
        org.slf4j.LoggerFactory.getLogger("KusaiClient").info("KusaiClient menu has {} options", n);
    }

    private void addRows(Page which) {
        var cfg = KusaiClient.config;
        var o = client.options;
        switch (which) {
            case MOD -> { if (openMod != null && openMod.settings != null) openMod.settings.run(); }
            case FPS -> {
                toggle("FPS Boost mode", "Switches everything below to the fastest setting", () -> cfg.fpsBoost, FpsBoost::setBoost);
                toggle("Unlimited FPS", "No frame cap and VSync off", FpsBoost::unlimited, FpsBoost::setUnlimited);
                optionToggle("VSync", "Caps FPS at your monitor's refresh rate", o.getEnableVsync());
                optInt("Max FPS", "260 means unlimited", o.getMaxFps(), 10, 260, 10, " fps");
                optEnum("FPS when not focused", "Lower FPS when the game is in the background", o.getInactivityFpsLimit());
                toggle("Clouds", "Off is faster", () -> o.getCloudRenderMode().getValue() != CloudRenderMode.OFF,
                        v -> o.getCloudRenderMode().setValue(v ? CloudRenderMode.FAST : CloudRenderMode.OFF));
                toggle("All particles", "Off shows only the important ones", () -> o.getParticles().getValue() == ParticlesMode.ALL,
                        v -> o.getParticles().setValue(v ? ParticlesMode.ALL : ParticlesMode.MINIMAL));
                optionToggle("Entity shadows", "Off is faster", o.getEntityShadows());
                optionToggle("Smooth lighting", "Off is faster", o.getAo());
                optInt("Render distance", "Fewer chunks = much more FPS", o.getViewDistance(), 2, 32, 1, " chunks");
                optInt("Simulation distance", "How far the world keeps moving", o.getSimulationDistance(), 5, 32, 1, " chunks");
                optInt("Biome blend", "0 is fastest", o.getBiomeBlendRadius(), 0, 7, 1, "");
                optEnum("Chunk updates", "How chunks are rebuilt", o.getChunkBuilderMode());
            }
            case VIDEO -> {
                optInt("Render distance", "How far you can see", o.getViewDistance(), 2, 32, 1, " chunks");
                optInt("Simulation distance", "How far the world keeps moving", o.getSimulationDistance(), 5, 32, 1, " chunks");
                optScaled("Entity distance", "How far mobs and players show", o.getEntityDistanceScaling(), 0.5, 5.0, 0.25, 100, "%");
                optInt("Max FPS", "260 means unlimited", o.getMaxFps(), 10, 260, 10, " fps");
                optionToggle("VSync", "Matches your monitor, stops tearing", o.getEnableVsync());
                optionToggle("Fullscreen", "Fill the whole screen", o.getFullscreen());
                optInt("GUI scale", "0 = auto", o.getGuiScale(), 0, 6, 1, "");
                optPct("Brightness", "Moody to bright", o.getGamma(), 0, 100, 5);
                optInt("Field of view", "70 is normal", o.getFov(), 30, 110, 1, "");
                optPct("FOV effects", "Zoom when sprinting or flying", o.getFovEffectScale(), 0, 100, 10);
                optPct("Distortion effects", "Nausea and portal wobble", o.getDistortionEffectScale(), 0, 100, 10);
                optPct("Darkness effect", "How dark the Warden's darkness is", o.getDarknessEffectScale(), 0, 100, 10);
                optPct("Hurt shake", "Camera shake when you get hit", o.getDamageTiltStrength(), 0, 100, 10);
                optionToggle("View bobbing", "The screen moves as you walk", o.getBobView());
                optEnum("Clouds", "Off, fast or fancy", o.getCloudRenderMode());
                optInt("Cloud distance", "How far away clouds show", o.getCloudRenderDistance(), 2, 128, 2, " chunks");
                optInt("Weather distance", "How far rain and snow show", o.getWeatherRadius(), 3, 10, 1, "");
                optEnum("Particles", "All, decreased or minimal", o.getParticles());
                optionToggle("Entity shadows", "Shadows under mobs", o.getEntityShadows());
                optionToggle("Smooth lighting", "Soft light and shadows", o.getAo());
                optionToggle("Cutout leaves", "See-through leaves", o.getCutoutLeaves());
                optionToggle("Improved transparency", "Better glass and water", o.getImprovedTransparency());
                optionToggle("Vignette", "Dark screen edges", o.getVignette());
                optScaled("Chunk fade", "How long new chunks fade in", o.getChunkFade(), 0, 2, 0.25, 1, " s");
                optEnum("Chunk updates", "How chunks are rebuilt", o.getChunkBuilderMode());
                optInt("Mipmap levels", "Smoother far textures", o.getMipmapLevels(), 0, 4, 1, "");
                optInt("Anisotropic filtering", "Sharper textures at angles", o.getMaxAnisotropy(), 1, 3, 1, "");
                optEnum("Texture filtering", "How textures are smoothed", o.getTextureFiltering());
                optInt("Biome blend", "Smooth colour between biomes", o.getBiomeBlendRadius(), 0, 7, 1, "");
                optPct("Enchant glint speed", "How fast enchanted items shine", o.getGlintSpeed(), 0, 100, 10);
                optPct("Enchant glint strength", "How bright the shine is", o.getGlintStrength(), 0, 100, 10);
                optEnum("Attack indicator", "Where the attack timer shows", o.getAttackIndicator());
                optInt("Menu blur", "Blur behind menus", o.getMenuBackgroundBlurriness(), 0, 10, 1, "");
                optPct("Panorama speed", "Title screen spin speed", o.getPanoramaSpeed(), 0, 100, 10);
                optionToggle("Hide lightning flashes", "No sky flash from lightning", o.getHideLightningFlashes());
                optionToggle("High contrast", "Easier to read menus", o.getHighContrast());
                optionToggle("High contrast block outline", "Clearer block outline", o.getHighContrastBlockOutline());
                optionToggle("Black and white logo", "Monochrome Mojang logo", o.getMonochromeLogo());
                optionToggle("Hide splash texts", "No yellow title-screen jokes", o.getHideSplashTexts());
                optionToggle("Autosave indicator", "Show when the world saves", o.getShowAutosaveIndicator());
            }
            case CONTROLS -> {
                optPct("Mouse sensitivity", "How fast you look around", o.getMouseSensitivity(), 0, 100, 2);
                optionToggle("Raw mouse input", "Best for aiming", o.getRawMouseInput());
                optionToggle("Invert mouse X", "Swap left and right", o.getInvertMouseX());
                optionToggle("Invert mouse Y", "Swap up and down", o.getInvertMouseY());
                optionToggle("Discrete scrolling", "One slot per scroll", o.getDiscreteMouseScroll());
                optionToggle("Allow cursor changes", "Different cursor shapes", o.getAllowCursorChanges());
                optionToggle("Touchscreen mode", "For touch screens", o.getTouchscreen());
                optionToggle("Auto jump", "Jump up blocks by walking", o.getAutoJump());
                optionToggle("Sneak: toggle", "Press once instead of holding", o.getSneakToggled());
                optionToggle("Sprint: toggle", "Press once instead of holding", o.getSprintToggled());
                optionToggle("Attack: toggle", "Keep attacking without holding", o.getAttackToggled());
                optionToggle("Use: toggle", "Keep using without holding", o.getUseToggled());
                optInt("Double-tap sprint time", "Time to double-tap W", o.getSprintWindow(), 0, 10, 1, "");
                optEnum("Main hand", "Left or right handed", o.getMainArm());
                optionToggle("Rotate with minecarts", "Turn when the cart turns", o.getRotateWithMinecart());
                optionToggle("Operator items tab", "Command blocks in creative", o.getOperatorItemsTab());
                optionToggle("Command suggestions", "Suggestions while typing commands", o.getAutoSuggestions());
                toggle("Toggle Sprint (Kusai)", "Always sprint walking forward (V)", () -> cfg.toggleSprint, v -> cfg.toggleSprint = v);
                toggle("Toggle Sneak (Kusai)", "Sneak until you switch it off", () -> cfg.toggleSneak, v -> cfg.toggleSneak = v);
                toggle("Hold Perspective (Kusai)", "Hold F4 to see yourself", () -> cfg.holdPerspective, v -> cfg.holdPerspective = v);
                button("All key bindings", "Change any key", "Open", () -> client.setScreen(new net.minecraft.client.gui.screen.option.KeybindsScreen(this, o)));
            }
            case CHAT -> {
                optEnum("Chat", "Shown, commands only or hidden", o.getChatVisibility());
                optionToggle("Colours", "Coloured chat", o.getChatColors());
                optionToggle("Web links", "Clickable links", o.getChatLinks());
                optionToggle("Ask before opening links", "A warning before a link opens", o.getChatLinksPrompt());
                optPct("Text opacity", "How see-through the text is", o.getChatOpacity(), 10, 100, 5);
                optPct("Background opacity", "How dark the box is", o.getTextBackgroundOpacity(), 0, 100, 5);
                optPct("Text size", "Bigger or smaller chat", o.getChatScale(), 0, 100, 5);
                optPct("Line spacing", "Space between lines", o.getChatLineSpacing(), 0, 100, 5);
                optPct("Width", "How wide the chat is", o.getChatWidth(), 0, 100, 5);
                optPct("Height (open)", "Lines when chat is open", o.getChatHeightFocused(), 0, 100, 5);
                optPct("Height (closed)", "Lines while playing", o.getChatHeightUnfocused(), 0, 100, 5);
                optScaled("Message delay", "Wait between messages", o.getChatDelay(), 0, 6, 0.5, 1, " s");
                optScaled("Notification time", "How long pop-ups stay", o.getNotificationDisplayTime(), 0.5, 10, 0.5, 1, "x");
                optionToggle("Hide matched names", "Hide names some servers add", o.getHideMatchedNames());
                optionToggle("Only secure chat", "Only signed messages", o.getOnlyShowSecureChat());
                optionToggle("Chat drafts", "Keep unsent messages", o.getChatDrafts());
                optionToggle("Background on chat only", "Dark box behind chat only", o.getBackgroundForChatOnly());
                optionToggle("Unicode font", "Use the smooth font", o.getForceUnicodeFont());
            }
            case SOUND -> {
                for (net.minecraft.sound.SoundCategory c : net.minecraft.sound.SoundCategory.values()) {
                    String n = c.getName();
                    optPct(nice(n) + " volume", "Volume for " + nice(n).toLowerCase(Locale.ROOT), o.getSoundVolumeOption(c), 0, 100, 5);
                }
                optionToggle("Subtitles", "Words for sounds", o.getShowSubtitles());
                optionToggle("Directional audio", "3D sound", o.getDirectionalAudio());
                optEnum("Music frequency", "How often music plays", o.getMusicFrequency());
                optEnum("Now playing pop-up", "Show the song name", o.getMusicToast());
                toggle("Thunder in KusaiClient menus", "A rumble with the menu lightning", () -> cfg.thunderSound, v -> cfg.thunderSound = v);
            }
            case COSMETICS -> {
                choice("Cape", "The cape you wear", KusaiMenuScreen::capeName,
                        () -> stepCape(-1), () -> stepCape(1));
                button("All capes", "See every cape on your avatar and pick one", "Choose…",
                        () -> client.setScreen(new WardrobeScreen(this, WardrobeScreen.Tab.CAPE)));
                choice("Shield", "The style on your shield", KusaiMenuScreen::shieldName,
                        () -> stepShield(-1), () -> stepShield(1));
                button("All shields", "See every shield on your avatar and pick one", "Choose…",
                        () -> client.setScreen(new WardrobeScreen(this, WardrobeScreen.Tab.SHIELD)));
                toggle("Show cape", "The free cape you picked in the launcher", () -> cfg.showCape, v -> cfg.showCape = v);
                toggle("Physics cape", "Capes bend and wave like real cloth", () -> cfg.physicsCape, v -> cfg.physicsCape = v);
                toggle("Show custom skin", "The skin you set in the launcher", () -> cfg.showCustomSkin, v -> cfg.showCustomSkin = v);
                button("Reload cosmetics", "After changing them in the launcher", "Reload", () -> Cosmetics.load(client));
                button("Avatar", "Animation, tools, armour, cape, shield", "Customise", () -> client.setScreen(new WardrobeScreen(this)));
            }
            case SETTINGS -> {
                toggle("KusaiClient main menu", "The Kusai title screen (off = normal Minecraft)", () -> cfg.customTitleScreen, v -> cfg.customTitleScreen = v);
                choice("Main menu background", "Minecraft world, aura with lightning, or your picture",
                        () -> switch (cfg.titleBackground) { case "panorama" -> "Minecraft world"; case "custom" -> "My picture"; default -> "Aura & lightning"; },
                        () -> cfg.titleBackground = nextBg(cfg.titleBackground, -1), () -> cfg.titleBackground = nextBg(cfg.titleBackground, 1));
                button("Main menu picture", "Pick a PNG or JPG from your computer", "Choose…", TitleBackground::choose);
                toggle("Black & white picture", "Keeps your picture in KusaiClient's two colours", () -> cfg.titleBackgroundMono, v -> cfg.titleBackgroundMono = v);
                toggle("Lightning on the main menu", "Storm bolts over the logo", () -> cfg.titleLightning, v -> cfg.titleLightning = v);
                toggle("Avatar on the main menu", "Your animated player next to the buttons", () -> cfg.avatarShow, v -> cfg.avatarShow = v);
                button("Avatar", "Animation, tools, armour, cape, shield", "Customise", () -> client.setScreen(new WardrobeScreen(this)));
                toggle("Button in pause menu", "A KusaiClient button when you press Esc", () -> cfg.pauseMenuButton, v -> cfg.pauseMenuButton = v);
                toggle("HUD background", "A dark box behind every HUD item", () -> cfg.hudBackground, v -> cfg.hudBackground = v);
                choice("HUD scale", "Size of the HUD and Edit HUD, separate from GUI scale", () -> cfg.hudScale <= 0 ? "Same as GUI" : cfg.hudScale + "x",
                        () -> { cfg.hudScale = Math.floorMod(cfg.hudScale - 1, 5); cfg.save(); }, () -> { cfg.hudScale = (cfg.hudScale + 1) % 5; cfg.save(); });
                toggle("Thunder sound", "A rumble with the lightning in the menus", () -> cfg.thunderSound, v -> cfg.thunderSound = v);
                button("Edit HUD", "Drag HUD items anywhere on screen", "Open", () -> client.setScreen(new HudEditorScreen(this)));
                button("Minecraft options", "The normal Minecraft settings", "Open", () -> client.setScreen(new net.minecraft.client.gui.screen.option.OptionsScreen(this, o)));
            }
            default -> {}
        }
    }

    private static String nextBg(String cur, int dir) {
        String[] all = {"aura", "panorama", "custom"};
        int i = java.util.Arrays.asList(all).indexOf(cur);
        String n = all[Math.floorMod((i < 0 ? 0 : i) + dir, all.length)];
        String pic = KusaiClient.config.titleBackgroundPath;
        if (n.equals("custom") && (pic == null || pic.isBlank())) n = all[Math.floorMod((i < 0 ? 0 : i) + dir * 2, all.length)];
        return n;
    }

    private static String nice(String id) {
        StringBuilder b = new StringBuilder();
        for (String w : id.split("[_ ]")) {
            if (w.isEmpty()) continue;
            if (b.length() > 0) b.append(' ');
            b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return b.toString();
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
        stepper(name, desc, value, change, unit, 1);
    }

    /** A - value + row; each click moves by {@code step}. */
    private void stepper(String name, String desc, IntSupplier value, IntConsumer change, String unit, int step) {
        Row r = new Row();
        r.name = name; r.desc = desc; r.unit = unit;
        r.choice = () -> value.getAsInt() + unit;
        r.prev = () -> change.accept(value.getAsInt() - step);
        r.next = () -> change.accept(value.getAsInt() + step);
        rows.add(r);
    }

    // ---------- cape and shield pickers (Cosmetics page) ----------
    private static String trim(String n) { return n.length() > 18 ? n.substring(0, 17) + "…" : n; }

    private static String capeName() {
        String id = Cosmetics.currentId();
        for (var e : Cosmetics.wardrobe()) if (e.id().equals(id)) return trim(e.name());
        return "No cape";
    }

    private static void stepCape(int d) {
        var list = Cosmetics.wardrobe();
        if (list.isEmpty()) return;
        String id = Cosmetics.currentId();
        int at = -1;                                   // -1 = no cape
        for (int i = 0; i < list.size(); i++) if (list.get(i).id().equals(id)) at = i;
        int next = Math.floorMod(at + 1 + d, list.size() + 1) - 1;
        Cosmetics.wear(next < 0 ? null : list.get(next));
    }

    private static String shieldName() {
        String id = dev.kusai.client.cosmetics.Shields.currentId();
        for (var e : dev.kusai.client.cosmetics.Shields.list()) if (e.id().equals(id)) return trim(e.name());
        return dev.kusai.client.cosmetics.Shields.list().isEmpty() ? "None yet" : "Normal shield";
    }

    private static void stepShield(int d) {
        var list = dev.kusai.client.cosmetics.Shields.list();
        if (list.isEmpty()) return;
        String id = dev.kusai.client.cosmetics.Shields.currentId();
        int at = -1;                                   // -1 = the normal shield
        for (int i = 0; i < list.size(); i++) if (list.get(i).id().equals(id)) at = i;
        int next = Math.floorMod(at + 1 + d, list.size() + 1) - 1;
        dev.kusai.client.cosmetics.Shields.wear(next < 0 ? null : list.get(next));
    }

    private void choice(String name, String desc, java.util.function.Supplier<String> value, Runnable prev, Runnable next) {
        Row r = new Row();
        r.name = name; r.desc = desc; r.choice = value; r.prev = prev; r.next = next;
        rows.add(r);
    }

    /** A Minecraft whole-number option. */
    private void optInt(String name, String desc, SimpleOption<Integer> opt, int min, int max, int step, String unit) {
        stepper(name, desc, opt::getValue, v -> safeSet(opt, clamp(v, min, max)), unit, step);
    }

    /** A Minecraft 0..1 option shown as a percentage. */
    private void optPct(String name, String desc, SimpleOption<Double> opt, int min, int max, int step) {
        stepper(name, desc, () -> (int) Math.round(opt.getValue() * 100), v -> safeSet(opt, clamp(v, min, max) / 100.0), "%", step);
    }

    /** A Minecraft decimal option with its own range, shown times {@code show}. */
    private void optScaled(String name, String desc, SimpleOption<Double> opt, double min, double max, double step, int show, String unit) {
        Row r = new Row();
        r.name = name; r.desc = desc;
        r.choice = () -> show == 1 ? String.format(Locale.ROOT, "%.2f", opt.getValue()).replaceAll("0+$", "").replaceAll("\\.$", "") + unit
                : Math.round(opt.getValue() * show) + unit;
        r.prev = () -> safeSet(opt, Math.max(min, Math.round((opt.getValue() - step) / step) * step));
        r.next = () -> safeSet(opt, Math.min(max, Math.round((opt.getValue() + step) / step) * step));
        rows.add(r);
    }

    /** A Minecraft option with a few named choices. */
    private <E extends Enum<E>> void optEnum(String name, String desc, SimpleOption<E> opt) {
        Row r = new Row();
        r.name = name; r.desc = desc;
        r.choice = () -> {
            E v = opt.getValue();
            return nice(v.name().toLowerCase(Locale.ROOT));
        };
        r.prev = () -> cycle(opt, -1);
        r.next = () -> cycle(opt, 1);
        rows.add(r);
    }

    private static <E extends Enum<E>> void cycle(SimpleOption<E> opt, int dir) {
        E[] all = opt.getValue().getDeclaringClass().getEnumConstants();
        int i = opt.getValue().ordinal();
        for (int k = 0; k < all.length; k++) {
            i = Math.floorMod(i + dir, all.length);
            E before = opt.getValue();
            safeSet(opt, all[i]);
            if (opt.getValue() != before) return;
        }
    }

    private static <T> void safeSet(SimpleOption<T> opt, T value) {
        try { opt.setValue(value); } catch (Exception ignored) {}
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
        int y = py + 46, st = navH() + 2;
        n.add(new Nav(Page.MODS, Icons.GRID, "Mods", y));
        n.add(new Nav(Page.FPS, Icons.BOLT, "FPS", y += st));
        n.add(new Nav(Page.VIDEO, "video", "Video", y += st));
        n.add(new Nav(Page.CONTROLS, "controls", "Controls", y += st));
        n.add(new Nav(Page.CHAT, "chat", "Chat", y += st));
        n.add(new Nav(Page.SOUND, "sound", "Sound", y += st));
        n.add(new Nav(Page.COSMETICS, Icons.HANGER, "Cosmetics", y += st));
        n.add(new Nav(Page.SETTINGS, Icons.GEAR, "Settings", py + ph - navH() - 6));
        return n;
    }

    /** Height of one sidebar item, smaller on small screens so all eight always fit (short items put the icon beside the label). */
    private int navH() { return Math.max(12, Math.min(36, (ph - 70) / 8)); }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private int closeX() { return cx + cw - 24; }
    private int editX() { return resetX() - 4 - 24; }
    private int barRight() { return (page == Page.MODS ? editX() : closeX()) - 4; }
    private int searchX(String title) { return cx + 8 + Math.round(textRenderer.getWidth(title) * 1.35f) + 14; }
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
        try {
            renderSafe(ctx, mouseX, mouseY, delta);
        } catch (Throwable e) {
            fail("draw this page", e);
        }
    }

    private void renderSafe(DrawContext ctx, int mouseX, int mouseY, float delta) {
        // (the background is already drawn by Minecraft before render(); drawing it again blurs twice and crashes)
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
            int nh = navH();
            boolean hover = in(mx, my, px + 5, n.y, side - 10, nh);
            if (sel) {
                KusaiDraw.glow(ctx, px + side / 2, n.y + navH() / 2, 28, 0x40FFFFFF);
                KusaiDraw.box(ctx, px + 5, n.y, side - 10, nh, 0x38FFFFFF);
                ctx.fill(px + 1, n.y + 5, px + 3, n.y + navH() - 5, 0xFFFFFFFF);
            }
            else if (hover) KusaiDraw.box(ctx, px + 5, n.y, side - 10, nh, 0x16FFFFFF);
            int col = sel || hover ? 0xFFFFFFFF : 0xFF9A9A9A;
            if (nh >= 22) {
                int is = nh >= 30 ? 14 : 11;
                KusaiDraw.icon(ctx, n.icon, px + side / 2 - is / 2, n.y + 3, is, col);
                String label = textRenderer.trimToWidth(n.label, side - 6);
                ctx.drawCenteredTextWithShadow(textRenderer, label, px + side / 2, n.y + nh - 10, col);
            } else {                       // short item: icon beside the label, on one line
                int is = 9, tw = textRenderer.getWidth(n.label);
                boolean withIcon = is + 3 + tw <= side - 12;      // no room: the whole word matters more than the icon
                String label = textRenderer.trimToWidth(n.label, side - 8);
                int w = (withIcon ? is + 3 : 0) + textRenderer.getWidth(label), x = px + side / 2 - w / 2;
                if (withIcon) KusaiDraw.icon(ctx, n.icon, x, n.y + (nh - is) / 2, is, col);
                ctx.drawTextWithShadow(textRenderer, label, x + (withIcon ? is + 3 : 0), n.y + (nh - 8) / 2 + 1, col);
            }
            if (n.page == Page.MODS && nh >= 22) {
                String c = String.valueOf(mods.size());
                ctx.drawText(textRenderer, c, px + side - 8 - textRenderer.getWidth(c), n.y + 2, 0xFF8A8A8A, false);
            }
        }
        ctx.fill(px + 10, py + ph - navH() - 10, px + side - 10, py + ph - navH() - 9, 0x22FFFFFF);
    }

    private void drawHeader(DrawContext ctx, int mx, int my, float delta) {
        int hy = cy, hh = HEADER_H;
        String title = switch (page) {
            case MODS -> "Mods";
            case FPS -> "FPS Boost  " + client.getCurrentFps();
            case VIDEO -> "Video";
            case CONTROLS -> "Controls";
            case CHAT -> "Chat";
            case SOUND -> "Sound";
            case COSMETICS -> "Cosmetics";
            case SETTINGS -> "Settings";
            case MOD -> openMod == null ? "" : openMod.name;
        };
        int barW = barRight() - cx;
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

        if (page != Page.MOD) {
            int sx = searchX(title);
            ctx.fill(sx - 6, hy + 5, sx - 5, hy + hh - 5, 0x30FFFFFF);
            KusaiDraw.icon(ctx, Icons.SEARCH, sx + 1, hy + 6, 12, 0xFFBBBBBB);
            search.setX(sx + 16);
            search.setWidth(Math.max(30, barRight() - 6 - sx - 16));
            search.render(ctx, mx, my, delta);
            if (search.getText().isEmpty() && !search.isFocused()) {
                String hint = page == Page.MODS ? "Search " + mods.size() + " mods and " + optionCount + " options..." : "Search this page...";
                ctx.drawText(textRenderer, textRenderer.trimToWidth(hint, barRight() - sx - 22), sx + 16, hy + 8, 0xFF777777, false);
            }
        }
        if (page == Page.MODS) {
            boolean eh = in(mx, my, editX(), hy, 24, hh);
            KusaiDraw.box(ctx, editX(), hy, 24, hh, eh ? 0xF0FFFFFF : 0xE0161616);
            KusaiDraw.outline(ctx, editX(), hy, 24, hh, 0x22FFFFFF);
            KusaiDraw.icon(ctx, Icons.PENCIL, editX() + 6, hy + 6, 12, eh ? 0xFF000000 : 0xFFFFFFFF);

            boolean armed = System.currentTimeMillis() < resetArmedUntil;
            boolean rh = in(mx, my, resetX(), hy, 46, hh);
            KusaiDraw.box(ctx, resetX(), hy, 46, hh, rh || armed ? 0xF0FFFFFF : 0xE0161616);
            KusaiDraw.outline(ctx, resetX(), hy, 46, hh, 0x22FFFFFF);
            ctx.drawCenteredTextWithShadow(textRenderer, armed ? "Sure?" : "Reset", resetX() + 23, hy + 8, rh || armed ? 0xFF000000 : 0xFFFFFFFF);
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
            } else if (r.choice != null) {
                String v = r.choice.get();
                int vw = Math.max(textRenderer.getWidth(v), 30);
                int bx = right - 14 - vw - 6 - 14;
                stepButton(ctx, bx, y + 5, "<", in(mx, my, bx, y + 5, 14, 13));
                ctx.drawCenteredTextWithShadow(textRenderer, v, bx + 14 + 3 + vw / 2, y + 8, 0xFFFFFFFF);
                stepButton(ctx, right - 14, y + 5, ">", in(mx, my, right - 14, y + 5, 14, 13));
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
        try {
            return clickedSafe(click, doubled);
        } catch (Throwable e) {
            KusaiClient.LOG.error("KusaiClient menu click failed", e);
            return true;
        }
    }

    private boolean clickedSafe(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        if (click.button() != 0) return super.mouseClicked(click, doubled);

        for (Nav n : nav()) {
            if (in(mx, my, px + 5, n.y, side - 10, navH())) {
                if (n.page == null) client.setScreen(new HudEditorScreen(this));
                else select(n.page);
                return true;
            }
        }
        if (in(mx, my, closeX(), cy, 24, HEADER_H)) { close(); return true; }
        if (page != Page.MOD && in(mx, my, cx + 40, cy, barRight() - cx - 40, HEADER_H)) {
            setFocused(search);
            search.setFocused(true);
            return true;
        }
        if (search != null) search.setFocused(false);
        if (page == Page.MODS && in(mx, my, editX(), cy, 24, HEADER_H)) { client.setScreen(new HudEditorScreen(this)); return true; }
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
        } else if (r.choice != null) {
            int vw = Math.max(textRenderer.getWidth(r.choice.get()), 30);
            if (mx >= right - 14) r.next.run();
            else if (mx < right - 20 - vw) r.prev.run();
            else r.next.run();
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
        cfg.hudScale = 2;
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
        if (page != Page.MOD && search != null && search.isFocused()) {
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
