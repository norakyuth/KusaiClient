package dev.aurora.launcher.core;

import java.util.Locale;

public final class OS {
    private OS() {}

    public static final String NAME;   // windows | osx | linux
    public static final String ARCH;   // x64 | x86 | arm64

    static {
        String n = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        NAME = n.contains("win") ? "windows" : n.contains("mac") ? "osx" : "linux";
        String a = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
        ARCH = (a.equals("aarch64") || a.equals("arm64")) ? "arm64" : (a.equals("x86") || a.equals("i386") || a.equals("i686")) ? "x86" : "x64";
    }

    public static boolean windows() { return NAME.equals("windows"); }
    public static boolean mac() { return NAME.equals("osx"); }

    /** Platform key used by Mojang's Java runtime manifest. */
    public static String javaRuntimePlatform() {
        return switch (NAME) {
            case "windows" -> ARCH.equals("arm64") ? "windows-arm64" : ARCH.equals("x86") ? "windows-x86" : "windows-x64";
            case "osx" -> ARCH.equals("arm64") ? "mac-os-arm64" : "mac-os";
            default -> ARCH.equals("x86") ? "linux-i386" : "linux";
        };
    }

    public static String pathSeparator() { return windows() ? ";" : ":"; }
}
