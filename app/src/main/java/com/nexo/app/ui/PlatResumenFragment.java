package com.nexo.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.nexo.app.R;
import com.nexo.app.util.J;
import com.nexo.app.util.Vw;

import java.util.ArrayList;
import java.util.List;

/** Panel del administrador de la plataforma: cifras y gráficos generales (solo conteos, sin dinero). */
public class PlatResumenFragment extends PanelFragment {

    @Override protected void cargar() {
        rpc("admin_resumen_plataforma", null, r -> {
            if (content == null) return;
            JsonObject o = J.o(r);
            if (o == null) return;
            limpiar();
            Context c = ctx();
            content.addView(Vw.kpis(c, new String[][]{
                    {"Usuarios registrados", String.valueOf(J.i(o, "usuarios")), J.i(o, "inactivos") + " con acceso invalidado"},
                    {"Vendedores", String.valueOf(J.i(o, "vendedores")), "en todas las tiendas"},
                    {"Administradores", String.valueOf(J.i(o, "administradores")), "uno por tienda"},
                    {"Ventas de hoy", String.valueOf(J.i(o, "ventas_hoy")), J.i(o, "negocios_activos_hoy") + " tiendas con ventas"},
                    {"Ventas totales", String.valueOf(J.i(o, "ventas_total")), "desde el inicio"},
                    {"Negocios", String.valueOf(J.i(o, "negocios")), J.i(o, "aprobados") + " aprobados"},
                    {"Por aprobar", String.valueOf(J.i(o, "pendientes")), "esperan tu revisión"},
                    {"Sin negocio", String.valueOf(J.i(o, "sin_negocio")), "usuarios sin tienda"}}));

            serie("Ventas por día · todas las tiendas", o.get("ventas_14d"), "ventas");
            serie("Usuarios registrados por día", o.get("usuarios_14d"), "nuevos");

            List<String> l1 = new ArrayList<>(); List<Integer> n1 = new ArrayList<>();
            add(l1, n1, "Vendedores", J.i(o, "vendedores")); add(l1, n1, "Administradores", J.i(o, "administradores"));
            add(l1, n1, "Sin negocio", J.i(o, "sin_negocio")); add(l1, n1, "Acceso invalidado", J.i(o, "inactivos"));
            barras("Tipos de usuario", l1, n1);

            List<String> l2 = new ArrayList<>(); List<Integer> n2 = new ArrayList<>();
            add(l2, n2, "Aprobados", J.i(o, "aprobados")); add(l2, n2, "Pendientes", J.i(o, "pendientes"));
            add(l2, n2, "Suspendidos / rechazados", J.i(o, "suspendidos"));
            barras("Estado de los negocios", l2, n2);

            List<String> l3 = new ArrayList<>(); List<Integer> n3 = new ArrayList<>();
            for (JsonElement e : J.a(o.get("por_rubro"))) add(l3, n3, J.s(e.getAsJsonObject(), "rubro"), J.i(e.getAsJsonObject(), "n"));
            barras("Negocios por rubro", l3, n3);

            List<String> l4 = new ArrayList<>(); List<Integer> n4 = new ArrayList<>();
            for (JsonElement e : J.a(o.get("top_negocios_hoy"))) add(l4, n4, J.s(e.getAsJsonObject(), "nombre"), J.i(e.getAsJsonObject(), "n"));
            barras("Tiendas con más ventas hoy", l4, n4);

            content.addView(Vw.muted(c, "Solo ves conteos y tendencias generales. Los montos, ganancias e inventario de cada negocio son privados."));
        });
    }

    private static void add(List<String> l, List<Integer> n, String a, int b) { l.add(a); n.add(b); }

    private void serie(String titulo, JsonElement arr, String unidad) {
        Context c = ctx();
        List<String> dias = new ArrayList<>(); List<Integer> vals = new ArrayList<>();
        int total = 0;
        for (JsonElement e : J.a(arr)) {
            JsonObject x = e.getAsJsonObject();
            String d = J.s(x, "dia");
            dias.add(d.length() >= 10 ? d.substring(8, 10) : d);
            int n = J.i(x, "n"); vals.add(n); total += n;
        }
        LinearLayout card = Vw.card(c);
        card.addView(Vw.title(c, titulo));
        card.addView(Vw.muted(c, "Últimos 14 días · " + total + " " + unidad));
        card.addView(new BarChart(c, dias, vals), new LinearLayout.LayoutParams(-1, Vw.dp(c, 170)));
        content.addView(card);
    }

