package dev.kusai.launcher.content;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.kusai.launcher.core.*;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.*;
import java.util.zip.ZipFile;

/**
 * Resource packs made by you, not from Modrinth or CurseForge.
 * <ul>
 *   <li>Your own packs: any .zip (or pack folder) on your computer, copied into a profile.</li>
 *   <li>Kusai packs: packs the owner published for every player. They are kept as files on the
 *       "packs" release of the KusaiClient GitHub project, so anyone can download them and only the
 *       owner (with a GitHub token) can add or remove them.</li>
 * </ul>
 */
public final class KusaiPacks {
    private KusaiPacks() {}

    public static final String REPO = "norakyuth/KusaiClient";
    public static final String TAG = "packs";
    private static final String API = "https://api.github.com/repos/" + REPO;

    /** SHA-256 of the owner page password. */
    private static final String OWNER_HASH = "5a229ce8dfabfa2fef9541946668c7943422e8a0b9c8502e312067a58b2b8f96";

    /** A pack the owner published. */
    public record Pack(long id, String fileName, String title, long size, long downloads, String url) {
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

    /** The packs the owner published. Anyone can read this list. */
    public static List<Pack> published() throws IOException {
        Http.Response r = Http.get(API + "/releases/tags/" + TAG, "Accept", "application/vnd.github+json");
        if (r.status() == 404) return List.of();
        if (!r.ok()) throw new IOException("Could not load Kusai packs (HTTP " + r.status() + ").");
        return packs(r.json());
    }

    private static List<Pack> packs(JsonObject release) {
        List<Pack> out = new ArrayList<>();
        for (JsonElement e : Json.arr(release, "assets")) {
            JsonObject a = e.getAsJsonObject();
            String name = Json.str(a, "name", "");
            if (!name.toLowerCase(Locale.ROOT).endsWith(".zip")) continue;
            String label = Json.str(a, "label", "");
            out.add(new Pack(Json.num(a, "id", 0), name, label.isBlank() ? name.replaceAll("(?i)\\.zip$", "").replace('.', ' ') : label,
                    Json.num(a, "size", 0), Json.num(a, "download_count", 0), Json.str(a, "browser_download_url")));
        }
        out.sort(Comparator.comparing(p -> p.title().toLowerCase(Locale.ROOT)));
        return out;
    }

    /** Download a Kusai pack into a profile and turn it on. */
    public static Path install(Pack p, Instance inst) throws IOException {
        Path target = folder(inst).resolve(p.fileName());
        Http.download(new Http.Download(p.url(), target, null, p.size()));
        enable(inst, p.fileName());
        return target;
    }

    // ---------------------------------------------------------------- owner page

    public static boolean checkPassword(char[] pw) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(new String(pw).getBytes(StandardCharsets.UTF_8));
            return MessageDigest.isEqual(HexFormat.of().formatHex(h).getBytes(StandardCharsets.US_ASCII), OWNER_HASH.getBytes(StandardCharsets.US_ASCII));
        } catch (Exception e) {
            return false;
        }
    }

    private static String[] auth(String token) {
        return new String[]{"Authorization", "Bearer " + token.trim(), "Accept", "application/vnd.github+json", "X-GitHub-Api-Version", "2022-11-28"};
    }

    private static Http.Response call(String method, String url, String token, HttpRequest.BodyPublisher body, String contentType) throws IOException {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMinutes(30)).header("User-Agent", Http.USER_AGENT);
        String[] h = auth(token);
        for (int i = 0; i + 1 < h.length; i += 2) b.header(h[i], h[i + 1]);
        if (contentType != null) b.header("Content-Type", contentType);
        b.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : body);
        try {
            HttpResponse<String> r = Http.CLIENT.send(b.build(), HttpResponse.BodyHandlers.ofString());
            return new Http.Response(r.statusCode(), r.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted", e);
        }
    }

    private static IOException fail(String what, Http.Response r) {
        String msg = "";
        try { msg = Json.str(r.json(), "message", ""); } catch (Exception ignored) {}
        if (r.status() == 401) return new IOException(what + ": the GitHub token is wrong or has expired.");
        if (r.status() == 403 || r.status() == 404)
            return new IOException(what + ": the GitHub token can't change " + REPO + ". Give it \"Contents: Read and write\" for that repository.");
        return new IOException(what + " (HTTP " + r.status() + (msg.isBlank() ? "" : ": " + msg) + ")");
    }

    /** The "packs" release, made the first time the owner uploads. Returns its JSON. */
    private static JsonObject release(String token, boolean create) throws IOException {
        Http.Response r = call("GET", API + "/releases/tags/" + TAG, token, null, null);
        if (r.ok()) return r.json();
        if (r.status() != 404 || !create) throw fail("Could not open the packs list", r);
        JsonObject body = new JsonObject();
        body.addProperty("tag_name", TAG);
        body.addProperty("target_commitish", "main");
        body.addProperty("name", "Kusai Packs");
        body.addProperty("body", "Resource packs for KusaiClient. Install them from the Resource Packs page in the launcher.");
        body.addProperty("prerelease", true);
        r = call("POST", API + "/releases", token, HttpRequest.BodyPublishers.ofString(body.toString()), "application/json");
        if (!r.ok()) throw fail("Could not make the packs list", r);
        return r.json();
    }

    /** Check the token works for this repository. */
    public static void testToken(String token) throws IOException {
        Http.Response r = call("GET", API, token, null, null);
        if (!r.ok()) throw fail("GitHub said no", r);
        JsonObject perms = Json.obj(r.json(), "permissions");
        if (perms != null && perms.has("push") && !perms.get("push").getAsBoolean())
            throw new IOException("This GitHub token can read " + REPO + " but can't change it.");
    }

    public static List<Pack> published(String token) throws IOException {
        Http.Response r = call("GET", API + "/releases/tags/" + TAG, token, null, null);
        if (r.status() == 404) return List.of();
        if (!r.ok()) throw fail("Could not load the packs", r);
        return packs(r.json());
    }

    /** Publish a pack for every player. A pack with the same file name is replaced. */
    public static void upload(String token, Path file, String title) throws IOException {
        if (Files.isDirectory(file) || !file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".zip"))
            throw new IOException("Pick a .zip resource pack.");
        if (!isPack(file)) throw new IOException("\"" + file.getFileName() + "\" is not a Minecraft resource pack (there is no pack.mcmeta inside).");
        JsonObject rel = release(token, true);
        String name = file.getFileName().toString().replaceAll("[^A-Za-z0-9._-]", "_");
        for (JsonElement e : Json.arr(rel, "assets")) {
            JsonObject a = e.getAsJsonObject();
            if (name.equalsIgnoreCase(Json.str(a, "name", ""))) {
                Http.Response d = call("DELETE", API + "/releases/assets/" + Json.num(a, "id", 0), token, null, null);
                if (!d.ok() && d.status() != 404) throw fail("Could not replace the old copy", d);
            }
        }
        String uploadUrl = Json.str(rel, "upload_url", "").replaceAll("\\{.*}$", "");
        String url = uploadUrl + "?name=" + Http.enc(name) + (title == null || title.isBlank() ? "" : "&label=" + Http.enc(title.trim()));
        Http.Response r = call("POST", url, token, HttpRequest.BodyPublishers.ofFile(file), "application/zip");
        if (!r.ok()) throw fail("Upload failed", r);
    }

    public static void delete(String token, Pack p) throws IOException {
        Http.Response r = call("DELETE", API + "/releases/assets/" + p.id(), token, null, null);
        if (!r.ok() && r.status() != 404) throw fail("Could not delete the pack", r);
    }
}
