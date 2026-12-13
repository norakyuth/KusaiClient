package dev.kusai.launcher.auth;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.kusai.launcher.core.Account;
import dev.kusai.launcher.core.Http;
import dev.kusai.launcher.core.Json;

import java.io.IOException;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Premium login: Microsoft device code -> Xbox Live -> XSTS -> Minecraft services.
 * Needs an Azure application (client) ID that Mojang has approved for the Minecraft API.
 */
public final class MicrosoftAuth {
    private MicrosoftAuth() {}

    /**
     * KusaiClient's own Azure app ID, built in so players never have to set anything up.
     * Fill this in once the app is registered and approved by Mojang for the Minecraft API.
     */
    public static final String BUILT_IN_CLIENT_ID = "";

    /** The app ID to use: the one typed in Settings (advanced), else the built-in one. */
    public static String clientId() {
        String own = dev.kusai.launcher.core.Settings.get().microsoftClientId;
        return own != null && !own.isBlank() ? own.trim() : BUILT_IN_CLIENT_ID;
    }

    public static boolean ready() { return !clientId().isBlank(); }

    private static final String SCOPE = "XboxLive.signin offline_access";
    private static final String MS = "https://login.microsoftonline.com/consumers/oauth2/v2.0/";

    public record DeviceCode(String userCode, String verificationUri, String deviceCode, int interval, long expiresAt) {}

    public static DeviceCode startDeviceCode(String clientId) throws IOException {
        requireClientId(clientId);
        Http.Response r = Http.postForm(MS + "devicecode", Map.of("client_id", clientId, "scope", SCOPE));
        JsonObject j = r.json();
        if (!r.ok()) throw new IOException("Microsoft refused the login request: " + Json.str(j, "error_description", r.body()));
        return new DeviceCode(Json.str(j, "user_code"), Json.str(j, "verification_uri"), Json.str(j, "device_code"),
                (int) Json.num(j, "interval", 5), System.currentTimeMillis() + Json.num(j, "expires_in", 900) * 1000);
    }

    /** Polls until the user finishes signing in in their browser, then logs into Minecraft. */
    public static Account pollAndLogin(String clientId, DeviceCode code, Consumer<String> status) throws IOException {
        int interval = Math.max(code.interval(), 2);
        while (System.currentTimeMillis() < code.expiresAt()) {
            sleep(interval * 1000L);
            Http.Response r = Http.postForm(MS + "token", Map.of(
                    "grant_type", "urn:ietf:params:oauth:grant-type:device_code",
                    "client_id", clientId,
                    "device_code", code.deviceCode()));
            JsonObject j = r.json();
            if (r.ok()) {
                status.accept("Signed in to Microsoft, connecting to Minecraft…");
                return finish(Json.str(j, "access_token"), Json.str(j, "refresh_token"), status);
            }
            String err = Json.str(j, "error", "");
            switch (err) {
                case "authorization_pending" -> {}
                case "slow_down" -> interval += 5;
                case "authorization_declined" -> throw new IOException("Sign-in was cancelled.");
                case "expired_token" -> throw new IOException("The code expired. Please try again.");
                default -> throw new IOException("Microsoft login failed: " + Json.str(j, "error_description", err));
            }
        }
        throw new IOException("The code expired. Please try again.");
    }

    /** Refreshes a saved premium account so it can launch the game. */
    public static void refresh(String clientId, Account acc, Consumer<String> status) throws IOException {
        if (acc.expiresAt - 60_000 > System.currentTimeMillis()) return;
        requireClientId(clientId);
        status.accept("Refreshing Microsoft login…");
        Http.Response r = Http.postForm(MS + "token", Map.of(
                "grant_type", "refresh_token", "client_id", clientId,
                "refresh_token", acc.refreshToken, "scope", SCOPE));
        JsonObject j = r.json();
        if (!r.ok()) throw new IOException("Your Microsoft login expired. Remove the account and sign in again.");
        Account fresh = finish(Json.str(j, "access_token"), Json.str(j, "refresh_token"), status);
        acc.accessToken = fresh.accessToken;
        acc.refreshToken = fresh.refreshToken;
        acc.expiresAt = fresh.expiresAt;
        acc.username = fresh.username;
        acc.uuid = fresh.uuid;
        acc.skinUrl = fresh.skinUrl;
    }

