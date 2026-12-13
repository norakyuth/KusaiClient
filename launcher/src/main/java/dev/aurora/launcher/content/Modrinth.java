package dev.aurora.launcher.content;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.aurora.launcher.core.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class Modrinth implements ContentSource {
    public static final String API = "https://api.modrinth.com/v2";
    public static final Modrinth INSTANCE = new Modrinth();

    @Override public String name() { return "Modrinth"; }
    @Override public String toString() { return name(); }

    @Override
    public List<Project> search(ContentType type, String query, Instance target, int offset) throws IOException {
        JsonArray facets = new JsonArray();
        facets.add(single("project_type:" + type.modrinthType));
        if (target != null && type != ContentType.MODPACK) facets.add(single("versions:" + target.mcVersion));
        if (type == ContentType.MOD || type == ContentType.MODPACK) facets.add(single("categories:fabric"));
        if (type == ContentType.SHADER) facets.add(single("categories:iris"));
        String url = API + "/search?limit=30&offset=" + offset + "&index=" + (query.isBlank() ? "downloads" : "relevance")
                + "&query=" + Http.enc(query) + "&facets=" + Http.enc(facets.toString());
        JsonObject res = Http.getJson(url).getAsJsonObject();
        List<Project> out = new ArrayList<>();
        for (JsonElement e : Json.arr(res, "hits")) {
            JsonObject h = e.getAsJsonObject();
            String slug = Json.str(h, "slug");
            out.add(new Project("Modrinth", Json.str(h, "project_id"), slug, Json.str(h, "title"), Json.str(h, "description", ""),
                    Json.str(h, "author", ""), Json.str(h, "icon_url"), Json.num(h, "downloads", 0), type,
                    "https://modrinth.com/" + type.modrinthType + "/" + slug));
        }
        return out;
    }

    private static JsonArray single(String s) {
        JsonArray a = new JsonArray();
        a.add(s);
        return a;
    }

    /** Newest version of a project compatible with the instance, or null. */
    public JsonObject bestVersion(String idOrSlug, Instance inst, ContentType type) throws IOException {
        StringBuilder url = new StringBuilder(API + "/project/" + Http.enc(idOrSlug) + "/version?game_versions=" + Http.enc("[\"" + inst.mcVersion + "\"]"));
        if (type == ContentType.MOD) url.append("&loaders=").append(Http.enc("[\"fabric\"]"));
        if (type == ContentType.SHADER) url.append("&loaders=").append(Http.enc("[\"iris\"]"));
        JsonArray versions = Http.getJson(url.toString()).getAsJsonArray();
        JsonObject fallback = null;
        for (JsonElement e : versions) {
            JsonObject v = e.getAsJsonObject();
            if ("release".equals(Json.str(v, "version_type"))) return v;
            if (fallback == null) fallback = v;
        }
        return fallback;
    }

    public static JsonObject primaryFile(JsonObject version) {
        JsonArray files = Json.arr(version, "files");
        for (JsonElement f : files) if (f.getAsJsonObject().get("primary").getAsBoolean()) return f.getAsJsonObject();
        return files.isEmpty() ? null : files.get(0).getAsJsonObject();
    }

    @Override
    public Instance install(Project project, Instance target, Progress p) throws IOException {
        if (project.type() == ContentType.MODPACK) return installModpack(project, p);
        if (project.type() == ContentType.MOD && !target.fabric())
            throw new IOException("Mods need a Fabric profile. Edit \"" + target.name + "\" and set the loader to Fabric.");
        installProject(project.id(), project.type(), target, p, new HashSet<>());
        if (project.type() == ContentType.SHADER) ClientContent.ensureShaderSupport(target, p);
        return null;
    }

    /** Installs a project plus its required dependencies. Returns the file name, or null if not available. */
    public String installProject(String idOrSlug, ContentType type, Instance inst, Progress p, Set<String> visited) throws IOException {
        if (!visited.add(idOrSlug)) return null;
        JsonObject v = bestVersion(idOrSlug, inst, type);
        if (v == null) throw new IOException("No version available for Minecraft " + inst.mcVersion + (type == ContentType.MOD ? " (Fabric)" : "") + ".");
        JsonObject file = primaryFile(v);
        if (file == null) throw new IOException("This project has no downloadable file.");
        String name = Json.str(file, "filename");
        p.status("Installing " + name + "…");
        Path dest = Dirs.ensure(inst.dir().resolve(type.folder)).resolve(name);
        Http.download(new Http.Download(Json.str(file, "url"), dest, Json.str(Json.obj(file, "hashes"), "sha1"), Json.num(file, "size", -1)));
        p.log("Installed " + name);
        if (type == ContentType.MOD) {
            for (JsonElement d : Json.arr(v, "dependencies")) {
                JsonObject dep = d.getAsJsonObject();
                String pid = Json.str(dep, "project_id");
                if ("required".equals(Json.str(dep, "dependency_type")) && pid != null) {
                    try {
                        installProject(pid, ContentType.MOD, inst, p, visited);
                    } catch (IOException ex) {
                        p.log("Could not install a dependency: " + ex.getMessage());
                    }
                }
            }
        }
        return name;
    }

    private Instance installModpack(Project project, Progress p) throws IOException {
        p.status("Reading modpack…");
        JsonArray versions = Http.getJson(API + "/project/" + project.id() + "/version?loaders=" + Http.enc("[\"fabric\"]")).getAsJsonArray();
        if (versions.isEmpty()) throw new IOException("This modpack has no Fabric version. Aurora supports Fabric and Vanilla modpacks.");
        JsonObject file = primaryFile(versions.get(0).getAsJsonObject());
        Path mrpack = Dirs.cache().resolve(Json.str(file, "filename"));
        Http.download(new Http.Download(Json.str(file, "url"), mrpack, Json.str(Json.obj(file, "hashes"), "sha1"), -1));
        return Modpacks.installMrpack(mrpack, project.title(), p);
    }
}
