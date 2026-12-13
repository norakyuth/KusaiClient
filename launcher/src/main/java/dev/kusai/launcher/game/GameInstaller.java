package dev.kusai.launcher.game;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.kusai.launcher.core.*;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Downloads and prepares everything needed to run a version: game jar, libraries, assets, natives, Java. */
public final class GameInstaller {
    private GameInstaller() {}

    public static final String FABRIC_META = "https://meta.fabricmc.net/v2";
    private static final String DEFAULT_MAVEN = "https://libraries.minecraft.net/";
    private static final String RESOURCES = "https://resources.download.minecraft.net/";

    /** Everything the launch step needs. */
    public static class Prepared {
        public JsonObject version;
        public String versionId;
        public List<Path> classpath = new ArrayList<>();
        public Path nativesDir;
        public Path java;
        public String assetIndex;
        public Path assetsRoot;
        public Path gameAssets;
        public String versionType;
    }

    public static Prepared prepare(Instance inst, Progress p) throws IOException {
        Prepared out = new Prepared();
        p.status("Reading version " + inst.mcVersion + "…");
        JsonObject vanilla = vanillaJson(inst.mcVersion);
        JsonObject version = vanilla;
        out.versionId = inst.mcVersion;
        if (inst.fabric()) {
            String loader = inst.loaderVersion != null && !inst.loaderVersion.isBlank() ? inst.loaderVersion : latestFabricLoader(inst.mcVersion);
            JsonObject fabric = fabricJson(inst.mcVersion, loader);
            version = merge(vanilla, fabric);
            out.versionId = Json.str(fabric, "id");
        }
        out.version = version;
        out.versionType = Json.str(vanilla, "type", "release");

        // Java
        String component = "jre-legacy";
        JsonObject jv = Json.obj(vanilla, "javaVersion");
        if (jv != null) component = Json.str(jv, "component", component);
        String customJava = Settings.get().javaPath;
        out.java = customJava != null && !customJava.isBlank() ? Paths.get(customJava) : JavaRuntime.ensure(component, jv == null ? 8 : (int) Json.num(jv, "majorVersion", 0), p);

        // Libraries + natives
        out.nativesDir = Dirs.ROOT.resolve("natives").resolve(out.versionId);
        List<Http.Download> libs = new ArrayList<>();
        List<Path> nativeJars = new ArrayList<>();
        Map<Path, JsonObject> extractRules = new HashMap<>();
        Set<String> seen = new HashSet<>();
        for (JsonElement le : Json.arr(version, "libraries")) {
            JsonObject lib = le.getAsJsonObject();
            if (!Rules.allowed(lib.has("rules") ? lib.getAsJsonArray("rules") : null, Map.of())) continue;
            String name = Json.str(lib, "name");
            String[] parts = name.split(":");
            String key = parts[0] + ":" + parts[1] + (parts.length > 3 ? ":" + parts[3] : "");
            if (!seen.add(key)) continue;
            JsonObject downloads = Json.obj(lib, "downloads");
            JsonObject artifact = Json.obj(downloads, "artifact");
            if (artifact != null) {
                Path path = Dirs.libraries().resolve(Json.str(artifact, "path", mavenPath(name)));
                String url = Json.str(artifact, "url");
                if (url != null && !url.isBlank()) libs.add(new Http.Download(url, path, Json.str(artifact, "sha1"), Json.num(artifact, "size", -1)));
                out.classpath.add(path);
                if (parts.length > 3 && parts[3].startsWith("natives-")) nativeJars.add(path);
            } else if (downloads == null || !lib.has("natives")) {
                String base = Json.str(lib, "url", DEFAULT_MAVEN);
                if (!base.endsWith("/")) base += "/";
                Path path = Dirs.libraries().resolve(mavenPath(name));
                libs.add(new Http.Download(base + mavenPath(name), path, Json.str(lib, "sha1"), Json.num(lib, "size", -1)));
                out.classpath.add(path);
            }
            // Legacy natives (Minecraft 1.18 and older)
            JsonObject natives = Json.obj(lib, "natives");
            if (natives != null && Json.str(natives, OS.NAME) != null) {
                String classifier = Json.str(natives, OS.NAME).replace("${arch}", OS.ARCH.equals("x86") ? "32" : "64");
                JsonObject cls = Json.obj(Json.obj(downloads, "classifiers"), classifier);
                if (cls != null) {
                    Path path = Dirs.libraries().resolve(Json.str(cls, "path"));
                    libs.add(new Http.Download(Json.str(cls, "url"), path, Json.str(cls, "sha1"), Json.num(cls, "size", -1)));
                    nativeJars.add(path);
                    extractRules.put(path, Json.obj(lib, "extract"));
                }
            }
        }

        // Game jar
        JsonObject client = Json.obj(Json.obj(vanilla, "downloads"), "client");
        if (client == null) throw new IOException("Version " + inst.mcVersion + " has no client download.");
        Path jar = Dirs.versions().resolve(inst.mcVersion).resolve(inst.mcVersion + ".jar");
        libs.add(new Http.Download(Json.str(client, "url"), jar, Json.str(client, "sha1"), Json.num(client, "size", -1)));
        out.classpath.add(jar);

        p.status("Downloading game files…");
        Http.downloadAll(libs, p, "Downloading libraries");

        // Natives
        Files.createDirectories(out.nativesDir);
        for (Path nj : nativeJars) extractNatives(nj, out.nativesDir, extractRules.get(nj));

        // Assets
        downloadAssets(vanilla, inst, out, p);
        p.progress(1);
        return out;
    }

