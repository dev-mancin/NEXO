package com.nexo.app.util;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import retrofit2.Response;

public final class Net {
    private Net() {}

    /** Extrae un mensaje legible del error devuelto por Supabase (PostgREST / Auth). */
    public static String error(Response<?> r) {
        try {
            String raw = r.errorBody() != null ? r.errorBody().string() : "";
            JsonObject o = new JsonParser().parse(raw).getAsJsonObject();
            for (String k : new String[]{"message", "msg", "error_description", "hint", "error"}) {
                if (o.has(k) && !o.get(k).isJsonNull()) return traducir(o.get(k).getAsString(), r.code());
            }
        } catch (Exception ignored) {}
        return traducir("", r.code());
    }

    private static String traducir(String msg, int code) {
        String low = msg.toLowerCase();
        if (low.contains("invalid totp") || low.contains("invalid mfa")) return "Código incorrecto o vencido. Escribe el código actual de tu app Authenticator";
        if (low.contains("enroll is disabled") || (low.contains("mfa") && low.contains("disabled"))) return "La verificación en dos pasos no está activada en el servidor";
        if (msg.contains("Invalid login credentials")) return "Correo o contraseña incorrectos";
        if (msg.contains("expired or is invalid") || msg.contains("Token has expired")) return "Código incorrecto o vencido. Pide uno nuevo";
        if (msg.contains("different from the old")) return "La nueva contraseña debe ser distinta a la anterior";
        if (msg.contains("Email not confirmed")) return "Confirma tu correo antes de ingresar (revisa tu bandeja y spam)";
        if (msg.contains("already registered")) return "Ese correo ya está registrado";
        if (msg.contains("at least")) return "La contraseña debe tener al menos 6 caracteres";
        if (msg.toLowerCase().contains("rate limit")) return "Límite de correos alcanzado. Intenta de nuevo en un rato";
        if (msg.toLowerCase().contains("invalid format") || msg.toLowerCase().contains("invalid email")) return "Correo no válido";
        if (msg.contains("row-level security") || code == 403) return "No tienes permiso para esta acción";
        if (msg.contains("violates foreign key")) return "No se puede eliminar: tiene registros asociados";
        if (!msg.isEmpty()) return msg;
        return code == 401 ? "Sesión expirada, vuelve a ingresar" : "Error del servidor (" + code + ")";
    }
}
