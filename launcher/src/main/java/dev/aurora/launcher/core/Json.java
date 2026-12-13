package dev.aurora.launcher.core;

import com.google.gson.*;

public final class Json {
    private Json() {}
    public static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public static String str(JsonObject o, String k) {
        JsonElement e = o == null ? null : o.get(k);
        return e == null || e.isJsonNull() ? null : e.getAsString();
    }

    public static String str(JsonObject o, String k, String def) {
        String s = str(o, k);
        return s == null ? def : s;
    }

    public static long num(JsonObject o, String k, long def) {
        JsonElement e = o == null ? null : o.get(k);
        return e == null || e.isJsonNull() ? def : e.getAsLong();
    }

    public static JsonObject obj(JsonObject o, String k) {
        JsonElement e = o == null ? null : o.get(k);
        return e != null && e.isJsonObject() ? e.getAsJsonObject() : null;
    }

    public static JsonArray arr(JsonObject o, String k) {
        JsonElement e = o == null ? null : o.get(k);
        return e != null && e.isJsonArray() ? e.getAsJsonArray() : new JsonArray();
    }
}
