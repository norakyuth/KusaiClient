package dev.kusai.launcher.game;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.kusai.launcher.core.*;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermission;
import java.util.*;

/**
 * Finds a Java the Minecraft version can run on. In order:
 * the Java KusaiClient itself runs on (when it is the right version), a Java downloaded earlier,
 * Mojang's own Java builds, then Eclipse Temurin from Adoptium.
 */
public final class JavaRuntime {
    private JavaRuntime() {}

    private static final String[] MOJANG_ALL = {
            "https://piston-meta.mojang.com/v1/products/java-runtime/2ec0cc96c44e5a76b9c8b7c39df7210883d12f20/all.json",
            "https://launchermeta.mojang.com/v1/products/java-runtime/2ec0cc96c44e5a76b9c8b7c39df7210883d12f20/all.json"
    };

    /** The Java major version a Mojang runtime component stands for. */
    public static int majorFor(String component) {
        return switch (component) {
            case "jre-legacy" -> 8;
            case "java-runtime-alpha" -> 16;
            case "java-runtime-beta", "java-runtime-gamma", "java-runtime-gamma-snapshot" -> 17;
            case "java-runtime-delta" -> 21;
            default -> component.startsWith("java-runtime-") ? 25 : 8;
        };
    }

    public static Path ensure(String component, Progress p) throws IOException {
        return ensure(component, majorFor(component), p);
    }

    public static Path ensure(String component, int major, Progress p) throws IOException {
        if (major <= 0) major = majorFor(component);

        // 1. The Java this launcher runs on (the installer ships Java 21).
        Path own = ownJava(major);
        if (own != null) return own;

        // 2. A Temurin downloaded before.
        Path temurinDir = Dirs.runtimes().resolve("temurin-" + major);
        Path done = temurinDir.resolve(".kusai-complete");
        if (Files.exists(done)) {
            Path j = temurinDir.resolve(Files.readString(done).trim());
            if (Files.exists(j)) return j;
        }

        // 3. Mojang's Java, then 4. Temurin.
        IOException mojangError;
        try {
            return mojang(component, p);
        } catch (IOException e) {
            mojangError = e;
            p.log("Mojang Java not available (" + e.getMessage() + "), using Eclipse Temurin " + major);
        }
        try {
            return temurin(major, temurinDir, p);
        } catch (IOException e) {
            throw new IOException("Could not download Java " + major + ": " + e.getMessage()
                    + ". Install Java " + major + " and set its path in Settings.", mojangError);
        }
    }

    private static Path ownJava(int major) {
        int own = Runtime.version().feature();
        // Java 8 versions are picky and need Java 8; 1.17+ runs fine on a newer Java.
        if (major < 16 ? own != major : own < major) return null;
        Path home = Paths.get(System.getProperty("java.home"));
        Path bin = home.resolve("bin").resolve(OS.windows() ? "javaw.exe" : "java");
        return Files.exists(bin) ? bin : null;
    }

    private static Path temurin(int major, Path dir, Progress p) throws IOException {
        String os = OS.windows() ? "windows" : OS.mac() ? "mac" : "linux";
        String arch = OS.ARCH.equals("arm64") ? "aarch64" : OS.ARCH.equals("x86") ? "x32" : "x64";
        if (OS.mac() && arch.equals("aarch64") && major < 11) arch = "x64"; // Rosetta
        String ext = OS.windows() ? "zip" : "tar.gz";
        String url = "https://api.adoptium.net/v3/binary/latest/" + major + "/ga/" + os + "/" + arch + "/jre/hotspot/normal/eclipse";

        p.status("Downloading Java " + major + "…");
        Path archive = Dirs.runtimes().resolve("temurin-" + major + "." + ext);
        Files.deleteIfExists(archive);
        Http.download(new Http.Download(url, archive, null, -1));

        p.status("Unpacking Java " + major + "…");
        if (Files.exists(dir)) deleteTree(dir);
        Files.createDirectories(dir);
        if (ext.equals("zip")) unzip(archive, dir);
        else {
            try {
                Process proc = new ProcessBuilder("tar", "-xzf", archive.toString(), "-C", dir.toString())
                        .redirectErrorStream(true).start();
                proc.getInputStream().readAllBytes();
                if (proc.waitFor() != 0) throw new IOException("tar failed");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("Interrupted", e);
            }
        }
        Files.deleteIfExists(archive);

        String exe = OS.windows() ? "javaw.exe" : "java";
        Path java;
        try (var walk = Files.walk(dir)) {
            java = walk.filter(f -> f.getFileName().toString().equals(exe) && f.getParent().getFileName().toString().equals("bin"))
                    .findFirst().orElseThrow(() -> new IOException("Downloaded Java has no " + exe));
        }
        if (!OS.windows()) java.toFile().setExecutable(true, false);
        Files.writeString(dir.resolve(".kusai-complete"), dir.relativize(java).toString());
        return java;
    }

    private static void unzip(Path zip, Path dir) throws IOException {
        try (var in = new java.util.zip.ZipInputStream(Files.newInputStream(zip))) {
            java.util.zip.ZipEntry e;
            while ((e = in.getNextEntry()) != null) {
                Path out = dir.resolve(e.getName()).normalize();
                if (!out.startsWith(dir)) continue;
                if (e.isDirectory()) Files.createDirectories(out);
                else {
                    Files.createDirectories(out.getParent());
                    Files.copy(in, out, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    private static void deleteTree(Path dir) throws IOException {
        try (var walk = Files.walk(dir)) {
            for (Path f : walk.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(f);
        }
    }

    private static JsonObject mojangIndex() throws IOException {
        IOException last = null;
        for (String u : MOJANG_ALL) {
            try {
                return Http.getJson(u).getAsJsonObject();
            } catch (IOException e) {
                last = e;
            }
        }
        throw last;
    }

    private static Path mojang(String component, Progress p) throws IOException {
        Path dir = Dirs.runtimes().resolve(component);
        Path java = executable(dir);
        Path marker = dir.resolve(".kusai-complete");
        if (Files.exists(marker) && Files.exists(java)) return java;

        p.status("Downloading Java (" + component + ")…");
        JsonObject all = mojangIndex();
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
