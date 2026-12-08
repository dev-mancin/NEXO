package com.nexo.app.ui;

import android.text.InputType;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.nexo.app.config.Constants;
import com.nexo.app.util.J;
import com.nexo.app.util.Ui;
import com.nexo.app.util.Vw;

/** Diálogos del administrador de la plataforma: detalle (sin dinero) y edición de negocios y usuarios. */
final class PlatDialogs {
    private PlatDialogs() {}

    static void detalleNegocio(PanelFragment f, String id) {
        f.rpc("admin_detalle_negocio", J.obj("p_id", id), r -> {
            JsonObject d = J.o(r);
            if (d == null) return;
            final AlertDialog[] dlgRef = new AlertDialog[1];
            LinearLayout col = Vw.col(f.requireContext());
            col.setPadding(Vw.dp(f.requireContext(), 20), Vw.dp(f.requireContext(), 4), Vw.dp(f.requireContext(), 20), 0);
            col.addView(Vw.muted(f.requireContext(), "Por privacidad no ves ventas ni ganancias, solo cantidades."));
            col.addView(Vw.espacio(f.requireContext(), 8));
            col.addView(Vw.kpis(f.requireContext(), new String[][]{
                    {"Productos", String.valueOf(J.i(d, "productos"))}, {"Categorías", String.valueOf(J.i(d, "categorias"))},
                    {"Ventas", String.valueOf(J.i(d, "ventas")), "cantidad"}, {"Cajas", String.valueOf(J.i(d, "cajas"))}}));
            TextInputLayout nombre = Vw.input(f.requireContext(), "Nombre del negocio", InputType.TYPE_CLASS_TEXT);
            nombre.getEditText().setText(J.s(d, "nombre"));
            Spinner rubro = new Spinner(f.requireContext());
            rubro.setAdapter(new ArrayAdapter<>(f.requireContext(), android.R.layout.simple_spinner_dropdown_item, Constants.RUBROS));
            TextInputLayout otro = Vw.input(f.requireContext(), "Rubro", InputType.TYPE_CLASS_TEXT);
            String actual = J.s(d, "rubro");
            int pos = java.util.Arrays.asList(Constants.RUBROS).indexOf(actual);
            rubro.setSelection(pos >= 0 ? pos : Constants.RUBROS.length - 1);
            otro.getEditText().setText(pos >= 0 ? "" : actual);
            otro.setVisibility(pos >= 0 && !"Otro".equals(actual) ? View.GONE : View.VISIBLE);
            rubro.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
                @Override public void onItemSelected(android.widget.AdapterView<?> p, View v, int i, long l) {
                    otro.setVisibility("Otro".equals(Constants.RUBROS[i]) ? View.VISIBLE : View.GONE);
                }
                @Override public void onNothingSelected(android.widget.AdapterView<?> p) {}
            });
            col.addView(nombre); col.addView(Vw.espacio(f.requireContext(), 6)); col.addView(rubro); col.addView(otro);
            col.addView(Vw.espacio(f.requireContext(), 12));
            col.addView(Vw.title(f.requireContext(), "Personas"));
            for (JsonElement e : J.a(d.get("miembros"))) {
                JsonObject m = e.getAsJsonObject();
                col.addView(Vw.item(f.requireContext(), Ui.cap(J.s(m, "nombre")) + " · " + Ui.cap(J.s(m, "rol")) + (J.b(m, "pendiente") ? " · pendiente" : J.b(m, "activo") ? "" : " · inactivo"),
                        J.s(m, "email"), Vw.btnSm(f.requireContext(), "Editar", 1, v -> editarUsuario(f, m)),
                        Vw.btnSm(f.requireContext(), J.b(m, "activo") ? "Invalidar acceso" : "Restablecer", J.b(m, "activo") ? 2 : 1, v -> {
                            f.accion("admin_set_usuario_activo", J.obj("p_id", J.s(m, "id"), "p_activo", !J.b(m, "activo")), J.b(m, "activo") ? "Acceso invalidado" : "Acceso restablecido");
                            dlgRef[0].dismiss();
                        })));
            }
            ScrollView sv = new ScrollView(f.requireContext());
            sv.addView(col);
            AlertDialog dlg = new MaterialAlertDialogBuilder(f.requireContext()).setTitle(J.s(d, "nombre")).setView(sv)
                    .setNegativeButton("Cerrar", null).setPositiveButton("Guardar cambios", null).create();
            dlgRef[0] = dlg;
            Ui.blurBehind(dlg);
            dlg.show();
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String ru = "Otro".equals(Constants.RUBROS[rubro.getSelectedItemPosition()]) ? Vw.val(otro) : Constants.RUBROS[rubro.getSelectedItemPosition()];
                if (Vw.val(nombre).length() < 2 || ru.length() < 2) { f.toast("Nombre y rubro son obligatorios"); return; }
                f.accion("admin_editar_negocio", J.obj("p_id", id, "p_nombre", Vw.val(nombre), "p_rubro", ru), "Negocio actualizado");
                dlg.dismiss();
            });
        });
    }

    static void editarUsuario(PanelFragment f, JsonObject u) {
        LinearLayout col = Vw.col(f.requireContext());
        col.setPadding(Vw.dp(f.requireContext(), 20), Vw.dp(f.requireContext(), 4), Vw.dp(f.requireContext(), 20), 0);
        col.addView(Vw.muted(f.requireContext(), J.s(u, "email")));
        TextInputLayout nombre = Vw.input(f.requireContext(), "Nombre", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        nombre.getEditText().setText(J.s(u, "nombre"));
        Spinner rol = new Spinner(f.requireContext());
        rol.setAdapter(new ArrayAdapter<>(f.requireContext(), android.R.layout.simple_spinner_dropdown_item, new String[]{"Vendedor", "Administrador del negocio"}));
        rol.setSelection("administrador".equals(J.s(u, "rol")) ? 1 : 0);
        MaterialCheckBox quitar = new MaterialCheckBox(f.requireContext());
        quitar.setText("Quitar de su negocio (queda sin negocio)");
        col.addView(nombre); col.addView(Vw.espacio(f.requireContext(), 6)); col.addView(rol); col.addView(quitar);
        AlertDialog dlg = new MaterialAlertDialogBuilder(f.requireContext()).setTitle("Editar usuario").setView(col)
                .setNegativeButton("Cancelar", null).setPositiveButton("Guardar", null).create();
        Ui.blurBehind(dlg);
        dlg.show();
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (Vw.val(nombre).isEmpty()) { f.toast("El nombre es obligatorio"); return; }
            f.accion("admin_editar_usuario", J.obj("p_id", J.s(u, "id"), "p_nombre", Vw.val(nombre),
                    "p_rol", rol.getSelectedItemPosition() == 1 ? "administrador" : "vendedor", "p_quitar", quitar.isChecked()), "Usuario actualizado");
            dlg.dismiss();
        });
    }
}
