package dev.aurora.launcher.game;

import com.google.gson.JsonObject;
import dev.aurora.launcher.core.Http;
import dev.aurora.launcher.core.Json;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** The list of every Minecraft version Mojang publishes. */
public final class VersionManifest {
    private VersionManifest() {}

    public static final String URL = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";

    public record Entry(String id, String type, String url, String sha1, String releaseTime) {
        @Override public String toString() {
            return switch (type) {
                case "release" -> id;
                case "snapshot" -> id + "  (snapshot)";
                default -> id + "  (" + type.replace('_', ' ') + ")";
            };
        }
    }

    private static List<Entry> cache;
    private static String latestRelease;

    public static synchronized List<Entry> all() throws IOException {
        if (cache == null) {
            JsonObject j = Http.getJson(URL).getAsJsonObject();
            latestRelease = Json.str(Json.obj(j, "latest"), "release");
            List<Entry> list = new ArrayList<>();
            for (var e : Json.arr(j, "versions")) {
                JsonObject o = e.getAsJsonObject();
                list.add(new Entry(Json.str(o, "id"), Json.str(o, "type"), Json.str(o, "url"), Json.str(o, "sha1"), Json.str(o, "releaseTime")));
            }
            cache = list;
        }
        return cache;
    }

    public static String latestRelease() throws IOException {
        all();
        return latestRelease;
    }

    public static Entry find(String id) throws IOException {
        for (Entry e : all()) if (e.id().equals(id)) return e;
        throw new IOException("Unknown Minecraft version: " + id);
    }
}
