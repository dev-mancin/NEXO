package com.nexo.app.util;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** Lectura segura de JSON (sin NullPointerException si falta un campo). */
public final class J {
    private J() {}

    public static String s(JsonObject o, String k) {
        return o != null && o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : "";
    }

    public static boolean b(JsonObject o, String k) {
        return o != null && o.has(k) && !o.get(k).isJsonNull() && o.get(k).getAsBoolean();
    }

    public static double d(JsonObject o, String k) {
        try { return o != null && o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsDouble() : 0; } catch (Exception e) { return 0; }
    }

    public static int i(JsonObject o, String k) { return (int) d(o, k); }

    public static JsonObject o(JsonElement e) { return e != null && e.isJsonObject() ? e.getAsJsonObject() : null; }

    public static JsonArray a(JsonElement e) { return e != null && e.isJsonArray() ? e.getAsJsonArray() : new JsonArray(); }

    public static JsonObject obj(Object... kv) {
        JsonObject o = new JsonObject();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            String k = (String) kv[i]; Object v = kv[i + 1];
            if (v == null) o.add(k, com.google.gson.JsonNull.INSTANCE);
            else if (v instanceof Boolean) o.addProperty(k, (Boolean) v);
            else if (v instanceof Number) o.addProperty(k, (Number) v);
            else o.addProperty(k, v.toString());
        }
        return o;
    }
}
