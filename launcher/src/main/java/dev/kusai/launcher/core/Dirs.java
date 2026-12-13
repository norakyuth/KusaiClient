package dev.kusai.launcher.core;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/** Where the launcher keeps everything. */
public final class Dirs {
    private Dirs() {}

    public static final Path ROOT = resolveRoot();

    private static Path resolveRoot() {
        String override = System.getProperty("kusai.home");
        if (override != null) return Paths.get(override);
        String home = System.getProperty("user.home");
        if (OS.windows()) {
            String appData = System.getenv("APPDATA");
            return Paths.get(appData != null ? appData : home, ".kusai");
        }
        if (OS.mac()) return Paths.get(home, "Library", "Application Support", "KusaiClient");
        return Paths.get(home, ".kusai");
    }

    public static Path versions() { return ROOT.resolve("versions"); }
    public static Path libraries() { return ROOT.resolve("libraries"); }
    public static Path assets() { return ROOT.resolve("assets"); }
    public static Path runtimes() { return ROOT.resolve("runtimes"); }
    public static Path instances() { return ROOT.resolve("instances"); }
    public static Path servers() { return ROOT.resolve("servers"); }
    public static Path capes() { return ROOT.resolve("capes"); }
    public static Path skins() { return ROOT.resolve("skins"); }
    public static Path cache() { return ROOT.resolve("cache"); }

    public static Path ensure(Path p) {
        try { Files.createDirectories(p); } catch (Exception ignored) {}
        return p;
    }
}
