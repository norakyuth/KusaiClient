package dev.kusai.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.yggdrasil.YggdrasilAuthenticationService;
import dev.kusai.client.mixin.MinecraftClientAccountAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.SocialInteractionsManager;
import net.minecraft.client.session.ProfileKeys;
import net.minecraft.client.session.Session;
import net.minecraft.client.session.report.AbuseReportContext;
import net.minecraft.client.session.report.ReporterEnvironment;
import net.minecraft.util.Util;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * The accounts saved in the KusaiClient launcher, and switching between them inside the game
 * (no restart needed), the way other clients do it.
 */
public final class Accounts {
    private Accounts() {}

    public record Entry(String name, String uuid, String token, boolean premium, long expiresAt) {
        public boolean expired() { return premium && expiresAt > 0 && expiresAt - 60_000 < System.currentTimeMillis(); }
    }

    /** The launcher keeps settings.json two folders above the game folder (…/.kusai/instances/&lt;profile&gt;). */
    private static Path settingsFile() {
        Path run = MinecraftClient.getInstance().runDirectory.toPath().toAbsolutePath();
        Path p = run.getParent() == null || run.getParent().getParent() == null ? null : run.getParent().getParent().resolve("settings.json");
        return p != null && Files.exists(p) ? p : null;
    }

    public static List<Entry> list() {
        List<Entry> out = new ArrayList<>();
        try {
            Path f = settingsFile();
            if (f == null) return out;
            JsonObject root = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonArray arr = root.has("accounts") ? root.getAsJsonArray("accounts") : new JsonArray();
            for (JsonElement e : arr) {
                JsonObject a = e.getAsJsonObject();
                String name = str(a, "username");
                if (name == null) continue;
                boolean premium = "MICROSOFT".equals(str(a, "type"));
                long exp = a.has("expiresAt") ? a.get("expiresAt").getAsLong() : 0;
                out.add(new Entry(name, str(a, "uuid"), str(a, "accessToken"), premium, exp));
            }
        } catch (Exception e) {
            KusaiClient.LOG.warn("Could not read the launcher's accounts", e);
        }
        return out;
    }

    private static String str(JsonObject o, String k) {
        return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : null;
    }

    public static Entry offline(String name) {
        UUID id = UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
        return new Entry(name, id.toString(), "0", false, 0);
    }

    /** Signs in as this account right away. Must run on the game thread, outside a world. */
    public static void use(Entry e) {
        MinecraftClient c = MinecraftClient.getInstance();
        MinecraftClientAccountAccessor acc = (MinecraftClientAccountAccessor) c;
        UUID uuid;
        try { uuid = UUID.fromString(e.uuid().length() == 32 ? e.uuid().replaceFirst("(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})", "$1-$2-$3-$4-$5") : e.uuid()); }
        catch (Exception ex) { uuid = offline(e.name()).uuid() == null ? UUID.randomUUID() : UUID.fromString(offline(e.name()).uuid()); }
        Session session = new Session(e.name(), uuid, e.premium() ? e.token() : "0", Optional.empty(), Optional.empty());

        UserApiService api = UserApiService.OFFLINE;
        if (e.premium()) {
            try { api = new YggdrasilAuthenticationService(c.getNetworkProxy()).createUserApiService(e.token()); }
            catch (Exception ex) { KusaiClient.LOG.warn("Online services unavailable for {}", e.name(), ex); }
        }
        UserApiService service = api;
        acc.kusai$setSession(session);
        UUID id = uuid;
        acc.kusai$setGameProfileFuture(e.premium()
                ? CompletableFuture.supplyAsync(() -> acc.kusai$getApiServices().sessionService().fetchProfile(id, true), Util.getDownloadWorkerExecutor())
                : CompletableFuture.completedFuture(null));
        acc.kusai$setUserApiService(service);
        acc.kusai$setUserPropertiesFuture(CompletableFuture.supplyAsync(() -> {
            try { return service.fetchProperties(); } catch (Exception ex) { return UserApiService.OFFLINE_PROPERTIES; }
        }, Util.getDownloadWorkerExecutor()));
        acc.kusai$setProfileKeys(e.premium() ? ProfileKeys.create(service, session, c.runDirectory.toPath()) : ProfileKeys.MISSING);
        acc.kusai$setSocialInteractionsManager(new SocialInteractionsManager(c, service));
        acc.kusai$setAbuseReportContext(AbuseReportContext.create(ReporterEnvironment.ofIntegratedServer(), service));
        KusaiClient.LOG.info("Switched account to {} ({})", e.name(), e.premium() ? "premium" : "offline");
    }
}
