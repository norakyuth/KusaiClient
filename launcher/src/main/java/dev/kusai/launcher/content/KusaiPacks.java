package dev.kusai.launcher.content;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.kusai.launcher.core.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipFile;

/**
 * Resource packs made by you, not from Modrinth or CurseForge.
 * <ul>
 *   <li>Your own packs: any .zip (or pack folder) on your computer, copied into a profile.</li>
 *   <li>Kusai packs: packs the owner published for every player from the owner website. They are kept
 *       in the packs/ folder of the KusaiClient GitHub project, listed in packs/packs.json.</li>
 * </ul>
 */
public final class KusaiPacks {
    private KusaiPacks() {}

    public static final String REPO = "norakyuth/KusaiClient";

    /** A pack the owner published. */
    public record Pack(String fileName, String title, long size, String added, String url) {
        @Override public String toString() { return title; }
    }

    // ---------------------------------------------------------------- your own packs

    public static Path folder(Instance inst) {
        return Dirs.ensure(inst.dir().resolve("resourcepacks"));
    }

    /** Packs in a profile: .zip files and unpacked pack folders. */
    public static List<Path> installed(Instance inst) {
        List<Path> out = new ArrayList<>();
        try (var s = Files.list(folder(inst))) {
            s.filter(p -> {
                String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
                return n.endsWith(".zip") || (Files.isDirectory(p) && Files.exists(p.resolve("pack.mcmeta")));
            }).sorted(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT))).forEach(out::add);
        } catch (IOException ignored) {}
        return out;
    }

    /** True when the file is a real Minecraft resource pack (it has pack.mcmeta at the top). */
    public static boolean isPack(Path p) {
        if (Files.isDirectory(p)) return Files.exists(p.resolve("pack.mcmeta"));
        try (ZipFile z = new ZipFile(p.toFile())) {
            return z.getEntry("pack.mcmeta") != null;
        } catch (IOException e) {
            return false;
        }
    }

    /** The pack's own description from pack.mcmeta, or "". */
    public static String description(Path p) {
        try {
            String json;
            if (Files.isDirectory(p)) json = Files.readString(p.resolve("pack.mcmeta"));
            else try (ZipFile z = new ZipFile(p.toFile())) {
                var e = z.getEntry("pack.mcmeta");
                if (e == null) return "";
                json = new String(z.getInputStream(e).readAllBytes(), StandardCharsets.UTF_8);
            }
            JsonObject pack = Json.obj(JsonParser.parseString(json).getAsJsonObject(), "pack");
            JsonElement d = pack == null ? null : pack.get("description");
            if (d == null || d.isJsonNull()) return "";
            if (d.isJsonPrimitive()) return d.getAsString().replaceAll("§.", "");
            if (d.isJsonObject()) return Json.str(d.getAsJsonObject(), "text", "");
            if (d.isJsonArray()) {
                StringBuilder sb = new StringBuilder();
                for (JsonElement x : d.getAsJsonArray())
                    sb.append(x.isJsonPrimitive() ? x.getAsString() : x.isJsonObject() ? Json.str(x.getAsJsonObject(), "text", "") : "");
                return sb.toString().replaceAll("§.", "");
            }
        } catch (Exception ignored) {}
        return "";
    }

    /** The pack's pack.png, or null. */
    public static byte[] icon(Path p) {
        try {
            if (Files.isDirectory(p)) {
                Path png = p.resolve("pack.png");
                return Files.exists(png) ? Files.readAllBytes(png) : null;
            }
            try (ZipFile z = new ZipFile(p.toFile())) {
                var e = z.getEntry("pack.png");
                return e == null ? null : z.getInputStream(e).readAllBytes();
            }
        } catch (Exception e) {
            return null;
        }
    }

    /** Copy one of your own packs into a profile. Returns where it went. */
    public static Path addOwn(Instance inst, Path file) throws IOException {
        if (!isPack(file))
            throw new IOException("\"" + file.getFileName() + "\" is not a Minecraft resource pack (there is no pack.mcmeta inside).");
        Path target = folder(inst).resolve(file.getFileName().toString());
        if (Files.isDirectory(file)) copyDir(file, target);
        else Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
        return target;
    }

    public static void remove(Path p) throws IOException {
        if (Files.isDirectory(p)) {
            try (var s = Files.walk(p)) {
                for (Path x : s.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(x);
            }
        } else Files.deleteIfExists(p);
    }

    private static void copyDir(Path from, Path to) throws IOException {
        try (var s = Files.walk(from)) {
            for (Path x : s.toList()) {
                Path dst = to.resolve(from.relativize(x).toString());
                if (Files.isDirectory(x)) Files.createDirectories(dst);
                else Files.copy(x, dst, StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    /**
     * Turn the pack on in the profile's options.txt so it is used the next time the game starts
     * (it goes on top of the list, above the default pack).
     */
    public static void enable(Instance inst, String fileName) {
        try {
            Path opts = inst.dir().resolve("options.txt");
            List<String> lines = Files.exists(opts) ? new ArrayList<>(Files.readAllLines(opts)) : new ArrayList<>();
            String id = "file/" + fileName;
            boolean found = false;
            for (int i = 0; i < lines.size(); i++) {
                String l = lines.get(i);
                if (!l.startsWith("resourcePacks:")) continue;
                found = true;
                JsonArray arr;
                try { arr = JsonParser.parseString(l.substring("resourcePacks:".length())).getAsJsonArray(); }
                catch (Exception e) { arr = new JsonArray(); arr.add("vanilla"); }
                for (JsonElement e : arr) if (id.equals(e.getAsString())) return;
                arr.add(id); // the last one in the list is the one on top
                lines.set(i, "resourcePacks:" + arr);
            }
            if (!found) {
                JsonArray arr = new JsonArray();
                arr.add("vanilla");
                arr.add(id);
                lines.add("resourcePacks:" + arr);
            }
            Files.createDirectories(opts.getParent());
            Files.write(opts, lines);
        } catch (Exception e) {
            System.err.println("Could not turn on pack: " + e);
        }
    }

    // ---------------------------------------------------------------- Kusai packs (from the owner)

    /** Where the owner website keeps the packs: the packs/ folder of the KusaiClient GitHub project. */
    public static final String RAW = "https://raw.githubusercontent.com/" + REPO + "/main/packs/";

    /** The packs the owner published (packs/packs.json). Anyone can read this list. */
    public static List<Pack> published() throws IOException {
        Http.Response r = Http.get(RAW + "packs.json?t=" + System.currentTimeMillis() / 60000);
        if (r.status() == 404) return List.of();
        if (!r.ok()) throw new IOException("Could not load Kusai packs (HTTP " + r.status() + ").");
        List<Pack> out = new ArrayList<>();
        for (JsonElement e : Json.arr(r.json(), "packs")) {
            JsonObject o = e.getAsJsonObject();
            String file = Json.str(o, "file", "");
            if (!file.toLowerCase(Locale.ROOT).endsWith(".zip") || file.contains("/") || file.contains("\\") || file.contains("..")) continue;
            String title = Json.str(o, "title", "");
            out.add(new Pack(file, title.isBlank() ? file.replaceAll("(?i)\\.zip$", "") : title, Json.num(o, "size", 0),
                    Json.str(o, "added", ""), RAW + file.replace(" ", "%20")));
        }
        return out;
    }

    /** Download a Kusai pack into a profile and turn it on. */
    public static Path install(Pack p, Instance inst) throws IOException {
        Path target = folder(inst).resolve(p.fileName());
        Files.deleteIfExists(target); // the owner may have uploaded a newer copy with the same name
        Http.download(new Http.Download(p.url(), target, null, 0));
        enable(inst, p.fileName());
        return target;
    }
}
