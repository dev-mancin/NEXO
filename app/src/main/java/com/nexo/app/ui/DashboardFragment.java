package com.nexo.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.gson.JsonObject;
import com.nexo.app.R;
import com.nexo.app.models.Resumen;
import com.nexo.app.util.BarChartView;
import com.nexo.app.util.Ui;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Resumen sencillo: ventas de hoy/mes, inventario, últimos 7 días y más vendidos. */
public class DashboardFragment extends BaseFragment {

    private SwipeRefreshLayout swipe;
    private TextView tvTotalHoy, tvVentasHoy, tvMes, tvProductos, tvStockBajo, tvValor, tvTopVacio, tvAlcance;
    private View cardValor;
    private BarChartView chart;
    private LinearLayout llTop;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater i, @Nullable ViewGroup c, @Nullable Bundle s) {
        View v = i.inflate(R.layout.fragment_dashboard, c, false);
        swipe = v.findViewById(R.id.swipe);
        tvTotalHoy = v.findViewById(R.id.tvTotalHoy);
        tvVentasHoy = v.findViewById(R.id.tvVentasHoy);
        tvMes = v.findViewById(R.id.tvMes);
        tvProductos = v.findViewById(R.id.tvProductos);
        tvStockBajo = v.findViewById(R.id.tvStockBajo);
        tvValor = v.findViewById(R.id.tvValor);
        cardValor = v.findViewById(R.id.cardValor);
        tvTopVacio = v.findViewById(R.id.tvTopVacio);
        tvAlcance = v.findViewById(R.id.tvAlcance);
        chart = v.findViewById(R.id.chart);
        llTop = v.findViewById(R.id.llTop);

        cardValor.setVisibility(isAdmin() ? View.VISIBLE : View.GONE);
        tvAlcance.setText(isAdmin() ? "Ventas de todo el equipo" : "Tus ventas");
        swipe.setColorSchemeResources(R.color.nexo_primary);
        swipe.setProgressBackgroundColorSchemeResource(R.color.nexo_surface);
        swipe.setOnRefreshListener(this::cargar);
        cargar();
        return v;
    }

    private void cargar() {
        swipe.setRefreshing(true);
        call(api().resumen(new JsonObject()), r -> {
            swipe.setRefreshing(false);
            if (r != null) pintar(r);
        }, msg -> { swipe.setRefreshing(false); toast(msg); });
    }

    private void pintar(Resumen r) {
        tvTotalHoy.setText(Ui.money(r.totalHoy));
        tvVentasHoy.setText(r.ventasHoy + (r.ventasHoy == 1 ? " venta hoy" : " ventas hoy"));
        tvMes.setText(Ui.money(r.totalMes));
        tvProductos.setText(String.valueOf(r.productos));
        tvStockBajo.setText(String.valueOf(r.stockBajo));
        tvStockBajo.setTextColor(requireContext().getColor(r.stockBajo > 0 ? R.color.nexo_warning : R.color.nexo_text_primary));
        tvValor.setText(Ui.money(r.valorInventario));

        LinearLayout llBajo = requireView().findViewById(R.id.llBajo);
        View cardBajo = requireView().findViewById(R.id.cardBajo);
        llBajo.removeAllViews();
        boolean hayBajo = r.stockBajoLista != null && !r.stockBajoLista.isEmpty();
        cardBajo.setVisibility(hayBajo ? View.VISIBLE : View.GONE);
        if (hayBajo) {
            for (Resumen.Bajo b : r.stockBajoLista) {
                View row = LayoutInflater.from(requireContext()).inflate(R.layout.item_bajo, llBajo, false);
                ((TextView) row.findViewById(R.id.tvNombre)).setText(b.nombre);
                ((TextView) row.findViewById(R.id.tvStock)).setText(b.stock <= 0 ? "Agotado" : b.stock + " / mín " + b.stockMinimo);
                llBajo.addView(row);
            }
        }

        List<String> labels = new ArrayList<>();
        List<Double> vals = new ArrayList<>();
        if (r.ultimos7Dias != null) {
            SimpleDateFormat in = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            SimpleDateFormat out = new SimpleDateFormat("EEE", new Locale("es", "PE"));
            for (Resumen.Dia d : r.ultimos7Dias) {
                try { labels.add(Ui.cap(out.format(in.parse(d.dia))).replace(".", "")); }
                catch (Exception e) { labels.add(d.dia); }
                vals.add(d.unidades);
            }
        }
        chart.setData(labels, vals);

        llTop.removeAllViews();
        boolean hayTop = r.topProductos != null && !r.topProductos.isEmpty();
        tvTopVacio.setVisibility(hayTop ? View.GONE : View.VISIBLE);
        if (hayTop) {
            int max = 1;
            for (Resumen.Top t : r.topProductos) max = Math.max(max, t.unidades);
            for (Resumen.Top t : r.topProductos) {
                View row = LayoutInflater.from(requireContext()).inflate(R.layout.item_top_producto, llTop, false);
                ((TextView) row.findViewById(R.id.tvNombre)).setText(t.nombre);
                ((TextView) row.findViewById(R.id.tvUnidades)).setText(t.unidades + " uds");
                android.widget.ProgressBar pb = row.findViewById(R.id.pbTop);
                pb.setMax(max);
                pb.setProgress(t.unidades);
                llTop.addView(row);
            }
        }
    }
}
