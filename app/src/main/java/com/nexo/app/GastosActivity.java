package com.nexo.app;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;
import com.nexo.app.api.RetrofitClient;
import com.nexo.app.models.Gasto;
import com.nexo.app.util.Net;
import com.nexo.app.util.Ui;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Solo administrador: registrar y consultar gastos del negocio (alquiler, servicios, sueldos...). */
public class GastosActivity extends AppCompatActivity {

    private final List<Gasto> data = new ArrayList<>();
    private SwipeRefreshLayout swipe;
    private TextView tvVacio, tvTotal;
    private RecyclerView rv;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_gastos);
        Ui.insets(findViewById(R.id.root));
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        swipe = findViewById(R.id.swipe);
        tvVacio = findViewById(R.id.tvVacio);
        tvTotal = findViewById(R.id.tvTotal);
        rv = findViewById(R.id.rv);
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(new Adapter());
        swipe.setColorSchemeResources(R.color.nexo_primary);
        swipe.setProgressBackgroundColorSchemeResource(R.color.nexo_surface);
        swipe.setOnRefreshListener(this::cargar);

        ExtendedFloatingActionButton fab = findViewById(R.id.fab);
        fab.setOnClickListener(v -> dialogoNuevo());
        cargar();
    }

    private void cargar() {
        swipe.setRefreshing(true);
        RetrofitClient.getApi().gastos().enqueue(new Callback<List<Gasto>>() {
            @Override public void onResponse(Call<List<Gasto>> c, Response<List<Gasto>> r) {
                swipe.setRefreshing(false);
                if (!r.isSuccessful() || r.body() == null) { Ui.toast(GastosActivity.this, Net.error(r)); return; }
                data.clear();
                data.addAll(r.body());
                rv.getAdapter().notifyDataSetChanged();
                tvVacio.setVisibility(data.isEmpty() ? View.VISIBLE : View.GONE);
                // total del mes en curso (las fechas vienen como yyyy-MM-dd)
                String mes = new java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.US).format(new java.util.Date());
                double total = 0;
                for (Gasto g : data) if (g.fecha != null && g.fecha.startsWith(mes)) total += g.monto == null ? 0 : g.monto;
                tvTotal.setText("Este mes: " + Ui.money(total));
            }
            @Override public void onFailure(Call<List<Gasto>> c, Throwable t) {
                swipe.setRefreshing(false);
                Ui.toast(GastosActivity.this, "Sin conexión. Revisa tu internet.");
            }
        });
    }

    private void dialogoNuevo() {
        View v = getLayoutInflater().inflate(R.layout.dialog_gasto, null);
        TextInputEditText etDesc = v.findViewById(R.id.etDescripcion), etMonto = v.findViewById(R.id.etMonto),
                etCat = v.findViewById(R.id.etCategoria);
        AlertDialog d = new MaterialAlertDialogBuilder(this).setTitle("Nuevo gasto").setView(v)
                .setNegativeButton("Cancelar", null).setPositiveButton("Guardar", null).create();
        Ui.blurBehind(d);
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x -> {
            String desc = String.valueOf(etDesc.getText()).trim();
            double monto;
            try { monto = Double.parseDouble(String.valueOf(etMonto.getText()).trim()); }
            catch (NumberFormatException e) { etMonto.setError("Monto no válido"); return; }
            if (desc.isEmpty()) { etDesc.setError("Obligatorio"); return; }
            if (monto <= 0) { etMonto.setError("Debe ser mayor a 0"); return; }
            Gasto g = new Gasto();
            g.descripcion = desc;
            g.monto = monto;
            String cat = String.valueOf(etCat.getText()).trim();
            g.categoria = cat.isEmpty() ? null : cat;
            RetrofitClient.getApi().crearGasto(g).enqueue(new Callback<Void>() {
                @Override public void onResponse(Call<Void> c, Response<Void> r) {
                    if (r.isSuccessful()) { d.dismiss(); cargar(); }
                    else Ui.toast(GastosActivity.this, Net.error(r));
                }
                @Override public void onFailure(Call<Void> c, Throwable t) {
                    Ui.toast(GastosActivity.this, "Sin conexión. Revisa tu internet.");
                }
            });
        });
    }

    private void confirmarBorrar(Gasto g) {
        AlertDialog d = new MaterialAlertDialogBuilder(this).setTitle("Eliminar gasto")
                .setMessage("¿Eliminar «" + g.descripcion + "» por " + Ui.money(g.monto == null ? 0 : g.monto) + "?")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Eliminar", (a, b) -> RetrofitClient.getApi().eliminarGasto("eq." + g.id)
                        .enqueue(new Callback<Void>() {
                            @Override public void onResponse(Call<Void> c, Response<Void> r) {
                                if (r.isSuccessful()) cargar(); else Ui.toast(GastosActivity.this, Net.error(r));
                            }
                            @Override public void onFailure(Call<Void> c, Throwable t) {
                                Ui.toast(GastosActivity.this, "Sin conexión. Revisa tu internet.");
                            }
                        })).create();
        Ui.blurBehind(d);
        d.show();
    }

    private class Adapter extends RecyclerView.Adapter<Adapter.VH> {
        @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup p, int t) {
            return new VH(LayoutInflater.from(p.getContext()).inflate(R.layout.item_gasto, p, false));
        }
        @Override public void onBindViewHolder(@NonNull VH h, int i) {
            Gasto g = data.get(i);
            h.desc.setText(g.descripcion);
            h.monto.setText(Ui.money(g.monto == null ? 0 : g.monto));
            h.meta.setText((g.fecha == null ? "" : g.fecha) + (g.categoria == null ? "" : " · " + g.categoria));
            h.itemView.setOnLongClickListener(v -> { confirmarBorrar(g); return true; });
        }
        @Override public int getItemCount() { return data.size(); }

        class VH extends RecyclerView.ViewHolder {
            final TextView desc, monto, meta;
            VH(View v) {
                super(v);
                desc = v.findViewById(R.id.tvDescripcion); monto = v.findViewById(R.id.tvMonto);
                meta = v.findViewById(R.id.tvMeta);
            }
        }
    }
}