    private void barras(String titulo, List<String> labels, List<Integer> vals) {
        Context c = ctx();
        LinearLayout card = Vw.card(c);
        card.addView(Vw.title(c, titulo));
        if (labels.isEmpty()) card.addView(Vw.muted(c, "Sin datos aún"));
        int max = 1; for (int v : vals) max = Math.max(max, v);
        for (int i = 0; i < labels.size(); i++) {
            LinearLayout row = Vw.row(c);
            row.setPadding(0, Vw.dp(c, 8), 0, 0);
            TextView lb = Vw.body(c, labels.get(i));
            lb.setSingleLine(true); lb.setEllipsize(android.text.TextUtils.TruncateAt.END);
            row.addView(lb, new LinearLayout.LayoutParams(0, -2, 0.9f));
            row.addView(new HBar(c, vals.get(i) / (float) max), new LinearLayout.LayoutParams(0, Vw.dp(c, 10), 1f));
            TextView n = Vw.text(c, String.valueOf(vals.get(i)), 14, R.color.nexo_text_primary, true);
            n.setPadding(Vw.dp(c, 10), 0, 0, 0);
            row.addView(n);
            card.addView(row);
        }
        content.addView(card);
    }

    /** Barra horizontal proporcional. */
    private static class HBar extends View {
        private final float frac; private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        HBar(Context c, float frac) {
            super(c); this.frac = frac;
            p.setColor(ContextCompat.getColor(c, R.color.nexo_primary));
            bg.setColor(0x33808080);
        }
        @Override protected void onDraw(Canvas cv) {
            float h = getHeight(), w = getWidth(), r = h / 2;
            cv.drawRoundRect(new RectF(0, 0, w, h), r, r, bg);
            if (frac > 0) cv.drawRoundRect(new RectF(0, 0, Math.max(h, w * frac), h), r, r, p);
        }
    }

    /** Gráfico de barras verticales (una por día, la última resaltada). */
    private static class BarChart extends View {
        private final List<String> dias; private final List<Integer> vals;
        private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG), txt = new Paint(Paint.ANTI_ALIAS_FLAG), grid = new Paint();
        private final int hoy, normal;
        BarChart(Context c, List<String> dias, List<Integer> vals) {
            super(c); this.dias = dias; this.vals = vals;
            hoy = ContextCompat.getColor(c, R.color.nexo_primary);
            normal = (hoy & 0x00FFFFFF) | 0x80000000;
            txt.setColor(ContextCompat.getColor(c, R.color.nexo_text_secondary));
            txt.setTextSize(Vw.dp(c, 10)); txt.setTextAlign(Paint.Align.CENTER);
            grid.setColor(0x22808080); grid.setStrokeWidth(1f);
        }
        @Override protected void onDraw(Canvas cv) {
            int n = vals.size(); if (n == 0) return;
            int max = 1; for (int v : vals) max = Math.max(max, v);
            float top = txt.getTextSize() + 6, bottom = getHeight() - txt.getTextSize() - 6, w = getWidth();
            float slot = w / n, bw = slot * 0.6f, base = bottom;
            cv.drawLine(0, base, w, base, grid);
            for (int i = 0; i < n; i++) {
                float h = (base - top) * vals.get(i) / max;
                float x = i * slot + (slot - bw) / 2;
                bar.setColor(i == n - 1 ? hoy : normal);
                float hh = vals.get(i) > 0 ? Math.max(h, 4f) : 2f;
                cv.drawRoundRect(new RectF(x, base - hh, x + bw, base), 6, 6, bar);
                if (vals.get(i) > 0) cv.drawText(String.valueOf(vals.get(i)), x + bw / 2, base - hh - 5, txt);
                cv.drawText(dias.get(i), i * slot + slot / 2, getHeight() - 4, txt);
            }
        }
    }
}
