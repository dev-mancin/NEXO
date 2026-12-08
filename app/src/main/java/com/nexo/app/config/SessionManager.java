package com.nexo.app.config;

import android.content.Context;
import android.content.SharedPreferences;

import com.nexo.app.models.Perfil;

/** Sesión persistida: tokens, perfil/rol y preferencia de tema (claro/oscuro). */
public class SessionManager {
    private static final String PREF = "NexoSession";
    private final SharedPreferences p;

    public SessionManager(Context ctx) {
        p = ctx.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public void saveTokens(String access, String refresh, String userId) {
        SharedPreferences.Editor e = p.edit().putString("access", access).putString("refresh", refresh);
        if (userId != null) e.putString("uid", userId);
        e.apply();
    }

    public void saveProfile(Perfil perfil) {
        p.edit().putString("rol", perfil.rol).putString("nombre", perfil.nombre).putString("email", perfil.email).apply();
    }

    /** Guarda lo que devuelve la función mi_estado(): rol, negocio, banderas. */
    public void saveEstado(com.google.gson.JsonObject e) {
        com.google.gson.JsonObject n = e.has("negocio") && e.get("negocio").isJsonObject() ? e.getAsJsonObject("negocio") : null;
        p.edit().putString("rol", com.nexo.app.util.J.s(e, "rol")).putString("nombre", com.nexo.app.util.J.s(e, "nombre"))
                .putString("email", com.nexo.app.util.J.s(e, "email")).putString("uid", com.nexo.app.util.J.s(e, "id"))
                .putBoolean("super", com.nexo.app.util.J.b(e, "es_superadmin"))
                .putString("neg_id", n == null ? "" : com.nexo.app.util.J.s(n, "id"))
                .putString("neg_nombre", n == null ? "" : com.nexo.app.util.J.s(n, "nombre"))
                .putString("neg_estado", n == null ? "" : com.nexo.app.util.J.s(n, "estado")).apply();
    }

    public boolean isSuper() { return p.getBoolean("super", false); }
    public String getNegocioId() { return p.getString("neg_id", ""); }
    public String getNegocioNombre() { return p.getString("neg_nombre", ""); }
    public boolean tieneNegocio() { return !getNegocioId().isEmpty(); }
    /** El administrador de la plataforma ve el panel general; puede alternar a su propio negocio. */
    public boolean isPlataforma() { return isSuper() && (p.getBoolean("plat", true) || !tieneNegocio()); }
    public void setPlataforma(boolean on) { p.edit().putBoolean("plat", on).apply(); }
    public long getVisto() { return p.getLong("visto", 0L); }
    public void setVisto(long t) { p.edit().putLong("visto", t).apply(); }
    public int getVersionAvisada() { return p.getInt("ver_avisada", 0); }
    public void setVersionAvisada(int v) { p.edit().putInt("ver_avisada", v).apply(); }

    /** Nivel de autenticación del token actual: "aal1" o "aal2" (tras verificar el código del Authenticator). */
    public String getAal() {
        try {
            String t = getToken();
            String payload = t.split("[.]")[1];
            String json = new String(android.util.Base64.decode(payload, android.util.Base64.URL_SAFE | android.util.Base64.NO_PADDING | android.util.Base64.NO_WRAP), "UTF-8");
            return com.nexo.app.util.J.s(new com.google.gson.JsonParser().parse(json).getAsJsonObject(), "aal");
        } catch (Exception e) { return "aal1"; }
    }

    public boolean isLoggedIn() { return p.getString("access", null) != null && p.getString("refresh", null) != null; }
    public String getToken() { return p.getString("access", null); }
    public String getRefreshToken() { return p.getString("refresh", null); }
    public String getUserId() { return p.getString("uid", null); }
    public String getRol() { return p.getString("rol", Perfil.VENDEDOR); }
    public String getNombre() { return p.getString("nombre", ""); }
    public boolean isAdmin() { return Perfil.ADMIN.equals(getRol()); }
    public boolean hasProfile() { return p.getString("rol", null) != null; }

    /** Modo de tema: 0 = claro, 1 = oscuro, -1 = seguir al sistema (por defecto). */
    public int getThemeMode() { return p.getInt("theme", -1); }
    public void setThemeMode(int mode) { p.edit().putInt("theme", mode).apply(); }

    public void clear() {
        int theme = getThemeMode();
        p.edit().clear().putInt("theme", theme).apply();
    }
}
