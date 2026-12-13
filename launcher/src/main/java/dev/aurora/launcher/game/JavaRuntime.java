package dev.aurora.launcher.game;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.aurora.launcher.core.*;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermission;
import java.util.*;

/** Downloads the exact Java version a Minecraft release needs, from Mojang. */
public final class JavaRuntime {
    private JavaRuntime() {}

    private static final String ALL = "https://launchermeta.mojang.com/v1/products/java-runtime/2ec0cc96c44e5a76b9c8b7c39df7210883d12f20/all.json";

    public static Path ensure(String component, Progress p) throws IOException {
        Path dir = Dirs.runtimes().resolve(component);
        Path java = executable(dir);
        Path marker = dir.resolve(".aurora-complete");
        if (Files.exists(marker) && Files.exists(java)) return java;

        p.status("Downloading Java (" + component + ")…");
        JsonObject all = Http.getJson(ALL).getAsJsonObject();
        JsonObject platform = Json.obj(all, OS.javaRuntimePlatform());
        JsonArray entries = platform == null ? new JsonArray() : Json.arr(platform, component);
        if (entries.isEmpty() && OS.mac() && OS.ARCH.equals("arm64")) {
            // Older Java versions have no Apple Silicon build; Rosetta runs the Intel one.
            entries = Json.arr(Json.obj(all, "mac-os"), component);
        }
        if (entries.isEmpty()) throw new IOException("Mojang has no " + component + " Java for this computer. Set a Java path in Settings.");
        String manifestUrl = Json.str(Json.obj(entries.get(0).getAsJsonObject(), "manifest"), "url");
        JsonObject files = Json.obj(Http.getJson(manifestUrl).getAsJsonObject(), "files");

        List<Http.Download> downloads = new ArrayList<>();
        List<Path> executables = new ArrayList<>();
        Map<Path, String> links = new LinkedHashMap<>();
        for (var e : files.entrySet()) {
            Path target = dir.resolve(e.getKey());
            JsonObject f = e.getValue().getAsJsonObject();
            switch (Json.str(f, "type", "")) {
                case "directory" -> Files.createDirectories(target);
                case "link" -> links.put(target, Json.str(f, "target"));
                case "file" -> {
                    JsonObject raw = Json.obj(Json.obj(f, "downloads"), "raw");
                    downloads.add(new Http.Download(Json.str(raw, "url"), target, Json.str(raw, "sha1"), Json.num(raw, "size", -1)));
                    if (f.has("executable") && f.get("executable").getAsBoolean()) executables.add(target);
                }
                default -> {}
            }
        }
        Http.downloadAll(downloads, p, "Downloading Java");
        if (!OS.windows()) {
            for (Path x : executables) {
                try {
                    Set<PosixFilePermission> perms = new HashSet<>(Files.getPosixFilePermissions(x));
                    perms.addAll(List.of(PosixFilePermission.OWNER_EXECUTE, PosixFilePermission.GROUP_EXECUTE, PosixFilePermission.OTHERS_EXECUTE));
                    Files.setPosixFilePermissions(x, perms);
                } catch (Exception ignored) {}
            }
            for (var l : links.entrySet()) {
                try {
                    Files.createDirectories(l.getKey().getParent());
                    Files.deleteIfExists(l.getKey());
                    Files.createSymbolicLink(l.getKey(), Paths.get(l.getValue()));
                } catch (Exception ignored) {}
            }
        }
        Files.writeString(marker, component);
        return java;
    }

    private static Path executable(Path dir) {
        if (OS.windows()) return dir.resolve("bin").resolve("javaw.exe");
        if (OS.mac()) return dir.resolve("jre.bundle/Contents/Home/bin/java");
        return dir.resolve("bin/java");
    }
}
