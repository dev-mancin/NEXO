package com.nexo.app.ui;

import android.view.View;
import android.widget.HorizontalScrollView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.nexo.app.R;
import com.nexo.app.util.J;
import com.nexo.app.util.Ui;
import com.nexo.app.util.Vw;

/** El administrador de NEXO aprueba, rechaza o suspende negocios y los filtra por rubro. */
public class PlatNegociosFragment extends PanelFragment {
    private static final String[][] FILTROS = {{"", "Todos"}, {"pendiente", "Pendientes"}, {"aprobado", "Aprobados"}, {"rechazado", "Rechazados"}, {"suspendido", "Suspendidos"}};
    private static String filtro = "pendiente";
    private static String rubro = "";

    @Override protected void cargar() {
        rpc("admin_listar_negocios", null, r -> pintar(J.a(r)));
    }

    private int cuenta(JsonArray l, String est) {
        int n = 0;
        for (JsonElement e : l) if (est.isEmpty() || est.equals(J.s(e.getAsJsonObject(), "estado"))) n++;
        return n;
    }

    private void pintar(JsonArray l) {
        if (content == null) return;
        limpiar();
        // filtros por estado
        ChipGroup g = new ChipGroup(ctx());
        g.setSingleLine(true);
        g.setSingleSelection(true);
        for (String[] f : FILTROS) {
            Chip c = (Chip) getLayoutInflater().inflate(R.layout.chip_filtro, g, false);
            c.setText(f[1] + " (" + cuenta(l, f[0]) + ")");
            c.setId(View.generateViewId());
            c.setChecked(f[0].equals(filtro));
            c.setOnClickListener(v -> { filtro = f[0]; pintar(l); });
            g.addView(c);
        }
        HorizontalScrollView hs = new HorizontalScrollView(ctx());
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(g);
        content.addView(hs);
        // filtros por rubro
        java.util.TreeSet<String> rubros = new java.util.TreeSet<>();
        for (JsonElement e : l) rubros.add(J.s(e.getAsJsonObject(), "rubro"));
        ChipGroup gr = new ChipGroup(ctx());
        gr.setSingleLine(true);
        gr.setSingleSelection(true);
        java.util.List<String> nombres = new java.util.ArrayList<>();
        nombres.add("");
        nombres.addAll(rubros);
        for (String ru : nombres) {
            Chip c = (Chip) getLayoutInflater().inflate(R.layout.chip_filtro, gr, false);
            c.setText(ru.isEmpty() ? "Todos los rubros" : ru);
            c.setId(View.generateViewId());
            c.setChecked(ru.equals(rubro));
            c.setOnClickListener(v -> { rubro = ru; pintar(l); });
            gr.addView(c);
        }
        HorizontalScrollView hr = new HorizontalScrollView(ctx());
        hr.setHorizontalScrollBarEnabled(false);
        hr.addView(gr);
        content.addView(hr);
        Vw.margin(hr, 0, Vw.dp(ctx(), 8));

        int mostrados = 0;
        for (JsonElement e : l) {
            JsonObject n = e.getAsJsonObject();
            String est = J.s(n, "estado");
            if (!filtro.isEmpty() && !filtro.equals(est)) continue;
            if (!rubro.isEmpty() && !rubro.equals(J.s(n, "rubro"))) continue;
            mostrados++;
            String id = J.s(n, "id");
            View[] acc;
            View det = Vw.btnSm(ctx(), "Detalle", 1, v -> PlatDialogs.detalleNegocio(this, id));
            if ("pendiente".equals(est)) acc = new View[]{det,
                    Vw.btnSm(ctx(), "Rechazar", 1, v -> cambiar(id, "rechazado", J.s(n, "nombre"))),
                    Vw.btnSm(ctx(), "Aprobar", 0, v -> cambiar(id, "aprobado", J.s(n, "nombre")))};
            else if ("aprobado".equals(est)) acc = new View[]{det, Vw.btnSm(ctx(), "Suspender", 1, v -> cambiar(id, "suspendido", J.s(n, "nombre")))};
            else acc = new View[]{det, Vw.btnSm(ctx(), "Reactivar", 0, v -> cambiar(id, "aprobado", J.s(n, "nombre")))};
            String ult = J.s(n, "ultima_venta");
            String sub = J.s(n, "rubro") + " · " + (J.s(n, "duenio").isEmpty() ? "—" : J.s(n, "duenio")) + " (" + J.s(n, "email") + ")\n"
                    + J.i(n, "usuarios") + " usuarios · " + J.i(n, "ventas") + " ventas" + (ult.isEmpty() ? "" : " · última " + Ui.fecha(ult))
                    + "\nRegistrado " + Ui.fecha(J.s(n, "creado_en")) + (J.s(n, "nota_revision").isEmpty() ? "" : "\nNota: " + J.s(n, "nota_revision"));
            android.widget.LinearLayout it = Vw.item(ctx(), J.s(n, "nombre"), sub, acc);
            it.addView(Vw.badge(ctx(), Ui.cap(est), "pendiente".equals(est) ? 1 : "aprobado".equals(est) ? 0 : 2), 0);
            content.addView(it);
        }
        if (mostrados == 0) content.addView(Vw.muted(ctx(), "No hay negocios con ese filtro."));
    }

    private void cambiar(String id, String estado, String nombre) {
        if ("aprobado".equals(estado)) { accion("admin_set_estado_negocio", J.obj("p_id", id, "p_estado", estado, "p_nota", null), "Negocio aprobado"); return; }
        com.google.android.material.textfield.TextInputLayout motivo = Vw.input(ctx(), "Motivo (el dueño lo verá)", android.text.InputType.TYPE_CLASS_TEXT);
        android.widget.LinearLayout f = Vw.col(ctx());
        f.setPadding(Vw.dp(ctx(), 20), 0, Vw.dp(ctx(), 20), 0);
        f.addView(motivo);
        new MaterialAlertDialogBuilder(ctx()).setTitle(("rechazado".equals(estado) ? "Rechazar " : "Suspender ") + nombre).setView(f)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Confirmar", (d, w) -> accion("admin_set_estado_negocio",
                        J.obj("p_id", id, "p_estado", estado, "p_nota", Vw.val(motivo).isEmpty() ? null : Vw.val(motivo)), "Negocio " + estado))
                .show();
    }
}
