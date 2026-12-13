package dev.kusai.launcher.content;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.kusai.launcher.core.*;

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
        if (target != null) url.append("&gameVersion=").append(Http.enc(target.mcVersion));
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
        if (inst != null) url.append("&gameVersion=").append(Http.enc(inst.mcVersion));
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

    private static final String[] LOADER_NAMES = {"Any", "Forge", "Cauldron", "LiteLoader", "Fabric", "Quilt", "NeoForge"};

    @Override
    public ProjectDetails details(Project project) throws IOException {
        JsonObject m = Json.obj(Http.getJson(API + "/mods/" + project.id(), auth()).getAsJsonObject(), "data");
        String body = "";
        try { body = Json.str(Http.getJson(API + "/mods/" + project.id() + "/description", auth()).getAsJsonObject(), "data", ""); } catch (IOException ignored) {}
        List<ProjectDetails.Member> members = new ArrayList<>();
        for (JsonElement e : Json.arr(m, "authors")) members.add(new ProjectDetails.Member(Json.str(e.getAsJsonObject(), "name", "?"), "Author", null));
        List<ProjectDetails.Picture> gallery = new ArrayList<>();
        for (JsonElement e : Json.arr(m, "screenshots")) {
            JsonObject g = e.getAsJsonObject();
            gallery.add(new ProjectDetails.Picture(Json.str(g, "url"), Json.str(g, "title", "")));
        }
        Set<String> loaders = new LinkedHashSet<>();
        Set<String> games = new TreeSet<>(McVersions::compare);
        for (JsonElement e : Json.arr(m, "latestFilesIndexes")) {
            JsonObject f = e.getAsJsonObject();
            games.add(Json.str(f, "gameVersion", ""));
            int l = (int) Json.num(f, "modLoader", 0);
            if (l > 0 && l < LOADER_NAMES.length) loaders.add(LOADER_NAMES[l].toLowerCase(Locale.ROOT));
        }
        games.remove("");
        List<ProjectDetails.Version> versions = new ArrayList<>();
        try {
            for (JsonElement e : Json.arr(Http.getJson(API + "/mods/" + project.id() + "/files?pageSize=50", auth()).getAsJsonObject(), "data")) {
                JsonObject f = e.getAsJsonObject();
                List<String> gv = new ArrayList<>(), ld = new ArrayList<>();
                for (JsonElement x : Json.arr(f, "gameVersions")) {
                    String s = x.getAsString();
                    if (Character.isDigit(s.charAt(0))) gv.add(s); else ld.add(s.toLowerCase(Locale.ROOT));
                }
                long rt = Json.num(f, "releaseType", 1);
                versions.add(new ProjectDetails.Version(Json.str(f, "displayName", ""), Json.str(f, "fileName", ""), gv, ld,
                        Json.str(f, "fileDate", ""), rt == 1 ? "release" : rt == 2 ? "beta" : "alpha", Json.num(f, "downloadCount", 0), ""));
            }
        } catch (IOException ignored) {}
        JsonObject links = Json.obj(m, "links");
        return new ProjectDetails(Markdown.cleanHtml(body), Json.num(m, "downloadCount", project.downloads()), new ArrayList<>(loaders),
                new ArrayList<>(games), members, gallery, versions, null,
                links == null ? null : Json.str(links, "sourceUrl"), links == null ? null : Json.str(links, "issuesUrl"), Json.str(m, "dateModified", ""));
    }

}
