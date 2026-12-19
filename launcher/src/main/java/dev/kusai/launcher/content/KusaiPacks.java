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
    /** What the owner can publish. (No server plugins.) */
    public enum Kind {
        MOD("mod", "Mods"), RESOURCEPACK("resourcepack", "Resource Packs"), DATAPACK("datapack", "Data Packs"),
        SHADER("shader", "Shaders"), MODPACK("modpack", "Modpacks");
        public final String id, label;
        Kind(String id, String label) { this.id = id; this.label = label; }
        static Kind of(String id, String file) {
            for (Kind k : values()) if (k.id.equals(id)) return k;
            String f = file.toLowerCase(Locale.ROOT);
            return f.endsWith(".jar") ? MOD : f.endsWith(".mrpack") ? MODPACK : RESOURCEPACK;
        }
    }

    /** Something the owner published: a mod, resource pack, data pack, shader or modpack. mc = Minecraft version (mods). */
    public record Pack(String fileName, String title, long size, String added, String url, Kind kind, String mc) {
        public boolean mod() { return kind == Kind.MOD; }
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

    /**
     * Everything the owner published. packs/content.json lists all kinds; packs/packs.json (read by older
     * launchers) lists only the resource packs, so it is the backup when content.json isn't there yet.
     */
    public static List<Pack> published() throws IOException {
        long t = System.currentTimeMillis() / 60000;
        Http.Response r = Http.get(RAW + "content.json?t=" + t);
        if (r.status() == 404) r = Http.get(RAW + "packs.json?t=" + t);
        if (r.status() == 404) return List.of();
        if (!r.ok()) throw new IOException("Could not load Kusai packs (HTTP " + r.status() + ").");
        List<Pack> out = new ArrayList<>();
        for (JsonElement e : Json.arr(r.json(), "packs")) {
            JsonObject o = e.getAsJsonObject();
            String file = Json.str(o, "file", "");
            String low = file.toLowerCase(Locale.ROOT);
            if (!(low.endsWith(".zip") || low.endsWith(".jar") || low.endsWith(".mrpack"))
                    || file.contains("/") || file.contains("\\") || file.contains("..")) continue;
            Kind kind = Kind.of(Json.str(o, "type", ""), file);
            String title = Json.str(o, "title", "");
            out.add(new Pack(file, title.isBlank() ? file.replaceAll("(?i)\\.(zip|jar|mrpack)$", "") : title, Json.num(o, "size", 0),
                    Json.str(o, "added", ""), RAW + file.replace(" ", "%20"), kind, Json.str(o, "mc", "")));
        }
        return out;
    }

    /** Where a Kusai download goes in a profile (data packs: the profile's datapacks folder, copied into each world). */
    public static Path target(Pack p, Instance inst) {
        String dir = switch (p.kind()) {
            case MOD -> "mods";
            case SHADER -> "shaderpacks";
            case DATAPACK -> "datapacks";
            case MODPACK -> ".kusai-modpacks";
            default -> "resourcepacks";
        };
        return Dirs.ensure(inst.dir().resolve(dir)).resolve(p.fileName());
    }

    /** Download and install. Returns a short message for the player; a modpack becomes a new profile. */
    public static String install(Pack p, Instance inst, Progress progress) throws IOException {
        if (p.kind() == Kind.MOD) {
            if (!inst.fabric())
                throw new IOException("Mods need a Fabric profile. \"" + inst.name + "\" is Vanilla: pick a Fabric profile in \"Install to\".");
            if (!p.mc().isBlank() && !p.mc().equals(inst.mcVersion))
                throw new IOException("\"" + p.title() + "\" is made for Minecraft " + p.mc() + ", but \"" + inst.name + "\" is Minecraft " + inst.mcVersion + ".\nPick a " + p.mc() + " profile in \"Install to\".");
        }
        Path target = target(p, inst);
        Files.deleteIfExists(target); // the owner may have uploaded a newer copy with the same name
        Http.download(new Http.Download(p.url(), target, null, 0));
        switch (p.kind()) {
            case RESOURCEPACK -> { enable(inst, p.fileName()); return "is installed and turned on in " + inst.name; }
            case MOD -> { return "is installed in " + inst.name; }
            case SHADER -> {
                boolean iris = false;
                try (var s = Files.list(inst.dir().resolve("mods"))) {
                    iris = s.anyMatch(f -> f.getFileName().toString().toLowerCase(Locale.ROOT).startsWith("iris"));
                } catch (IOException ignored) {}
                return "is installed in " + inst.name + (iris ? ". Pick it in Options → Video Settings → Shader Packs."
                        : ". Shaders need the Iris mod: get it in Mods & Packs → Browse.");
            }
            case DATAPACK -> {
                int worlds = 0;
                try (var s = Files.list(inst.dir().resolve("saves"))) {
                    for (Path w : s.filter(Files::isDirectory).toList()) {
                        Path dp = Files.createDirectories(w.resolve("datapacks")).resolve(p.fileName());
                        Files.copy(target, dp, StandardCopyOption.REPLACE_EXISTING);
                        worlds++;
                    }
                } catch (IOException ignored) {}
                return "was added to " + worlds + " world" + (worlds == 1 ? "" : "s") + " in " + inst.name
                        + ". For a new world: Create World → Data Packs, and drag it in from the datapacks folder.";
            }
            case MODPACK -> {
                Instance created = Modpacks.installMrpack(target, p.title(), progress);
                return "is installed as a new profile: " + created.name;
            }
        }
        return "is installed";
    }
}
