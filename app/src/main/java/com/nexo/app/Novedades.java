package com.nexo.app;

import android.content.Intent;
import android.net.Uri;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.pm.PackageInfoCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.nexo.app.api.RetrofitClient;
import com.nexo.app.config.SessionManager;
import com.nexo.app.util.Api;
import com.nexo.app.util.J;
import com.nexo.app.util.Ui;
import com.nexo.app.util.Vw;

import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.TimeZone;

/** Campana de novedades (anuncios del administrador de NEXO) y aviso de nueva versión de la app. */
public final class Novedades {
    private Novedades() {}

    private static JsonArray cache = new JsonArray();

    public static String tipo(String t) {
        switch (t) {
            case "actualizacion": return "Actualización";
            case "mantenimiento": return "Mantenimiento";
            case "novedad": return "Novedad";
            default: return "Aviso";
        }
    }

    private static long millis(String iso) {
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US);
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            return f.parse(iso.substring(0, 19)).getTime();
        } catch (Exception e) { return 0; }
    }

    public static int sinLeer() {
        long visto = RetrofitClient.session().getVisto();
        int n = 0;
        for (JsonElement e : cache) if (millis(J.s(e.getAsJsonObject(), "creado_en")) > visto) n++;
        return n;
    }

    /** Descarga los anuncios activos y avisa cuando terminó (para repintar el contador). */
    public static void cargar(AppCompatActivity act, Runnable despues) {
        Api.run(Api.get("rest/v1/anuncios?select=*&activo=eq.true&order=creado_en.desc&limit=30"), act, a -> {
            cache = a == null ? new JsonArray() : a;
            if (despues != null) despues.run();
        }, m -> {});
    }

    public static void mostrar(AppCompatActivity act, Runnable alCerrar) {
        SessionManager s = RetrofitClient.session();
        long visto = s.getVisto();
        LinearLayout col = Vw.col(act);
        int p = Vw.dp(act, 20);
        col.setPadding(p, Vw.dp(act, 8), p, 0);
        if (cache.size() == 0) col.addView(Vw.muted(act, "No hay novedades por ahora."));
        boolean hayAct = false;
        for (JsonElement e : cache) {
            JsonObject a = e.getAsJsonObject();
            boolean nuevo = millis(J.s(a, "creado_en")) > visto;
            if ("actualizacion".equals(J.s(a, "tipo"))) hayAct = true;
            LinearLayout item = Vw.item(act, J.s(a, "titulo"), Ui.fecha(J.s(a, "creado_en")) + (nuevo ? " · nuevo" : ""));
            item.addView(Vw.badge(act, tipo(J.s(a, "tipo")), "mantenimiento".equals(J.s(a, "tipo")) ? 1 : 0), 0);
            item.addView(Vw.body(act, J.s(a, "mensaje")));
            col.addView(item);
        }
        ScrollView sv = new ScrollView(act);
        sv.addView(col);
        MaterialAlertDialogBuilder b = new MaterialAlertDialogBuilder(act).setTitle("Novedades y avisos").setView(sv)
                .setPositiveButton("Cerrar", null);
        if (hayAct) b.setNeutralButton("Actualizar app", (d, w) -> descargar(act));
        AlertDialog d = b.create();
        Ui.blurBehind(d);
        d.setOnDismissListener(x -> alCerrar.run());
        d.show();
        if (cache.size() > 0) s.setVisto(millis(J.s(cache.get(0).getAsJsonObject(), "creado_en")));
    }

    private static String urlApk = "";

    private static void descargar(AppCompatActivity act) {
        String u = urlApk.isEmpty() ? "" : urlApk;
        try { act.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); } catch (Exception e) { Ui.toast(act, "No se pudo abrir el enlace"); }
    }

    /** Compara la versión instalada con la publicada por el administrador de NEXO. */
    public static void chequearVersion(AppCompatActivity act) {
        Api.run(Api.get("rest/v1/app_config?select=*&id=eq.1"), act, r -> {
            if (r == null || r.size() == 0) return;
            JsonObject c = r.get(0).getAsJsonObject();
            urlApk = J.s(c, "apk_url");
            int servidor = J.i(c, "version_code"), local;
            try { local = (int) PackageInfoCompat.getLongVersionCode(act.getPackageManager().getPackageInfo(act.getPackageName(), 0)); }
            catch (Exception e) { return; }
            SessionManager s = RetrofitClient.session();
            boolean obligatoria = J.b(c, "obligatoria");
            if (servidor <= local || (!obligatoria && s.getVersionAvisada() >= servidor)) return;
            MaterialAlertDialogBuilder b = new MaterialAlertDialogBuilder(act).setTitle("Nueva versión " + J.s(c, "version_name"))
                    .setMessage((J.s(c, "notas").isEmpty() ? "Hay una actualización de NEXO disponible." : J.s(c, "notas"))
                            + (obligatoria ? "\n\nEsta actualización es obligatoria." : ""))
                    .setPositiveButton("Actualizar", (d, w) -> descargar(act));
            if (obligatoria) b.setCancelable(false);
            else b.setNegativeButton("Más tarde", (d, w) -> s.setVersionAvisada(servidor));
            b.show();
        }, m -> {});
    }
}
