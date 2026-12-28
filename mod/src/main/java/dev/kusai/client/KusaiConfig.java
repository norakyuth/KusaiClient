package dev.kusai.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/** Persistent settings for the in-game client, stored in config/kusai.json. */
public class KusaiConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("kusai.json");

    public static class ModuleState {
        public boolean enabled = true;
        public int x = -1, y = -1;
        public float scale = 1.0f;
        public int color = 0xFFFFFF;
        public boolean rainbow = false;
        public boolean background = true;
        public boolean shadow = true;
        public boolean bold = false;
        public boolean brackets = false;
        public int corner = 0; // last "snap to" choice shown in the menu
    }

    /** The settings FPS Boost mode changed, so turning it off puts them back. */
    public static class SavedOptions {
        public String clouds = "FANCY", particles = "ALL";
        public boolean shadows = true, ao = true;
        public int biomeBlend = 2, simulation = 12, view = 12;
        public double entityDistance = 1.0;
    }

    public boolean fpsBoost = false;
    public SavedOptions saved;
    public boolean pauseMenuButton = true;
    public boolean customTitleScreen = true;
    /** Main menu background: "panorama" (Minecraft), "aura" (black with aura and lightning) or "custom" (your picture). */
    public String titleBackground = "aura";
    public String titleBackgroundPath = null;
    public boolean titleBackgroundMono = true;
    public boolean titleLightning = true;
    // the avatar on the main menu
    public boolean avatarShow = true;
    public boolean titleIntro = true;
    public String avatarAnimation = "idle";
    public String avatarMainHand = "diamond_sword";
    public String avatarOffHand = "";
    public String avatarArmor = "none";
    public boolean zoom = true;
    public boolean thunderSound = true;
    public boolean toggleSneak = false;
    public boolean holdPerspective = true;
    public boolean clock24h = true;
    public boolean clockSeconds = false;
    public boolean coordsDirection = true;
    public boolean fpsLabel = true;

    public Map<String, ModuleState> modules = new LinkedHashMap<>();
    public boolean toggleSprint = false;
    public boolean fullbright = false;
    public boolean zoomSmoothCamera = true;
    public float zoomFactor = 4.0f;
    public boolean hudBackground = true;
    /** Size of the HUD and Edit HUD, like a GUI scale: 0 = same as the game GUI scale. */
    public int hudScale = 2;
    public int accentColor = 0xFFFFFFFF;
    public boolean showCape = true;
    /** The cape bends and waves like cloth instead of a flat board. */
    public boolean physicsCape = true;
    public boolean showCustomSkin = true;

    public ModuleState module(String id) {
        return module(id, true);
    }

    public ModuleState module(String id, boolean defaultOn) {
        return modules.computeIfAbsent(id, k -> {
            ModuleState s = new ModuleState();
            s.enabled = defaultOn;
            return s;
        });
    }

    public static KusaiConfig load() {
        try {
            if (Files.exists(FILE)) {
                KusaiConfig c = GSON.fromJson(Files.readString(FILE), KusaiConfig.class);
                if (c != null) return c;
            }
        } catch (Exception e) {
            KusaiClient.LOG.warn("Could not read Kusai config, using defaults", e);
        }
        return new KusaiConfig();
    }

    public void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(this));
        } catch (Exception e) {
            KusaiClient.LOG.warn("Could not save Kusai config", e);
        }
    }
}
