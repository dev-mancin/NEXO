package com.nexo.app.util;

import android.app.Activity;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.nexo.app.api.RetrofitClient;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Atajos para llamar a Supabase desde Activities y diálogos (no desde Fragments: ahí está BaseFragment.call). */
public final class Api {
    private Api() {}

    public interface Ok<T> { void run(T body); }
    public interface Fail { void run(String msg); }

    /** Ejecuta la llamada y notifica solo si la pantalla sigue viva. */
    public static <T> void run(Call<T> c, Activity act, Ok<T> ok, Fail fail) {
        c.enqueue(new Callback<T>() {
            @Override public void onResponse(Call<T> call, Response<T> r) {
                if (act.isFinishing() || act.isDestroyed()) return;
                if (r.isSuccessful()) ok.run(r.body()); else fail.run(Net.error(r));
            }
            @Override public void onFailure(Call<T> call, Throwable t) {
                if (act.isFinishing() || act.isDestroyed()) return;
                if (t instanceof java.io.EOFException || t.getCause() instanceof java.io.EOFException) { ok.run(null); return; }   // respuesta vacía
                fail.run("Sin conexión. Revisa tu internet.");
            }
        });
    }

    public static Call<JsonElement> rpc(String nombre, JsonObject body) {
        return RetrofitClient.getApi().rpc("rest/v1/rpc/" + nombre, body == null ? new JsonObject() : body);
    }

    /** GET de una ruta REST relativa, p. ej. "rest/v1/cajas?select=*&order=abierta_en.desc". */
    public static Call<com.google.gson.JsonArray> get(String ruta) {
        return RetrofitClient.getApi().tabla(ruta);
    }

    public static String enc(String s) {
        try { return java.net.URLEncoder.encode(s, "UTF-8"); } catch (Exception e) { return s; }
    }
}
