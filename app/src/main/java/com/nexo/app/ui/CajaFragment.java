package com.nexo.app.ui;

import android.text.InputType;
import android.view.View;
import android.widget.LinearLayout;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.nexo.app.R;
import com.nexo.app.util.Api;
import com.nexo.app.util.J;
import com.nexo.app.util.Ui;
import com.nexo.app.util.Vw;

/** Abrir y cerrar caja (vendedores y administradores) + cierres anteriores. */
public class CajaFragment extends PanelFragment {

    private JsonObject cajaActual;

    @Override protected void cargar() {
        call(api().rpc("rest/v1/rpc/resumen_caja", new JsonObject()), c -> {
            cajaActual = J.o(c);
            call(Api.get("rest/v1/cajas?select=*,perfiles(nombre)&estado=eq.cerrada&order=cerrada_en.desc&limit=30"),
                    h -> pintar(h == null ? new JsonArray() : h), this::toast);
        }, this::toast);
    }

    private void pintar(JsonArray hist) {
        if (content == null) return;
        limpiar();
        JsonObject c = cajaActual;
        if (c != null) {
            LinearLayout card = Vw.card(ctx());
            card.addView(Vw.title(ctx(), "Caja abierta"));
            card.addView(Vw.muted(ctx(), "desde " + Ui.fecha(J.s(c, "abierta_en"))));
            card.addView(Vw.espacio(ctx(), 10));
            int n = J.i(c, "n_ventas");
            card.addView(Vw.kpis(ctx(), new String[][]{
                    {"Monto inicial", Ui.money(J.d(c, "monto_inicial")), "efectivo de apertura"},
                    {"Ventas del turno", Ui.money(J.d(c, "total_ventas")), n + (n == 1 ? " venta" : " ventas")},
                    {"Efectivo esperado", Ui.money(J.d(c, "efectivo_esperado")), "inicial + ventas en efectivo"}}));
            card.addView(Vw.btn(ctx(), "Cerrar caja", 2, v -> dialogoCerrar()));
            content.addView(card);
        } else {
            LinearLayout card = Vw.card(ctx());
            card.addView(Vw.title(ctx(), "Abrir caja"));
            card.addView(Vw.muted(ctx(), "Indica con cuánto efectivo empiezas. Necesitas la caja abierta para registrar ventas."));
            card.addView(Vw.espacio(ctx(), 8));
            card.addView(Vw.btn(ctx(), "Abrir caja", 0, v -> dialogoAbrir()));
            content.addView(card);
        }
        View t = Vw.title(ctx(), "Cierres anteriores");
        content.addView(t);
        Vw.margin(t, Vw.dp(ctx(), 6), Vw.dp(ctx(), 8));
        if (hist.size() == 0) content.addView(Vw.muted(ctx(), "Aún no hay cierres de caja."));
        for (JsonElement e : hist) {
            JsonObject x = e.getAsJsonObject();
            double d = J.d(x, "diferencia");
            String quien = x.has("perfiles") && x.get("perfiles").isJsonObject() ? " · " + J.s(x.getAsJsonObject("perfiles"), "nombre") : "";
            content.addView(Vw.item(ctx(), Ui.money(J.d(x, "total_ventas")) + " · " + J.i(x, "n_ventas") + " ventas",
                    Ui.fecha(J.s(x, "cerrada_en")) + quien + "\nContado " + Ui.money(J.d(x, "monto_contado")) + " · "
                            + (d == 0 ? "Cuadra" : d < 0 ? "Faltan " + Ui.money(-d) : "Sobran " + Ui.money(d))));
        }
    }

    private static double num(String s) {
        try { return Double.parseDouble(s.replace(',', '.')); } catch (Exception e) { return -1; }
    }

    private void dialogoAbrir() {
        LinearLayout f = Vw.col(ctx());
        f.setPadding(Vw.dp(ctx(), 20), Vw.dp(ctx(), 4), Vw.dp(ctx(), 20), 0);
        TextInputLayout monto = Vw.input(ctx(), "Monto inicial (efectivo)", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        monto.getEditText().setText("0");
        TextInputLayout nota = Vw.input(ctx(), "Nota (opcional)", InputType.TYPE_CLASS_TEXT);
        f.addView(monto); f.addView(nota);
        AlertDialog d = new MaterialAlertDialogBuilder(ctx()).setTitle("Abrir caja").setView(f)
                .setNegativeButton("Cancelar", null).setPositiveButton("Abrir", null).create();
        Ui.blurBehind(d);
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            double m = num(Vw.val(monto));
            if (m < 0) { toast("Monto no válido"); return; }
            v.setEnabled(false);
            call(api().rpc("rest/v1/rpc/abrir_caja", J.obj("p_monto", m, "p_nota", Vw.val(nota).isEmpty() ? null : Vw.val(nota))),
                    x -> { d.dismiss(); toast("Caja abierta"); cargar(); }, msg -> { v.setEnabled(true); toast(msg); });
        });
    }

    private void dialogoCerrar() {
        LinearLayout f = Vw.col(ctx());
        f.setPadding(Vw.dp(ctx(), 20), Vw.dp(ctx(), 4), Vw.dp(ctx(), 20), 0);
        f.addView(Vw.muted(ctx(), "Efectivo esperado en caja: " + Ui.money(J.d(cajaActual, "efectivo_esperado"))));
        TextInputLayout contado = Vw.input(ctx(), "Efectivo contado", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        TextInputLayout nota = Vw.input(ctx(), "Nota (opcional)", InputType.TYPE_CLASS_TEXT);
        f.addView(contado); f.addView(nota);
        AlertDialog d = new MaterialAlertDialogBuilder(ctx()).setTitle("Cerrar caja").setView(f)
                .setNegativeButton("Cancelar", null).setPositiveButton("Cerrar caja", null).create();
        Ui.blurBehind(d);
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            double m = num(Vw.val(contado));
            if (m < 0) { toast("Escribe el efectivo contado"); return; }
            v.setEnabled(false);
            call(api().rpc("rest/v1/rpc/cerrar_caja", J.obj("p_contado", m, "p_nota", Vw.val(nota).isEmpty() ? null : Vw.val(nota))), r -> {
                d.dismiss();
                JsonObject o = J.o(r);
                double dif = J.d(o, "diferencia");
                new MaterialAlertDialogBuilder(ctx()).setTitle("Caja cerrada")
                        .setMessage("Ventas: " + J.i(o, "n_ventas") + " · " + Ui.money(J.d(o, "total_ventas"))
                                + "\nEsperado: " + Ui.money(J.d(o, "efectivo_esperado"))
                                + "\nContado: " + Ui.money(J.d(o, "monto_contado"))
                                + "\n\n" + (dif == 0 ? "La caja cuadra." : dif < 0 ? "Faltan " + Ui.money(-dif) : "Sobran " + Ui.money(dif)))
                        .setPositiveButton("Listo", null).show();
                cargar();
            }, msg -> { v.setEnabled(true); toast(msg); });
        });
    }
}