    public static JsonObject vanillaJson(String mcVersion) throws IOException {
        Path file = Dirs.versions().resolve(mcVersion).resolve(mcVersion + ".json");
        try {
            VersionManifest.Entry e = VersionManifest.find(mcVersion);
            Http.download(new Http.Download(e.url(), file, e.sha1(), -1));
            if (!e.sha1().equalsIgnoreCase(Http.sha1(file))) {
                Files.delete(file);
                Http.download(new Http.Download(e.url(), file, e.sha1(), -1));
            }
        } catch (IOException ex) {
            if (!Files.exists(file)) throw ex; // offline: use the cached copy
        }
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }

    public static String latestFabricLoader(String mcVersion) throws IOException {
        JsonArray list = Http.getJson(FABRIC_META + "/versions/loader/" + mcVersion).getAsJsonArray();
        if (list.isEmpty()) throw new IOException("Fabric doesn't support Minecraft " + mcVersion + " yet. Choose Vanilla for this version.");
        for (JsonElement e : list) {
            JsonObject loader = e.getAsJsonObject().getAsJsonObject("loader");
            if (loader.get("stable").getAsBoolean()) return Json.str(loader, "version");
        }
        return Json.str(list.get(0).getAsJsonObject().getAsJsonObject("loader"), "version");
    }

    private static JsonObject fabricJson(String mc, String loader) throws IOException {
        String id = "fabric-loader-" + loader + "-" + mc;
        Path file = Dirs.versions().resolve(id).resolve(id + ".json");
        if (!Files.exists(file)) {
            JsonElement j = Http.getJson(FABRIC_META + "/versions/loader/" + mc + "/" + loader + "/profile/json");
            Files.createDirectories(file.getParent());
            Files.writeString(file, Json.GSON.toJson(j));
        }
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }

    /** Child (Fabric) on top of parent (vanilla): child libraries win, arguments are appended. */
    private static JsonObject merge(JsonObject parent, JsonObject child) {
        JsonObject m = parent.deepCopy();
        m.addProperty("id", Json.str(child, "id"));
        if (child.has("mainClass")) m.addProperty("mainClass", Json.str(child, "mainClass"));
        JsonArray libs = new JsonArray();
        Json.arr(child, "libraries").forEach(libs::add);
        Json.arr(parent, "libraries").forEach(libs::add);
        m.add("libraries", libs);
        JsonObject cArgs = Json.obj(child, "arguments");
        if (cArgs != null) {
            JsonObject args = Json.obj(m, "arguments");
            if (args == null) { args = new JsonObject(); m.add("arguments", args); }
            for (String k : List.of("game", "jvm")) {
                JsonArray a = Json.arr(args, k).deepCopy();
                Json.arr(cArgs, k).forEach(a::add);
                args.add(k, a);
            }
        }
        if (child.has("minecraftArguments")) m.addProperty("minecraftArguments", Json.str(child, "minecraftArguments"));
        return m;
    }

