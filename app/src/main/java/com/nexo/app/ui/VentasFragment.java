package com.nexo.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.chip.ChipGroup;
import com.nexo.app.R;
import com.nexo.app.models.Venta;
import com.nexo.app.util.Ui;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** Historial de ventas: el vendedor ve las suyas, el administrador las de todos (lo impone RLS). */
public class VentasFragment extends BaseFragment {

    private final List<Venta> data = new ArrayList<>();
    private SwipeRefreshLayout swipe;
    private TextView tvVacio, tvResumen;
    private RecyclerView rv;
    private int dias = 0;     // 0 = hoy, 7, 30, -1 = todo

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater i, @Nullable ViewGroup c, @Nullable Bundle s) {
        View v = i.inflate(R.layout.fragment_ventas, c, false);
        swipe = v.findViewById(R.id.swipe);
        tvVacio = v.findViewById(R.id.tvVacio);
        tvResumen = v.findViewById(R.id.tvResumen);
        rv = v.findViewById(R.id.rv);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        rv.setAdapter(new Adapter());

        swipe.setColorSchemeResources(R.color.nexo_primary);
        swipe.setProgressBackgroundColorSchemeResource(R.color.nexo_surface);
        swipe.setOnRefreshListener(this::cargar);

        ChipGroup g = v.findViewById(R.id.chips);
        g.setOnCheckedStateChangeListener((grp, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            dias = id == R.id.chipHoy ? 0 : id == R.id.chip7 ? 7 : id == R.id.chip30 ? 30 : -1;
            cargar();
        });
        cargar();
        return v;
    }

    private String desdeFiltro() {
        if (dias < 0) return null;
        Calendar cal = Calendar.getInstance();       // inicio de día local → UTC
        cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0);
        cal.add(Calendar.DAY_OF_YEAR, -dias);
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return "gte." + f.format(cal.getTime());
    }

    private void cargar() {
        swipe.setRefreshing(true);
        call(api().ventas(desdeFiltro()), list -> {
            swipe.setRefreshing(false);
            data.clear();
            if (list != null) data.addAll(list);
            rv.getAdapter().notifyDataSetChanged();
            tvVacio.setVisibility(data.isEmpty() ? View.VISIBLE : View.GONE);
            double total = 0;
            int n = 0;
            for (Venta ve : data) if (!ve.anulada()) { total += ve.total == null ? 0 : ve.total; n++; }
            tvResumen.setText(n + (n == 1 ? " venta · " : " ventas · ") + Ui.money(total));
        }, msg -> { swipe.setRefreshing(false); toast(msg); });
    }

    /** Anular venta: devuelve el stock y deja la venta marcada (no se borra). */
    private void dialogoAnular(Venta v) {
        View view = getLayoutInflater().inflate(R.layout.dialog_motivo, null);
        ((TextView) view.findViewById(R.id.tvResumen)).setText(
                "Se devolverá el stock de " + (v.items == null ? 0 : v.items.size())
                        + " producto(s) y la venta dejará de contar en los totales.");
        com.google.android.material.textfield.TextInputEditText et = view.findViewById(R.id.etMotivo);
        androidx.appcompat.app.AlertDialog d = new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setTitle("Anular venta de " + Ui.money(v.total == null ? 0 : v.total))
                .setView(view).setNegativeButton("Cancelar", null)
                .setPositiveButton("Anular venta", (a, b) -> {
                    com.google.gson.JsonObject o = new com.google.gson.JsonObject();
                    o.addProperty("p_venta", v.id);
                    String motivo = String.valueOf(et.getText()).trim();
                    if (!motivo.isEmpty()) o.addProperty("p_motivo", motivo);
                    call(api().anularVenta(o), r -> { toast("Venta anulada, stock devuelto"); cargar(); }, this::toast);
                }).create();
        Ui.blurBehind(d);
        d.show();
    }

    private class Adapter extends RecyclerView.Adapter<Adapter.VH> {
        @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup p, int t) {
            return new VH(LayoutInflater.from(p.getContext()).inflate(R.layout.item_venta, p, false));
        }
        @Override public void onBindViewHolder(@NonNull VH h, int i) {
            Venta v = data.get(i);
            h.total.setText(Ui.money(v.total == null ? 0 : v.total));
            h.total.setPaintFlags(v.anulada() ? h.total.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG
                    : h.total.getPaintFlags() & ~android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
            h.total.setAlpha(v.anulada() ? 0.5f : 1f);
            h.fecha.setText(Ui.fecha(v.creadoEn));
            h.metodo.setText(v.anulada() ? "ANULADA" : Ui.cap(v.metodoPago));
            h.metodo.setBackgroundResource(v.anulada() ? R.drawable.bg_badge_danger : R.drawable.bg_badge);
            h.metodo.setTextColor(requireContext().getColor(v.anulada() ? R.color.nexo_danger : R.color.nexo_primary));
            boolean puedeAnular = isAdmin() && !v.anulada();
            h.itemView.setClickable(puedeAnular);
            h.itemView.setOnClickListener(puedeAnular ? x -> dialogoAnular(v) : null);
            StringBuilder sb = new StringBuilder();
            if (v.items != null) for (Venta.Item it : v.items) {
                if (sb.length() > 0) sb.append("\n");
                sb.append(it.cantidad).append(" × ").append(it.nombre);
            }
            h.items.setText(sb);
            String quien = isAdmin() && v.perfiles != null && v.perfiles.nombre != null ? "Vendedor: " + Ui.cap(v.perfiles.nombre) : "";
            if (v.cliente != null && !v.cliente.isEmpty()) quien += (quien.isEmpty() ? "" : " · ") + "Cliente: " + v.cliente;
            if (v.anulada() && v.motivoAnulacion != null && !v.motivoAnulacion.isEmpty())
                quien += (quien.isEmpty() ? "" : " · ") + "Motivo: " + v.motivoAnulacion;
            if (isAdmin() && !v.anulada()) quien += (quien.isEmpty() ? "" : " · ") + "Toca para anular";
            h.quien.setText(quien);
            h.quien.setVisibility(quien.isEmpty() ? View.GONE : View.VISIBLE);
        }
        @Override public int getItemCount() { return data.size(); }

        class VH extends RecyclerView.ViewHolder {
            final TextView total, fecha, metodo, items, quien;
            VH(View v) {
                super(v);
                total = v.findViewById(R.id.tvTotal); fecha = v.findViewById(R.id.tvFecha);
                metodo = v.findViewById(R.id.tvMetodo); items = v.findViewById(R.id.tvItems);
                quien = v.findViewById(R.id.tvQuien);
            }
        }
    }
}
