package dev.aurora.launcher.core;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

public class Account {
    public enum Type { MICROSOFT, OFFLINE }

    public Type type;
    public String username;
    public String uuid;
    // Microsoft only
    public String accessToken;
    public String refreshToken;
    public long expiresAt;
    public String skinUrl;
    // Cosmetics / avatar
    public String localSkin;      // path to a skin PNG used in-game for this account (offline, or local override)
    public String skinModel = "classic"; // classic | slim
    public String avatarImage;    // optional custom profile picture for the launcher

    public static Account offline(String name) {
        Account a = new Account();
        a.type = Type.OFFLINE;
        a.username = name;
        a.uuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8)).toString();
        a.accessToken = "0";
        return a;
    }

    public boolean premium() { return type == Type.MICROSOFT; }

    public String label() {
        return username + (premium() ? "  (Premium)" : "  (Cracked)");
    }

    @Override
    public String toString() { return label(); }
}
