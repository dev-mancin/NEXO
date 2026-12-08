package com.nexo.app;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.nexo.app.models.CartLine;
import com.nexo.app.util.Ui;

/** Líneas del carrito en la pantalla de cobro (+ / − / quitar). */
public class CartAdapter extends RecyclerView.Adapter<CartAdapter.VH> {

    public interface OnChange { void changed(); }

    private final OnChange listener;

    public CartAdapter(OnChange listener) { this.listener = listener; }

    @NonNull @Override
    public VH onCreateViewHolder(@NonNull ViewGroup p, int t) {
        return new VH(LayoutInflater.from(p.getContext()).inflate(R.layout.cart_item_row, p, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int i) {
        CartLine l = Cart.lines.get(i);
        h.nombre.setText(l.producto.nombre);
        h.detalle.setText(Ui.money(l.producto.precio()) + " c/u");
        h.cantidad.setText(String.valueOf(l.cantidad));
        h.subtotal.setText(Ui.money(l.subtotal()));
        h.mas.setEnabled(l.cantidad < l.producto.stock());
        h.mas.setAlpha(h.mas.isEnabled() ? 1f : 0.35f);
        h.mas.setOnClickListener(v -> {
            int pos = h.getBindingAdapterPosition();
            if (pos < 0) return;
            CartLine cl = Cart.lines.get(pos);
            if (cl.cantidad < cl.producto.stock()) cl.cantidad++;
            notifyItemChanged(pos);
            listener.changed();
        });
        h.menos.setOnClickListener(v -> {
            int pos = h.getBindingAdapterPosition();
            if (pos < 0) return;
            CartLine cl = Cart.lines.get(pos);
            if (cl.cantidad > 1) { cl.cantidad--; notifyItemChanged(pos); }
            else { Cart.lines.remove(pos); notifyItemRemoved(pos); }
            listener.changed();
        });
    }

    @Override public int getItemCount() { return Cart.lines.size(); }

    static class VH extends RecyclerView.ViewHolder {
        final TextView nombre, detalle, cantidad, subtotal;
        final ImageButton mas, menos;
        VH(View v) {
            super(v);
            nombre = v.findViewById(R.id.tvNombre);
            detalle = v.findViewById(R.id.tvDetalle);
            cantidad = v.findViewById(R.id.tvCantidad);
            subtotal = v.findViewById(R.id.tvSubtotal);
            mas = v.findViewById(R.id.btnMas);
            menos = v.findViewById(R.id.btnMenos);
        }
    }
}
