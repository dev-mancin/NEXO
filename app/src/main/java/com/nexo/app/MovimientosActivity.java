package com.nexo.app;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.nexo.app.api.RetrofitClient;
import com.nexo.app.models.Movimiento;
import com.nexo.app.util.Net;
import com.nexo.app.util.Ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Solo administrador: historial de stock y precios (quién, cuándo, cuánto). */
public class MovimientosActivity extends AppCompatActivity {

    private static final String[][] FILTROS = {
            {"Todos", null}, {"Ventas", "venta"}, {"Ingresos", "ingreso"},
            {"Ajustes", "ajuste"}, {"Anulaciones", "anulacion"}, {"Precios", "precio"}};

    private final List<Movimiento> data = new ArrayList<>();
    private SwipeRefreshLayout swipe;
    private TextView tvVacio;
    private RecyclerView rv;
    private String tipo = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_movimientos);
        Ui.insets(findViewById(R.id.root));
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        swipe = findViewById(R.id.swipe);
        tvVacio = findViewById(R.id.tvVacio);
        rv = findViewById(R.id.rv);
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(new Adapter());
        swipe.setColorSchemeResources(R.color.nexo_primary);
        swipe.setProgressBackgroundColorSchemeResource(R.color.nexo_surface);
        swipe.setOnRefreshListener(this::cargar);

        ChipGroup chips = findViewById(R.id.chips);
        for (int i = 0; i < FILTROS.length; i++) {
            Chip c = (Chip) getLayoutInflater().inflate(R.layout.chip_filtro, chips, false);
            c.setText(FILTROS[i][0]);
            c.setId(View.generateViewId());
            c.setChecked(i == 0);
            final String t = FILTROS[i][1];
            c.setOnClickListener(v -> { tipo = t; cargar(); });
            chips.addView(c);
        }
        cargar();
    }

    private void cargar() {
        swipe.setRefreshing(true);
        RetrofitClient.getApi().movimientos(tipo == null ? null : "eq." + tipo)
                .enqueue(new Callback<List<Movimiento>>() {
                    @Override public void onResponse(Call<List<Movimiento>> c, Response<List<Movimiento>> r) {
                        swipe.setRefreshing(false);
                        if (!r.isSuccessful() || r.body() == null) { Ui.toast(MovimientosActivity.this, Net.error(r)); return; }
                        data.clear();
                        data.addAll(r.body());
                        rv.getAdapter().notifyDataSetChanged();
                        tvVacio.setVisibility(data.isEmpty() ? View.VISIBLE : View.GONE);
                    }
                    @Override public void onFailure(Call<List<Movimiento>> c, Throwable t) {
                        swipe.setRefreshing(false);
                        Ui.toast(MovimientosActivity.this, "Sin conexión. Revisa tu internet.");
                    }
                });
    }

    private class Adapter extends RecyclerView.Adapter<Adapter.VH> {
        @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup p, int t) {
            return new VH(LayoutInflater.from(p.getContext()).inflate(R.layout.item_movimiento, p, false));
        }

        @Override public void onBindViewHolder(@NonNull VH h, int i) {
            Movimiento m = data.get(i);
            h.producto.setText(m.productoNombre);
            String t = m.tipo == null ? "" : m.tipo;
            h.tipo.setText(etiqueta(t));
            h.tipo.setBackgroundResource(t.equals("venta") ? R.drawable.bg_badge_danger
                    : t.equals("ajuste") || t.equals("precio") ? R.drawable.bg_badge_warn : R.drawable.bg_badge);

            String detalle;
            if (t.equals("precio")) {
                detalle = Ui.money(m.precioAnterior == null ? 0 : m.precioAnterior) + "  →  "
                        + Ui.money(m.precioNuevo == null ? 0 : m.precioNuevo);
            } else {
                int q = m.cantidad == null ? 0 : m.cantidad;
                detalle = String.format(Locale.US, "%+d uds · stock %d → %d", q,
                        m.stockAnterior == null ? 0 : m.stockAnterior, m.stockNuevo == null ? 0 : m.stockNuevo);
            }
            h.detalle.setText(detalle);

            StringBuilder meta = new StringBuilder(Ui.fecha(m.creadoEn));
            if (m.perfiles != null && m.perfiles.nombre != null) meta.append(" · ").append(Ui.cap(m.perfiles.nombre));
            if (m.nota != null && !m.nota.isEmpty()) meta.append(" · ").append(m.nota);
            h.meta.setText(meta);
        }

        @Override public int getItemCount() { return data.size(); }

        class VH extends RecyclerView.ViewHolder {
            final TextView producto, tipo, detalle, meta;
            VH(View v) {
                super(v);
                producto = v.findViewById(R.id.tvProducto); tipo = v.findViewById(R.id.tvTipo);
                detalle = v.findViewById(R.id.tvDetalle); meta = v.findViewById(R.id.tvMeta);
            }
        }
    }

    private static String etiqueta(String t) {
        switch (t) {
            case "venta": return "Venta";
            case "ingreso": return "Ingreso";
            case "ajuste": return "Ajuste";
            case "anulacion": return "Anulación";
            case "precio": return "Precio";
            case "creacion": return "Nuevo";
            default: return t;
        }
    }
}
