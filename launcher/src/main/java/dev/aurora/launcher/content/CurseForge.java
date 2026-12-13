package dev.aurora.launcher.content;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.aurora.launcher.core.*;

import java.io.IOException;
import java.nio.file.Path;
import java.util.*;

/** CurseForge needs a free API key from console.curseforge.com (Settings → CurseForge). */
public class CurseForge implements ContentSource {
    public static final String API = "https://api.curseforge.com/v1";
    public static final CurseForge INSTANCE = new CurseForge();
    private static final int MINECRAFT = 432, FABRIC = 4;

    @Override public String name() { return "CurseForge"; }
    @Override public String toString() { return name(); }

    private String[] auth() throws IOException {
        String key = Settings.get().curseforgeApiKey;
        if (key == null || key.isBlank()) throw new IOException("CurseForge needs a free API key. Add it in Settings → CurseForge, or use Modrinth.");
        return new String[]{"x-api-key", key.trim(), "Accept", "application/json"};
    }

    @Override
    public List<Project> search(ContentType type, String query, Instance target, int offset) throws IOException {
        StringBuilder url = new StringBuilder(API + "/mods/search?gameId=" + MINECRAFT + "&classId=" + type.curseforgeClass
                + "&pageSize=30&index=" + offset + "&sortOrder=desc&sortField=" + (query.isBlank() ? 6 : 1)
                + "&searchFilter=" + Http.enc(query));
        if (target != null && type != ContentType.MODPACK) url.append("&gameVersion=").append(Http.enc(target.mcVersion));
        if (type == ContentType.MOD || type == ContentType.MODPACK) url.append("&modLoaderType=").append(FABRIC);
        JsonObject res = Http.getJson(url.toString(), auth()).getAsJsonObject();
        List<Project> out = new ArrayList<>();
        for (JsonElement e : Json.arr(res, "data")) {
            JsonObject m = e.getAsJsonObject();
            JsonArray authors = Json.arr(m, "authors");
            String author = authors.isEmpty() ? "" : Json.str(authors.get(0).getAsJsonObject(), "name");
            out.add(new Project("CurseForge", Json.str(m, "id"), Json.str(m, "slug"), Json.str(m, "name"), Json.str(m, "summary", ""),
                    author, Json.str(Json.obj(m, "logo"), "thumbnailUrl"), Json.num(m, "downloadCount", 0), type,
                    Json.str(Json.obj(m, "links"), "websiteUrl")));
        }
        return out;
    }

    private JsonObject bestFile(String modId, Instance inst, ContentType type) throws IOException {
        StringBuilder url = new StringBuilder(API + "/mods/" + modId + "/files?pageSize=50");
        if (inst != null && type != ContentType.MODPACK) url.append("&gameVersion=").append(Http.enc(inst.mcVersion));
        if (type == ContentType.MOD || type == ContentType.MODPACK) url.append("&modLoaderType=").append(FABRIC);
        JsonArray files = Json.arr(Http.getJson(url.toString(), auth()).getAsJsonObject(), "data");
        JsonObject fallback = null;
        for (JsonElement e : files) {
            JsonObject f = e.getAsJsonObject();
            if (Json.num(f, "releaseType", 1) == 1) return f;
            if (fallback == null) fallback = f;
        }
        return fallback;
    }

    @Override
    public Instance install(Project project, Instance target, Progress p) throws IOException {
        if (project.type() == ContentType.MOD && !target.fabric())
            throw new IOException("Mods need a Fabric profile. Edit \"" + target.name + "\" and set the loader to Fabric.");
        JsonObject f = bestFile(project.id(), target, project.type());
        if (f == null) throw new IOException("No compatible file for this version.");
        if (project.type() == ContentType.MODPACK) {
            Path zip = Dirs.cache().resolve(Json.str(f, "fileName"));
            download(f, zip);
            return Modpacks.installCurseForgeZip(zip, project.title(), p);
        }
        installFile(f, project.type(), target, p, new HashSet<>());
        if (project.type() == ContentType.SHADER) ClientContent.ensureShaderSupport(target, p);
        return null;
    }

    private void installFile(JsonObject f, ContentType type, Instance inst, Progress p, Set<String> visited) throws IOException {
        String name = Json.str(f, "fileName");
        p.status("Installing " + name + "…");
        download(f, Dirs.ensure(inst.dir().resolve(type.folder)).resolve(name));
        p.log("Installed " + name);
        for (JsonElement d : Json.arr(f, "dependencies")) {
            JsonObject dep = d.getAsJsonObject();
            String id = Json.str(dep, "modId");
            if (Json.num(dep, "relationType", 0) == 3 && visited.add(id)) {
                JsonObject df = bestFile(id, inst, ContentType.MOD);
                if (df != null) installFile(df, ContentType.MOD, inst, p, visited);
            }
        }
    }

    private void download(JsonObject f, Path dest) throws IOException {
        String url = Json.str(f, "downloadUrl");
        if (url == null) {
            // Some authors block third-party downloads; this endpoint still answers for most files.
            JsonObject r = Http.getJson(API + "/mods/" + Json.str(f, "modId") + "/files/" + Json.str(f, "id") + "/download-url", auth()).getAsJsonObject();
            url = Json.str(r, "data");
        }
        if (url == null) throw new IOException("The author of " + Json.str(f, "fileName") + " only allows downloads on the CurseForge website.");
        String sha1 = null;
        for (JsonElement h : Json.arr(f, "hashes")) if (Json.num(h.getAsJsonObject(), "algo", 0) == 1) sha1 = Json.str(h.getAsJsonObject(), "value");
        Http.download(new Http.Download(url, dest, sha1, Json.num(f, "fileLength", -1)));
    }

    /** Used for CurseForge modpacks: download one specific file into the right folder of the instance. */
    public void downloadFile(String projectId, String fileId, Path instanceDir, Progress p) throws IOException {
        JsonObject f = Json.obj(Http.getJson(API + "/mods/" + projectId + "/files/" + fileId, auth()).getAsJsonObject(), "data");
        String name = Json.str(f, "fileName");
        String folder = "mods";
        if (!name.endsWith(".jar")) {
            long cls = Json.num(Json.obj(Http.getJson(API + "/mods/" + projectId, auth()).getAsJsonObject(), "data"), "classId", 6);
            folder = cls == 12 ? "resourcepacks" : cls == 6552 ? "shaderpacks" : "mods";
        }
        p.status("Installing " + name + "\u2026");
        download(f, Dirs.ensure(instanceDir.resolve(folder)).resolve(name));
    }
}
