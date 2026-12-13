package dev.kusai.launcher.content;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.kusai.launcher.core.*;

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
        // Only show things made for the profile's Minecraft version (modpacks too).
        if (target != null) facets.add(single("versions:" + target.mcVersion));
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
        if (project.type() == ContentType.MODPACK) return installModpack(project, target, p);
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

    private Instance installModpack(Project project, Instance target, Progress p) throws IOException {
        p.status("Reading modpack…");
        JsonArray versions = null;
        if (target != null) {
            versions = Http.getJson(API + "/project/" + project.id() + "/version?loaders=" + Http.enc("[\"fabric\"]")
                    + "&game_versions=" + Http.enc("[\"" + target.mcVersion + "\"]")).getAsJsonArray();
        }
        if (versions == null || versions.isEmpty())
            versions = Http.getJson(API + "/project/" + project.id() + "/version?loaders=" + Http.enc("[\"fabric\"]")).getAsJsonArray();
        if (versions.isEmpty()) throw new IOException("This modpack has no Fabric version. Kusai supports Fabric and Vanilla modpacks.");
        JsonObject file = primaryFile(versions.get(0).getAsJsonObject());
        Path mrpack = Dirs.cache().resolve(Json.str(file, "filename"));
        Http.download(new Http.Download(Json.str(file, "url"), mrpack, Json.str(Json.obj(file, "hashes"), "sha1"), -1));
        return Modpacks.installMrpack(mrpack, project.title(), p);
    }

    @Override
    public ProjectDetails details(Project project) throws IOException {
        JsonObject pr = Http.getJson(API + "/project/" + Http.enc(project.id())).getAsJsonObject();
        List<ProjectDetails.Member> members = new ArrayList<>();
        try {
            for (JsonElement e : Http.getJson(API + "/project/" + Http.enc(project.id()) + "/members").getAsJsonArray()) {
                JsonObject m = e.getAsJsonObject(), u = Json.obj(m, "user");
                members.add(new ProjectDetails.Member(Json.str(u, "username", "?"), Json.str(m, "role", ""), Json.str(u, "avatar_url")));
            }
        } catch (IOException ignored) {}
        List<ProjectDetails.Picture> gallery = new ArrayList<>();
        for (JsonElement e : Json.arr(pr, "gallery")) {
            JsonObject g = e.getAsJsonObject();
            gallery.add(new ProjectDetails.Picture(Json.str(g, "url"), Json.str(g, "title", "")));
        }
        List<ProjectDetails.Version> versions = new ArrayList<>();
        try {
            JsonArray all = Http.getJson(API + "/project/" + Http.enc(project.id()) + "/version").getAsJsonArray();
            int i = 0;
            for (JsonElement e : all) {
                if (i++ >= 300) break;
                JsonObject v = e.getAsJsonObject();
                versions.add(new ProjectDetails.Version(Json.str(v, "name", ""), Json.str(v, "version_number", ""),
                        strings(Json.arr(v, "game_versions")), strings(Json.arr(v, "loaders")),
                        Json.str(v, "date_published", ""), Json.str(v, "version_type", "release"), Json.num(v, "downloads", 0),
                        i <= 40 ? Markdown.toHtml(Json.str(v, "changelog", "")) : ""));
            }
        } catch (IOException ignored) {}
        return new ProjectDetails(Markdown.toHtml(Json.str(pr, "body", project.description())), Json.num(pr, "downloads", project.downloads()),
                strings(Json.arr(pr, "loaders")), strings(Json.arr(pr, "game_versions")), members, gallery, versions,
                Json.obj(pr, "license") == null ? null : Json.str(Json.obj(pr, "license"), "id"),
                Json.str(pr, "source_url"), Json.str(pr, "issues_url"), Json.str(pr, "updated", ""));
    }

    static List<String> strings(JsonArray a) {
        List<String> out = new ArrayList<>();
        if (a != null) for (JsonElement e : a) if (!e.isJsonNull()) out.add(e.getAsString());
        return out;
    }
}
