package com.nexo.app;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.nexo.app.api.RetrofitClient;
import com.nexo.app.util.Api;
import com.nexo.app.util.J;
import com.nexo.app.util.Ui;
import com.nexo.app.util.Vw;

/**
 * Administrador del negocio: código de invitación, solicitudes pendientes, roles y accesos.
 * Solo ve y gestiona a las personas de SU negocio (lo garantiza la base de datos).
 */
public final class EquipoDialog {
    private EquipoDialog() {}

    public static void show(AppCompatActivity act) {
        LinearLayout col = Vw.col(act);
        col.setPadding(Vw.dp(act, 20), Vw.dp(act, 4), Vw.dp(act, 20), 0);
        ScrollView sv = new ScrollView(act);
        sv.addView(col);
        AlertDialog d = new MaterialAlertDialogBuilder(act).setTitle("Equipo y roles").setView(sv)
                .setPositiveButton("Cerrar", null).create();
        Ui.blurBehind(d);
        d.show();
        cargar(act, col, d);
    }

    private static void cargar(AppCompatActivity act, LinearLayout col, AlertDialog d) {
        col.removeAllViews();
        col.addView(Vw.muted(act, "Cargando…"));
        String nid = RetrofitClient.session().getNegocioId();
        Api.run(Api.rpc("mi_estado", null), act, est -> {
            JsonObject neg = J.o(J.o(est) == null ? null : J.o(est).get("negocio"));
            String codigo = J.s(neg, "codigo");
            Api.run(Api.get("rest/v1/perfiles?select=*&negocio_id=eq." + nid + "&order=creado_en.asc"), act, l -> {
                if (!d.isShowing()) return;
                pintar(act, col, d, codigo, l == null ? new JsonArray() : l);
            }, m -> { col.removeAllViews(); col.addView(Vw.muted(act, m)); });
        }, m -> { col.removeAllViews(); col.addView(Vw.muted(act, m)); });
    }

    private static void pintar(AppCompatActivity act, LinearLayout col, AlertDialog d, String codigo, JsonArray l) {
        col.removeAllViews();
        String yo = RetrofitClient.session().getUserId();

        col.addView(Vw.title(act, "Código de tu negocio"));
        col.addView(Vw.muted(act, "Compártelo con tus vendedores: se registran, lo escriben y tú los apruebas aquí. Solo verán la información de tu negocio."));
        LinearLayout box = Vw.row(act);
        box.setBackgroundResource(R.drawable.bg_badge);
        box.setPadding(Vw.dp(act, 12), Vw.dp(act, 8), Vw.dp(act, 12), Vw.dp(act, 8));
        android.widget.TextView cod = Vw.text(act, codigo, 18, R.color.nexo_text_primary, true);
        cod.setTypeface(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD);
        cod.setTextIsSelectable(true);
        box.addView(cod, Vw.peso(1));
        box.addView(Vw.btnSm(act, "Copiar", 1, v -> {
            ((ClipboardManager) act.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("codigo", codigo));
            Ui.toast(act, "Código copiado");
        }));
        col.addView(box);
        View regen = Vw.btnSm(act, "Generar otro código", 1, v -> new MaterialAlertDialogBuilder(act)
                .setTitle("Generar otro código").setMessage("El código anterior dejará de funcionar. Tus vendedores actuales no se ven afectados.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Generar", (x, w) -> Api.run(Api.rpc("regenerar_codigo", null), act, r -> cargar(act, col, d), m -> Ui.toast(act, m))).show());
        col.addView(regen);
        Vw.margin(regen, Vw.dp(act, 8), Vw.dp(act, 8));

        boolean hayPend = false;
        for (JsonElement e : l) if (J.b(e.getAsJsonObject(), "pendiente")) hayPend = true;
        if (hayPend) {
            col.addView(Vw.title(act, "Solicitudes pendientes"));
            for (JsonElement e : l) {
                JsonObject p = e.getAsJsonObject();
                if (!J.b(p, "pendiente")) continue;
                col.addView(Vw.item(act, Ui.cap(J.s(p, "nombre")), J.s(p, "email"),
                        Vw.btnSm(act, "Rechazar", 1, v -> confirmar(act, col, d, p, "rechazar", "Rechazar solicitud")),
                        Vw.btnSm(act, "Aprobar", 0, v -> accion(act, col, d, J.s(p, "id"), "aprobar"))));
            }
        }

        col.addView(Vw.title(act, "Equipo"));
        for (JsonElement e : l) {
            JsonObject p = e.getAsJsonObject();
            if (J.b(p, "pendiente")) continue;
            String id = J.s(p, "id");
            boolean soyYo = id.equals(yo), esAdmin = "administrador".equals(J.s(p, "rol")), prot = soyYo || J.b(p, "es_superadmin");
            LinearLayout it = Vw.item(act, Ui.cap(J.s(p, "nombre")) + (soyYo ? " (tú)" : ""), J.s(p, "email"));
            LinearLayout r = Vw.row(act);
            r.setPadding(0, Vw.dp(act, 8), 0, 0);
            android.widget.TextView rol = Vw.badge(act, esAdmin ? "Administrador" : "Vendedor", 0);
            r.addView(rol);
            View sp = new View(act);
            r.addView(sp, Vw.peso(1));
            if (!prot) {
                View cambiar = Vw.btnSm(act, esAdmin ? "Hacer vendedor" : "Hacer admin", 1, v -> {
                    if (esAdmin) accion(act, col, d, id, "vendedor");
                    else new MaterialAlertDialogBuilder(act).setTitle("Dar rol de administrador")
                            .setMessage("Tendrá control total de tu negocio y deberá activar la verificación en dos pasos.")
                            .setNegativeButton("Cancelar", null).setPositiveButton("Confirmar", (x, w) -> accion(act, col, d, id, "admin")).show();
                });
                r.addView(cambiar);
                MaterialSwitch sw = new MaterialSwitch(act);
                sw.setChecked(!p.has("activo") || J.b(p, "activo"));
                sw.setOnClickListener(v -> accion(act, col, d, id, sw.isChecked() ? "activar" : "desactivar"));
                r.addView(sw);
                it.addView(r);
                View quitar = Vw.btnSm(act, "Quitar del negocio", 1, v -> confirmar(act, col, d, p, "quitar", "Quitar del negocio"));
                it.addView(quitar);
                Vw.margin(quitar, Vw.dp(act, 6), 0);
            } else it.addView(r);
            col.addView(it);
        }
    }

    private static void confirmar(AppCompatActivity act, LinearLayout col, AlertDialog d, JsonObject p, String acc, String titulo) {
        new MaterialAlertDialogBuilder(act).setTitle(titulo).setMessage(Ui.cap(J.s(p, "nombre")) + " perderá el acceso a tu negocio.")
                .setNegativeButton("Cancelar", null).setPositiveButton("Confirmar", (x, w) -> accion(act, col, d, J.s(p, "id"), acc)).show();
    }

    private static void accion(AppCompatActivity act, LinearLayout col, AlertDialog d, String id, String acc) {
        Api.run(Api.rpc("gestionar_miembro", J.obj("p_id", id, "p_accion", acc)), act,
                r -> cargar(act, col, d), m -> { Ui.toast(act, m); cargar(act, col, d); });
    }
}
