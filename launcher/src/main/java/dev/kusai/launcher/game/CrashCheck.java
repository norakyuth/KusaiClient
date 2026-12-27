package dev.kusai.launcher.game;

import dev.kusai.launcher.content.ClientContent;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** After Minecraft closes with an error: finds the reason in the crash report or the game log, in plain words. */
public final class CrashCheck {
    private CrashCheck() {}

    /** message: what happened. modFile: the jar to turn off (or null). report: the crash report (or null). */
    public record Result(String message, String modName, Path modFile, Path report) {}

    private static final Pattern MIXIN_HANDLER = Pattern.compile("\\$[a-z0-9]{3,8}\\$([a-z0-9_\\-]+)\\$");
    private static final Pattern MIXIN_FAILED = Pattern.compile("Mixin apply for mod ([a-z0-9_\\-]+) failed");
    private static final Pattern FROM_MOD = Pattern.compile("from mod ([a-z0-9_\\-]+)");
    private static final Set<String> NOT_A_MOD = Set.of("minecraft", "java", "fabricloader", "mixinextras");

    public static Result explain(Path gameDir, long startedAt, String output) {
        Path report = newest(gameDir.resolve("crash-reports"), "crash-", ".txt", startedAt);
        String text = read(report);
        String all = text + "\n" + (output == null ? "" : output);

        // Fabric refused to start: mods are missing or don't fit together.
        int bad = all.indexOf("Some of your mods are incompatible");
        if (bad >= 0) {
            StringBuilder sb = new StringBuilder("Some of your mods don't work together, so Fabric stopped the game:\n");
            int n = 0;
            for (String line : all.substring(bad).split("\\R")) {
                String t = line.strip();
                if (t.startsWith("- ") && n < 8) { sb.append("\n• ").append(t.substring(2)); n++; }
                if (t.startsWith("at ")) break;
            }
            if (n == 0) sb.append("\nOpen the game log for the list.");
            return new Result(sb.toString(), null, null, report);
        }
        if (all.contains("java.lang.OutOfMemoryError"))
            return new Result("Minecraft ran out of memory. Give it more RAM in Settings (for example 4096 MB), or remove some big mods.", null, null, report);

        // A mod's code is in the crash: name that mod.
        String mod = null;
        for (Pattern p : List.of(MIXIN_FAILED, MIXIN_HANDLER, FROM_MOD)) {
            Matcher m = p.matcher(text.isEmpty() ? all : head(text, 80));
            while (m.find()) {
                if (!NOT_A_MOD.contains(m.group(1))) { mod = m.group(1); break; }
            }
            if (mod != null) break;
        }
        if (mod != null) {
            Path file = findMod(gameDir.resolve("mods"), mod);
            String name = file != null ? file.getFileName().toString() : mod;
            return new Result("The mod \"" + name + "\" crashed Minecraft. Turn it off (or update it) and play again.", name, file, report);
        }

        Path driver = newest(gameDir, "hs_err_pid", ".log", startedAt);
        if (driver != null)
            return new Result("Minecraft crashed inside Java or the graphics driver. Update your graphics driver, or remove shader mods (Iris) and try again.", null, null, driver);
        if (report != null) {
            String first = text.lines().filter(l -> l.startsWith("Description:")).findFirst().orElse("");
            return new Result("Minecraft crashed. " + first.replace("Description:", "Reason:").strip()
                    + "\nIf you just added a mod, turn that mod off and try again.", null, null, report);
        }
        return null;
    }

    /** Turns a mod off by renaming it to .jar.disabled (Fabric skips those). */
    public static void disable(Path jar) throws IOException {
        Files.move(jar, jar.resolveSibling(jar.getFileName() + ".disabled"), StandardCopyOption.REPLACE_EXISTING);
    }

    private static Path findMod(Path mods, String id) {
        if (!Files.isDirectory(mods)) return null;
        try (Stream<Path> s = Files.list(mods)) {
            for (Path f : (Iterable<Path>) s::iterator)
                if (f.toString().endsWith(".jar") && ClientContent.modIds(f).contains(id)) return f;
        } catch (IOException ignored) {}
        return null;
    }

    private static Path newest(Path dir, String prefix, String suffix, long since) {
        if (!Files.isDirectory(dir)) return null;
        try (Stream<Path> s = Files.list(dir)) {
            return s.filter(f -> { String n = f.getFileName().toString(); return n.startsWith(prefix) && n.endsWith(suffix); })
                    .filter(f -> f.toFile().lastModified() >= since - 2000)
                    .max(Comparator.comparingLong(f -> f.toFile().lastModified())).orElse(null);
        } catch (IOException e) {
            return null;
        }
    }

    private static String read(Path f) {
        if (f == null) return "";
        try { return Files.readString(f, StandardCharsets.UTF_8); } catch (IOException e) {
            try { return new String(Files.readAllBytes(f), StandardCharsets.ISO_8859_1); } catch (IOException e2) { return ""; }
        }
    }

    private static String head(String s, int lines) {
        return String.join("\n", s.lines().limit(lines).toList());
    }
}
