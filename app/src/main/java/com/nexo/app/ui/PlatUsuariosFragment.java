package com.nexo.app.ui;

import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.widget.LinearLayout;

import com.google.android.material.textfield.TextInputLayout;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.nexo.app.util.J;
import com.nexo.app.util.Ui;
import com.nexo.app.util.Vw;

/** El administrador de NEXO ve todos los usuarios y puede activar/desactivar cuentas. */
public class PlatUsuariosFragment extends PanelFragment {
    private JsonArray datos = new JsonArray();
    private String q = "";
    private LinearLayout lista;

    @Override protected void cargar() {
        rpc("admin_listar_usuarios", null, r -> {
            datos = J.a(r);
            if (content == null) return;
            limpiar();
            TextInputLayout buscar = Vw.input(ctx(), "Buscar por nombre, correo o negocio", InputType.TYPE_CLASS_TEXT);
            buscar.getEditText().setText(q);
            buscar.getEditText().addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence a, int b, int c, int d) {}
                public void onTextChanged(CharSequence a, int b, int c, int d) {}
                public void afterTextChanged(Editable e) { q = e.toString().trim().toLowerCase(); pintarLista(); }
            });
            content.addView(buscar);
            content.addView(Vw.muted(ctx(), datos.size() + " usuarios"));
            lista = Vw.col(ctx());
            content.addView(lista);
            pintarLista();
        });
    }

    private void pintarLista() {
        if (lista == null) return;
        lista.removeAllViews();
        for (JsonElement e : datos) {
            JsonObject u = e.getAsJsonObject();
            String texto = (J.s(u, "nombre") + " " + J.s(u, "email") + " " + J.s(u, "negocio")).toLowerCase();
            if (!q.isEmpty() && !texto.contains(q)) continue;
            boolean sup = J.b(u, "es_superadmin");
            String neg = J.s(u, "negocio").isEmpty() ? "sin negocio" : J.s(u, "negocio") + " (" + J.s(u, "rubro") + ")";
            LinearLayout it = Vw.item(ctx(), Ui.cap(J.s(u, "nombre")) + " · " + (sup ? "Plataforma" : Ui.cap(J.s(u, "rol"))) + (J.b(u, "pendiente") ? " · pendiente" : ""),
                    J.s(u, "email") + "\n" + neg);
            if (!sup) {
                it.addView(com.nexo.app.util.Vw.btnSm(ctx(), "Editar nombre / rol", 1, v -> PlatDialogs.editarUsuario(this, u)));
                boolean activo = J.b(u, "activo");
                View inv = com.nexo.app.util.Vw.btnSm(ctx(), activo ? "Invalidar acceso" : "Restablecer acceso", activo ? 2 : 1, v -> {
                    if (!activo) { accion("admin_set_usuario_activo", J.obj("p_id", J.s(u, "id"), "p_activo", true), "Acceso restablecido"); return; }
                    new com.google.android.material.dialog.MaterialAlertDialogBuilder(ctx()).setTitle("Invalidar acceso")
                            .setMessage("Esta persona no podrá entrar ni usar NEXO hasta que le restablezcas el acceso.")
                            .setNegativeButton("Cancelar", null)
                            .setPositiveButton("Invalidar", (d, w) -> accion("admin_set_usuario_activo", J.obj("p_id", J.s(u, "id"), "p_activo", false), "Acceso invalidado")).show();
                });
                it.addView(inv);
                com.nexo.app.util.Vw.margin(inv, com.nexo.app.util.Vw.dp(ctx(), 6), 0);
            }
            String nid = J.s(u, "negocio_id");
            it.setOnClickListener(v -> { if (nid.isEmpty()) toast("Este usuario aún no tiene negocio"); else PlatDialogs.detalleNegocio(this, nid); });
            lista.addView(it);
        }
    }
}
