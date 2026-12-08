package com.nexo.app;

import android.content.Intent;
import android.net.Uri;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.nexo.app.api.RetrofitClient;
import com.nexo.app.util.Net;
import com.nexo.app.util.Ui;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Solo administrador: descarga TODOS los datos (categorías, productos, ventas con detalle, gastos,
 * historial de inventario y equipo) en un único archivo JSON y abre el menú de compartir
 * (Drive, WhatsApp, correo…). El plan gratuito de Supabase no hace copias automáticas.
 */
public final class BackupManager {
    private BackupManager() {}

    /** tabla -> consulta PostgREST. El orden es el de escritura en el archivo. */
    private static final String[][] TABLAS = {
            {"categorias", "rest/v1/categorias?select=*&order=nombre.asc&limit=10000"},
            {"productos", "rest/v1/productos?select=*&order=nombre.asc&limit=10000"},
            {"ventas", "rest/v1/ventas?select=*,venta_items(*)&order=creado_en.desc&limit=100000"},
            {"gastos", "rest/v1/gastos?select=*&order=fecha.desc&limit=100000"},
            {"movimientos_inventario", "rest/v1/movimientos_inventario?select=*&order=creado_en.desc&limit=100000"},
            {"perfiles", "rest/v1/perfiles?select=id,nombre,email,rol,activo,creado_en"},
    };

    public static void show(AppCompatActivity act) {
        AlertDialog d = new MaterialAlertDialogBuilder(act).setTitle("Copia de seguridad")
                .setMessage("Se descargará un archivo con todo tu negocio: productos, categorías, ventas con detalle, "
                        + "gastos, historial de inventario y equipo.\n\nGuárdalo en Drive o envíatelo por correo. "
                        + "Hazlo con frecuencia: es tu respaldo si algo pasa con la base de datos.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Crear copia", (dlg, w) -> iniciar(act))
                .create();
        Ui.blurBehind(d);
        d.show();
    }

    private static void iniciar(AppCompatActivity act) {
        AlertDialog progreso = new MaterialAlertDialogBuilder(act).setTitle("Creando copia…")
                .setMessage("Descargando datos (0/" + TABLAS.length + ")").setCancelable(false).create();
        progreso.show();
        JsonObject datos = new JsonObject();
        datos.addProperty("app", "NEXO");
        datos.addProperty("version_copia", 1);
        datos.addProperty("fecha", new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).format(new Date()));
        paso(act, progreso, datos, 0);
    }

    private static void paso(AppCompatActivity act, AlertDialog progreso, JsonObject datos, int i) {
        if (act.isFinishing()) return;
        if (i >= TABLAS.length) {
            progreso.dismiss();
            try { compartir(act, datos); }
            catch (Exception e) { Ui.toast(act, "No se pudo crear el archivo: " + e.getMessage()); }
            return;
        }
        progreso.setMessage("Descargando " + TABLAS[i][0].replace('_', ' ') + " (" + (i + 1) + "/" + TABLAS.length + ")");
        RetrofitClient.getApi().tabla(TABLAS[i][1] + ("perfiles".equals(TABLAS[i][0]) ? "&negocio_id=eq." + RetrofitClient.session().getNegocioId() : "")).enqueue(new Callback<JsonArray>() {
            @Override public void onResponse(Call<JsonArray> c, Response<JsonArray> r) {
                if (act.isFinishing()) return;
                if (!r.isSuccessful() || r.body() == null) {
                    progreso.dismiss();
                    Ui.toast(act, "Copia cancelada (" + TABLAS[i][0] + "): " + Net.error(r));
                    return;
                }
                datos.add(TABLAS[i][0], r.body());
                paso(act, progreso, datos, i + 1);
            }
            @Override public void onFailure(Call<JsonArray> c, Throwable t) {
                progreso.dismiss();
                if (!act.isFinishing()) Ui.toast(act, "Sin conexión. La copia no se creó.");
            }
        });
    }

    private static void compartir(AppCompatActivity act, JsonObject datos) throws Exception {
        File dir = new File(act.getCacheDir(), "exports");
        if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("No se pudo crear la carpeta");
        String stamp = new SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(new Date());
        File f = new File(dir, "NEXO_copia_" + stamp + ".json");
        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        try (OutputStreamWriter w = new OutputStreamWriter(new FileOutputStream(f), StandardCharsets.UTF_8)) {
            gson.toJson(datos, w);
        }

        StringBuilder resumen = new StringBuilder();
        for (String[] t : TABLAS) resumen.append(datos.getAsJsonArray(t[0]).size()).append(' ')
                .append(t[0].replace('_', ' ')).append("\n");
        Ui.toast(act, "Copia lista");

        Uri uri = FileProvider.getUriForFile(act, act.getPackageName() + ".fileprovider", f);
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("application/json");
        send.putExtra(Intent.EXTRA_STREAM, uri);
        send.putExtra(Intent.EXTRA_SUBJECT, "NEXO · copia de seguridad " + stamp);
        send.putExtra(Intent.EXTRA_TEXT, "Copia de seguridad de NEXO\n" + resumen);
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        act.startActivity(Intent.createChooser(send, "Guardar copia de seguridad"));
    }
}
