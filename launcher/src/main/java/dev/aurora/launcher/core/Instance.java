package dev.aurora.launcher.core;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/** A game profile: its own folder with mods, packs, worlds and settings for one Minecraft version. */
public class Instance {
    public String name;
    public String mcVersion;
    public String loader = "fabric";      // vanilla | fabric
    public String loaderVersion;          // null = latest stable
    public int ramMb = 0;                 // 0 = use launcher default
    public boolean performancePack = true;
    public String icon = "grass";
    /** Mods the launcher installed automatically: Modrinth slug -> file name. */
    public Map<String, String> autoMods = new LinkedHashMap<>();

    public Path dir() {
        return Dirs.instances().resolve(safeName(name));
    }

    public boolean fabric() { return "fabric".equals(loader); }

    public static String safeName(String n) {
        return n.replaceAll("[^A-Za-z0-9 ._-]", "_").trim();
    }

    @Override
    public String toString() {
        return name + "  •  " + mcVersion + (fabric() ? " Fabric" : " Vanilla");
    }
}
