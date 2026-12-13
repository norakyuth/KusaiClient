package dev.aurora.launcher.game;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.aurora.launcher.core.Json;
import dev.aurora.launcher.core.OS;

import java.util.Map;

/** Evaluates the "rules" blocks in Mojang version files. */
public final class Rules {
    private Rules() {}

    public static boolean allowed(JsonArray rules, Map<String, Boolean> features) {
        if (rules == null || rules.isEmpty()) return true;
        boolean result = false;
        for (JsonElement e : rules) {
            JsonObject r = e.getAsJsonObject();
            if (matches(r, features)) result = "allow".equals(Json.str(r, "action"));
        }
        return result;
    }

    private static boolean matches(JsonObject rule, Map<String, Boolean> features) {
        JsonObject os = Json.obj(rule, "os");
        if (os != null) {
            String name = Json.str(os, "name");
            if (name != null && !name.equals(OS.NAME) && !(name.equals("macos") && OS.mac())) return false;
            String arch = Json.str(os, "arch");
            if (arch != null) {
                boolean is32 = OS.ARCH.equals("x86");
                if (arch.equals("x86") && !is32) return false;
                if ((arch.equals("arm64") || arch.equals("aarch64")) && !OS.ARCH.equals("arm64")) return false;
            }
            String version = Json.str(os, "version");
            if (version != null && !System.getProperty("os.version", "").matches(version)) return false;
        }
        JsonObject f = Json.obj(rule, "features");
        if (f != null) {
            for (var en : f.entrySet()) {
                if (features.getOrDefault(en.getKey(), false) != en.getValue().getAsBoolean()) return false;
            }
        }
        return true;
    }
}