    public static String mavenPath(String name) {
        String ext = "jar";
        int at = name.indexOf('@');
        if (at >= 0) { ext = name.substring(at + 1); name = name.substring(0, at); }
        String[] p = name.split(":");
        String file = p[1] + "-" + p[2] + (p.length > 3 ? "-" + p[3] : "") + "." + ext;
        return p[0].replace('.', '/') + "/" + p[1] + "/" + p[2] + "/" + file;
    }

    private static void extractNatives(Path jar, Path dest, JsonObject extract) throws IOException {
        List<String> exclude = new ArrayList<>(List.of("META-INF/"));
        if (extract != null) Json.arr(extract, "exclude").forEach(e -> exclude.add(e.getAsString()));
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (ZipEntry e : Collections.list(zip.entries())) {
                String n = e.getName();
                if (e.isDirectory() || exclude.stream().anyMatch(n::startsWith)) continue;
                if (!(n.endsWith(".dll") || n.endsWith(".so") || n.endsWith(".dylib") || n.endsWith(".jnilib"))) continue;
                Path out = dest.resolve(Paths.get(n).getFileName().toString());
                if (Files.exists(out)) continue;
                try (InputStream in = zip.getInputStream(e)) {
                    Files.copy(in, out);
                }
            }
        }
    }

    private static void downloadAssets(JsonObject vanilla, Instance inst, Prepared out, Progress p) throws IOException {
        JsonObject ai = Json.obj(vanilla, "assetIndex");
        out.assetsRoot = Dirs.assets();
        if (ai == null) return;
        out.assetIndex = Json.str(ai, "id");
        Path indexFile = Dirs.assets().resolve("indexes").resolve(out.assetIndex + ".json");
        Http.download(new Http.Download(Json.str(ai, "url"), indexFile, Json.str(ai, "sha1"), Json.num(ai, "size", -1)));
        JsonObject index = JsonParser.parseString(Files.readString(indexFile)).getAsJsonObject();
        boolean virtual = index.has("virtual") && index.get("virtual").getAsBoolean();
        boolean mapToResources = index.has("map_to_resources") && index.get("map_to_resources").getAsBoolean();

        List<Http.Download> list = new ArrayList<>();
        Map<String, Path> objects = new LinkedHashMap<>();
        for (var e : Json.obj(index, "objects").entrySet()) {
            JsonObject o = e.getValue().getAsJsonObject();
            String hash = Json.str(o, "hash");
            Path target = Dirs.assets().resolve("objects").resolve(hash.substring(0, 2)).resolve(hash);
            list.add(new Http.Download(RESOURCES + hash.substring(0, 2) + "/" + hash, target, hash, Json.num(o, "size", -1)));
            objects.put(e.getKey(), target);
        }
        p.status("Downloading sounds and textures…");
        if (Boolean.getBoolean("kusai.dev.skipAssets")) {
            p.log("[dev] Skipping asset download");
            return;
        }
        Http.downloadAll(list, p, "Downloading assets");

        if (virtual || mapToResources) {
            Path base = virtual ? Dirs.assets().resolve("virtual").resolve(out.assetIndex) : inst.dir().resolve("resources");
            for (var e : objects.entrySet()) {
                Path t = base.resolve(e.getKey());
                if (!Files.exists(t)) {
                    Files.createDirectories(t.getParent());
                    Files.copy(e.getValue(), t);
                }
            }
            out.gameAssets = base;
        }
    }
}