    private static Account finish(String msToken, String refreshToken, Consumer<String> status) throws IOException {
        // Xbox Live
        JsonObject xblReq = new JsonObject();
        JsonObject props = new JsonObject();
        props.addProperty("AuthMethod", "RPS");
        props.addProperty("SiteName", "user.auth.xboxlive.com");
        props.addProperty("RpsTicket", "d=" + msToken);
        xblReq.add("Properties", props);
        xblReq.addProperty("RelyingParty", "http://auth.xboxlive.com");
        xblReq.addProperty("TokenType", "JWT");
        Http.Response xbl = Http.postJson("https://user.auth.xboxlive.com/user/authenticate", xblReq.toString());
        if (!xbl.ok()) throw new IOException("Xbox Live login failed (HTTP " + xbl.status() + ")");
        String xblToken = Json.str(xbl.json(), "Token");

        // XSTS
        JsonObject xstsReq = new JsonObject();
        JsonObject xp = new JsonObject();
        xp.addProperty("SandboxId", "RETAIL");
        JsonArray tokens = new JsonArray();
        tokens.add(xblToken);
        xp.add("UserTokens", tokens);
        xstsReq.add("Properties", xp);
        xstsReq.addProperty("RelyingParty", "rp://api.minecraftservices.com/");
        xstsReq.addProperty("TokenType", "JWT");
        Http.Response xsts = Http.postJson("https://xsts.auth.xboxlive.com/xsts/authorize", xstsReq.toString());
        JsonObject xj = xsts.json();
        if (!xsts.ok()) {
            long code = Json.num(xj, "XErr", 0);
            String why = code == 2148916233L ? "This Microsoft account has no Xbox profile. Sign in once at minecraft.net first."
                    : code == 2148916238L ? "This is a child account. It must be added to a Microsoft Family by an adult."
                    : "Xbox login failed (" + code + ")";
            throw new IOException(why);
        }
        String xstsToken = Json.str(xj, "Token");
        String uhs = Json.obj(xj, "DisplayClaims").getAsJsonArray("xui").get(0).getAsJsonObject().get("uhs").getAsString();

        // Minecraft
        status.accept("Logging in to Minecraft…");
        JsonObject mcReq = new JsonObject();
        mcReq.addProperty("identityToken", "XBL3.0 x=" + uhs + ";" + xstsToken);
        Http.Response mc = Http.postJson("https://api.minecraftservices.com/authentication/login_with_xbox", mcReq.toString());
        if (!mc.ok()) {
            if (mc.status() == 403) throw new IOException("Minecraft refused this app. Your Azure app ID must be approved by Mojang (see Settings for the link).");
            throw new IOException("Minecraft login failed (HTTP " + mc.status() + ")");
        }
        JsonObject mj = mc.json();
        String mcToken = Json.str(mj, "access_token");
        long expires = System.currentTimeMillis() + Json.num(mj, "expires_in", 86400) * 1000;

        Account acc = new Account();
        acc.type = Account.Type.MICROSOFT;
        acc.accessToken = mcToken;
        acc.refreshToken = refreshToken;
        acc.expiresAt = expires;
        loadProfile(acc);
        return acc;
    }

    /** Reads name, UUID and current skin. Fails if the account doesn't own Minecraft. */
    public static void loadProfile(Account acc) throws IOException {
        Http.Response p = Http.get("https://api.minecraftservices.com/minecraft/profile", "Authorization", "Bearer " + acc.accessToken);
        if (p.status() == 404) throw new IOException("This Microsoft account doesn't own Minecraft Java Edition.");
        if (!p.ok()) throw new IOException("Could not read your Minecraft profile (HTTP " + p.status() + ")");
        JsonObject pj = p.json();
        acc.username = Json.str(pj, "name");
        String id = Json.str(pj, "id");
        acc.uuid = id.replaceFirst("(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})", "$1-$2-$3-$4-$5");
        for (var s : Json.arr(pj, "skins")) {
            JsonObject so = s.getAsJsonObject();
            if ("ACTIVE".equals(Json.str(so, "state"))) {
                acc.skinUrl = Json.str(so, "url");
                acc.skinModel = "SLIM".equalsIgnoreCase(Json.str(so, "variant")) ? "slim" : "classic";
            }
        }
    }

    /** Changes the real skin on a premium account (everyone on every server sees it). */
    public static void uploadSkin(Account acc, byte[] png, boolean slim) throws IOException {
        Http.Response r = Http.postMultipart("https://api.minecraftservices.com/minecraft/profile/skins",
                Map.of("variant", slim ? "slim" : "classic"), "file", "skin.png", png,
                "Authorization", "Bearer " + acc.accessToken);
        if (!r.ok()) throw new IOException("Skin upload failed (HTTP " + r.status() + "): " + r.body());
        loadProfile(acc);
    }

    private static void requireClientId(String clientId) throws IOException {
        if (clientId == null || clientId.isBlank())
            throw new IOException("Premium login needs a Microsoft app ID. Open Settings → Microsoft Login to set it up.");
    }

    private static void sleep(long ms) throws IOException {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IOException("Cancelled"); }
    }
}
