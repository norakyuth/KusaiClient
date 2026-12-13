package dev.aurora.launcher.content;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.aurora.launcher.core.*;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Turns a Modrinth (.mrpack) or CurseForge (.zip) modpack into a new game profile. */
public final class Modpacks {
    private Modpacks() {}

    public static Instance installMrpack(Path file, String title, Progress p) throws IOException {
        try (ZipFile zip = new ZipFile(file.toFile())) {
            ZipEntry idx = zip.getEntry("modrinth.index.json");
            if (idx == null) throw new IOException("Not a Modrinth modpack.");
            JsonObject index = JsonParser.parseString(new String(zip.getInputStream(idx).readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject deps = Json.obj(index, "dependencies");
            String mc = Json.str(deps, "minecraft");
            if (deps.has("forge") || deps.has("neoforge") || deps.has("quilt-loader"))
                throw new IOException("This modpack needs Forge/NeoForge/Quilt. Aurora supports Fabric and Vanilla modpacks.");
            Instance inst = newInstance(title, mc, deps.has("fabric-loader") ? "fabric" : "vanilla", Json.str(deps, "fabric-loader"));

            List<Http.Download> downloads = new ArrayList<>();
            for (JsonElement e : Json.arr(index, "files")) {
                JsonObject f = e.getAsJsonObject();
                JsonObject env = Json.obj(f, "env");
                if (env != null && "unsupported".equals(Json.str(env, "client"))) continue;
                Path target = safeResolve(inst.dir(), Json.str(f, "path"));
                String url = Json.arr(f, "downloads").get(0).getAsString();
                downloads.add(new Http.Download(url, target, Json.str(Json.obj(f, "hashes"), "sha1"), Json.num(f, "fileSize", -1)));
            }
            Http.downloadAll(downloads, p, "Downloading modpack files");
            extractOverrides(zip, inst.dir(), "overrides/");
            extractOverrides(zip, inst.dir(), "client-overrides/");
            return register(inst);
        }
    }

    public static Instance installCurseForgeZip(Path file, String title, Progress p) throws IOException {
        try (ZipFile zip = new ZipFile(file.toFile())) {
            ZipEntry m = zip.getEntry("manifest.json");
            if (m == null) throw new IOException("Not a CurseForge modpack.");
            JsonObject man = JsonParser.parseString(new String(zip.getInputStream(m).readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject mcObj = Json.obj(man, "minecraft");
            String mc = Json.str(mcObj, "version");
            String loader = "vanilla", loaderVersion = null;
            for (JsonElement l : Json.arr(mcObj, "modLoaders")) {
                String id = Json.str(l.getAsJsonObject(), "id");
                if (id.startsWith("fabric-")) { loader = "fabric"; loaderVersion = id.substring(7); }
                else throw new IOException("This modpack needs " + id + ". Aurora supports Fabric and Vanilla modpacks.");
            }
            Instance inst = newInstance(title, mc, loader, loaderVersion);
            var files = Json.arr(man, "files");
            int n = 0;
            for (JsonElement e : files) {
                JsonObject f = e.getAsJsonObject();
                CurseForge.INSTANCE.downloadFile(Json.str(f, "projectID"), Json.str(f, "fileID"), inst.dir(), p);
                p.progress((double) ++n / files.size());
            }
            extractOverrides(zip, inst.dir(), Json.str(man, "overrides", "overrides") + "/");
            return register(inst);
        }
    }

    private static Instance newInstance(String title, String mc, String loader, String loaderVersion) {
        Settings s = Settings.get();
        String name = title;
        for (int i = 2; s.findInstance(name) != null; i++) name = title + " (" + i + ")";
        Instance inst = new Instance();
        inst.name = name;
        inst.mcVersion = mc;
        inst.loader = loader;
        inst.loaderVersion = loaderVersion;
        Dirs.ensure(inst.dir());
        return inst;
    }

    private static Instance register(Instance inst) {
        Settings s = Settings.get();
        synchronized (s) {
            s.instances.add(inst);
            s.selectedInstance = inst.name;
        }
        s.save();
        return inst;
    }

    private static void extractOverrides(ZipFile zip, Path dest, String prefix) throws IOException {
        for (ZipEntry e : Collections.list(zip.entries())) {
            if (e.isDirectory() || !e.getName().startsWith(prefix)) continue;
            Path out = safeResolve(dest, e.getName().substring(prefix.length()));
            Files.createDirectories(out.getParent());
            try (InputStream in = zip.getInputStream(e)) {
                Files.copy(in, out, StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    /** Prevents a malicious pack from writing outside the profile folder. */
    private static Path safeResolve(Path base, String rel) throws IOException {
        Path p = base.resolve(rel).normalize();
        if (!p.startsWith(base.normalize())) throw new IOException("Blocked unsafe path in modpack: " + rel);
        return p;
    }
}
