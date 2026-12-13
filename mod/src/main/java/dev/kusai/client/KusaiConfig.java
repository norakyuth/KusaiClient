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
    }

    public Map<String, ModuleState> modules = new LinkedHashMap<>();
    public boolean toggleSprint = false;
    public boolean fullbright = false;
    public boolean zoomSmoothCamera = true;
    public float zoomFactor = 4.0f;
    public boolean hudBackground = true;
    public int accentColor = 0xFF7C5CFF;
    public boolean showCape = true;
    public boolean showCustomSkin = true;

    public ModuleState module(String id) {
        return modules.computeIfAbsent(id, k -> new ModuleState());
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
