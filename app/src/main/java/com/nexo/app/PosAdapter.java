package com.nexo.app;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.nexo.app.models.Producto;
import com.nexo.app.util.Ui;

import java.util.ArrayList;
import java.util.List;

/** Cuadrícula de productos del punto de venta. */
public class PosAdapter extends RecyclerView.Adapter<PosAdapter.VH> {

    public interface OnAdd { void add(Producto p); }

    private final List<Producto> items = new ArrayList<>();
    private final OnAdd listener;

    public PosAdapter(OnAdd listener) { this.listener = listener; }

    public void submit(List<Producto> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull @Override
    public VH onCreateViewHolder(@NonNull ViewGroup p, int t) {
        return new VH(LayoutInflater.from(p.getContext()).inflate(R.layout.item_pos_producto, p, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int i) {
        Producto p = items.get(i);
        int enCarrito = Cart.qty(p.id);
        h.nombre.setText(p.nombre);
        h.precio.setText(Ui.money(p.precio()));
        boolean agotado = p.stock() <= 0;
        h.stock.setText(agotado ? "Agotado" : p.stock() + " disp.");
        h.stock.setBackgroundResource(agotado ? R.drawable.bg_badge_danger : p.stockBajo() ? R.drawable.bg_badge_warn : R.drawable.bg_badge);
        h.enCarrito.setVisibility(enCarrito > 0 ? View.VISIBLE : View.GONE);
        h.enCarrito.setText("×" + enCarrito);
        h.itemView.setAlpha(agotado ? 0.5f : 1f);
        h.itemView.setOnClickListener(v -> {
            if (!agotado) listener.add(p);
        });
    }

    @Override public int getItemCount() { return items.size(); }

    static class VH extends RecyclerView.ViewHolder {
        final TextView nombre, precio, stock, enCarrito;
        VH(View v) {
            super(v);
            nombre = v.findViewById(R.id.tvNombre);
            precio = v.findViewById(R.id.tvPrecio);
            stock = v.findViewById(R.id.tvStock);
            enCarrito = v.findViewById(R.id.tvEnCarrito);
        }
    }
}
