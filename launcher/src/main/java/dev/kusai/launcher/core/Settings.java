package dev.kusai.launcher.core;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Everything the launcher remembers, saved to settings.json in the data folder. */
public class Settings {
    /** The Minecraft version the Kusai in-game features are built for. */
    public static final String CLIENT_MC_VERSION = "1.21.11";

    public int ramMb = 4096;
    public String javaPath = "";              // empty = automatic (Mojang's Java runtime)
    public String extraJvmArgs = "";
    public String microsoftClientId = "";     // Azure app id for Microsoft login
    public String curseforgeApiKey = "";
    public boolean closeOnLaunch = false;
    public boolean showSnapshots = false;
    public String selectedCape = "kusai";
    /** The shield style picked in Capes & Skins or the game's Wardrobe ("none" = the normal shield). */
    public String selectedShield = "none";
    public String avatarAnim = "idle";
    public boolean launcherIntro = true;     // cinematic avatar intro on the Play page        // launcher 3D avatar animation
    public String language = "en";
    public boolean thunderSound = true;      // thunder with the title lightning
    public String backgroundMode = "aura";    // aura | image | image_aura
    public String backgroundImage = "";       // picture or animated GIF for the launcher background
    public boolean backgroundMono = true;     // show your own picture/video in black and white, like the rest of KusaiClient
    public String lastAnnouncement = "";      // id of the last owner announcement already shown
    public int backgroundDim = 45;            // how much to darken the picture, 0-90 %    // built-in id, "custom:<path>", or "none"

    public List<Account> accounts = new ArrayList<>();
    public int selectedAccount = -1;
    public List<Instance> instances = new ArrayList<>();
    public String selectedInstance;

    private static final Path FILE = Dirs.ROOT.resolve("settings.json");
    private static Settings instance;

    public static synchronized Settings get() {
        if (instance == null) instance = load();
        return instance;
    }

    private static Settings load() {
        Settings s = null;
        try {
            if (Files.exists(FILE)) s = Json.GSON.fromJson(Files.readString(FILE), Settings.class);
        } catch (Exception e) {
            System.err.println("Could not read settings: " + e);
        }
        if (s == null) s = new Settings();
        if (s.instances.isEmpty()) {
            Instance def = new Instance();
            def.name = "Kusai " + CLIENT_MC_VERSION;
            def.mcVersion = CLIENT_MC_VERSION;
            def.loader = "fabric";
            s.instances.add(def);
            s.selectedInstance = def.name;
        }
        return s;
    }

    public synchronized void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Path tmp = FILE.resolveSibling("settings.json.tmp");
            Files.writeString(tmp, Json.GSON.toJson(this));
            Files.move(tmp, FILE, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            System.err.println("Could not save settings: " + e);
        }
    }

    public Account account() {
        return selectedAccount >= 0 && selectedAccount < accounts.size() ? accounts.get(selectedAccount) : null;
    }

    public Instance instance() {
        for (Instance i : instances) if (i.name.equals(selectedInstance)) return i;
        return instances.isEmpty() ? null : instances.get(0);
    }

    public Instance findInstance(String name) {
        for (Instance i : instances) if (i.name.equalsIgnoreCase(name)) return i;
        return null;
    }
}
