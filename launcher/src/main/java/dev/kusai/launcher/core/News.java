package dev.kusai.launcher.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.kusai.launcher.Main;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;

/**
 * What players see when they open the launcher:
 * <ul>
 *   <li>the owner's announcement (written on the owner website, kept in news/announce.json on GitHub), and</li>
 *   <li>"New update available" when the download on GitHub is newer than this launcher.</li>
 * </ul>
 */
public final class News {
    private News() {}

    private static final String REPO = "norakyuth/KusaiClient";
    public static final String SITE = "https://norakyuth.github.io/KusaiClient/";
    private static final String ANNOUNCE = "https://raw.githubusercontent.com/" + REPO + "/main/news/announce.json";

    /** An announcement from the owner. id changes every time the owner posts a new one. */
    public record Announcement(String id, String title, String message, String date) {}

    /** What to show now. Any part can be null. */
    public record Result(Announcement announcement, String updateVersion) {
        public boolean isEmpty() { return announcement == null && updateVersion == null; }
    }

    /** When this launcher was built (from kusai-build.txt), or null when unknown. */
    public static Instant buildTime() {
        try (InputStream in = News.class.getResourceAsStream("/kusai-build.txt")) {
            return in == null ? null : Instant.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8).trim());
        } catch (Exception e) {
            return null;
        }
    }

    /** Check GitHub. Never throws: with no internet there is simply nothing to show. */
    public static Result check() {
        Announcement a = null;
        String latest = "v" + Main.VERSION;
        try {
            Http.Response r = Http.get(ANNOUNCE + "?t=" + System.currentTimeMillis() / 60000);
            if (r.ok()) {
                JsonObject o = r.json();
                latest = Json.str(o, "latest", latest);
                String id = Json.str(o, "id", "");
                String msg = Json.str(o, "message", "");
                if (!id.isBlank() && !msg.isBlank() && !id.equals(Settings.get().lastAnnouncement))
                    a = new Announcement(id, Json.str(o, "title", "KusaiClient"), msg, Json.str(o, "date", ""));
            }
        } catch (Exception ignored) {}
        return new Result(a, newerBuild(latest));
    }

    /**
     * The version to download when GitHub has a newer KusaiClient than this one: either a different
     * version number, or the same number rebuilt after this launcher was made. Otherwise null.
     */
    private static String newerBuild(String latest) {
        try {
            if (!latest.equalsIgnoreCase("v" + Main.VERSION)) {
                return compare(latest.replaceFirst("^v", ""), Main.VERSION) > 0 ? latest : null;
            }
            Instant built = buildTime();
            if (built == null) return null;
            JsonObject rel = Http.getJson("https://api.github.com/repos/" + REPO + "/releases/tags/" + latest,
                    "Accept", "application/vnd.github+json").getAsJsonObject();
            for (JsonElement e : Json.arr(rel, "assets")) {
                JsonObject asset = e.getAsJsonObject();
                if (!"KusaiClient.jar".equals(Json.str(asset, "name"))) continue;
                Instant uploaded = Instant.parse(Json.str(asset, "updated_at", "1970-01-01T00:00:00Z"));
                // A release upload happens a few minutes after its own build: only count clearly newer ones.
                if (uploaded.isAfter(built.plus(Duration.ofMinutes(45)))) return latest;
            }
        } catch (Exception ignored) {}
        return null;
    }

    private static int compare(String a, String b) {
        String[] x = a.split("[.-]"), y = b.split("[.-]");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int p = i < x.length ? parse(x[i]) : 0, q = i < y.length ? parse(y[i]) : 0;
            if (p != q) return Integer.compare(p, q);
        }
        return 0;
    }

    private static int parse(String s) {
        try { return Integer.parseInt(s.replaceAll("\\D", "")); } catch (Exception e) { return 0; }
    }

    public static void markSeen(Announcement a) {
        if (a == null) return;
        Settings.get().lastAnnouncement = a.id();
        Settings.get().save();
    }
}
