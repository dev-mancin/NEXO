package com.nexo.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.nexo.app.Cart;
import com.nexo.app.PosActivity;
import com.nexo.app.PosAdapter;
import com.nexo.app.R;
import com.nexo.app.models.Categoria;
import com.nexo.app.models.Producto;
import com.nexo.app.util.Ui;

import java.util.ArrayList;
import java.util.List;

/** Pestaña "Vender": buscar/filtrar productos y armar el carrito. */
public class PosFragment extends BaseFragment {

    private final List<Producto> todos = new ArrayList<>();
    private String categoriaSel = null;      // null = todas
    private String query = "";
    private PosAdapter adapter;
    private ChipGroup chips;
    private View barra;
    private TextView tvInfo, tvTotal, tvVacio;
    private boolean cajaAbierta = true;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater i, @Nullable ViewGroup c, @Nullable Bundle s) {
        View v = i.inflate(R.layout.fragment_pos, c, false);
        chips = v.findViewById(R.id.chips);
        barra = v.findViewById(R.id.barraCarrito);
        tvInfo = v.findViewById(R.id.tvCarritoInfo);
        tvTotal = v.findViewById(R.id.tvCarritoTotal);
        tvVacio = v.findViewById(R.id.tvVacio);

        RecyclerView rv = v.findViewById(R.id.rv);
        rv.setLayoutManager(new GridLayoutManager(requireContext(), 2));
        adapter = new PosAdapter(p -> {
            if (!Cart.add(p)) toast("No hay más stock de " + p.nombre);
            adapter.notifyDataSetChanged();
            actualizarBarra();
        });
        rv.setAdapter(adapter);

        TextInputEditText et = v.findViewById(R.id.etBuscar);
        et.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence a, int b, int c2, int d) {}
            public void onTextChanged(CharSequence a, int b, int c2, int d) {}
            public void afterTextChanged(Editable e) { query = e.toString().trim().toLowerCase(); filtrar(); }
        });
        v.findViewById(R.id.btnVerCarrito).setOnClickListener(x ->
                startActivity(new Intent(requireContext(), PosActivity.class)));

        cargarCategorias();
        return v;
    }

    @Override public void onResume() {
        super.onResume();
        // Para vender hay que tener la caja abierta
        call(api().rpc("rest/v1/rpc/resumen_caja", new com.google.gson.JsonObject()), c -> {
            cajaAbierta = com.nexo.app.util.J.o(c) != null;
            filtrar();
        }, m -> {});
        cargarProductos();           // el stock cambia tras cada venta
    }

    private void cargarCategorias() {
        call(api().categorias("nombre.asc"), cats -> {
            chips.removeAllViews();
            addChip("Todas", null, true);
            if (cats != null) for (Categoria c : cats) addChip(c.nombre, c.id, false);
        }, this::toast);
    }

    private void addChip(String texto, String id, boolean checked) {
        Chip c = (Chip) getLayoutInflater().inflate(R.layout.chip_filtro, chips, false);
        c.setText(texto);
        c.setId(View.generateViewId());
        c.setChecked(checked);
        c.setOnClickListener(v -> { categoriaSel = id; filtrar(); });
        chips.addView(c);
    }

    private void cargarProductos() {
        call(api().productos("eq.true", "nombre.asc"), list -> {
            todos.clear();
            if (list != null) todos.addAll(list);
            // quitar del carrito lo que ya no exista o supere el stock actual
            for (int k = Cart.lines.size() - 1; k >= 0; k--) {
                com.nexo.app.models.CartLine l = Cart.lines.get(k);
                Producto actual = null;
                for (Producto p : todos) if (p.id.equals(l.producto.id)) { actual = p; break; }
                if (actual == null || actual.stock() <= 0) Cart.lines.remove(k);
                else if (l.cantidad > actual.stock()) l.cantidad = actual.stock();
            }
            filtrar();
        }, this::toast);
    }

    private void filtrar() {
        List<Producto> out = new ArrayList<>();
        for (Producto p : todos) {
            if (categoriaSel != null && !categoriaSel.equals(p.categoriaId)) continue;
            if (!query.isEmpty() && (p.nombre == null || !p.nombre.toLowerCase().contains(query))) continue;
            out.add(p);
        }
        if (!cajaAbierta) {
            out.clear();
            Cart.lines.clear();
            tvVacio.setText("Tu caja está cerrada.\nAbre la caja en la pestaña «Caja» para empezar a vender.");
            tvVacio.setVisibility(View.VISIBLE);
            adapter.submit(out);
            actualizarBarra();
            return;
        }
        tvVacio.setText("No hay productos para mostrar");
        adapter.submit(out);
        tvVacio.setVisibility(out.isEmpty() ? View.VISIBLE : View.GONE);
        actualizarBarra();
    }

    private void actualizarBarra() {
        int n = Cart.count();
        barra.setVisibility(n > 0 ? View.VISIBLE : View.GONE);
        tvInfo.setText(n + (n == 1 ? " producto" : " productos"));
        tvTotal.setText(Ui.money(Cart.total()));
    }
}
