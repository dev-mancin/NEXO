package com.nexo.app.ui;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.bumptech.glide.Glide;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.nexo.app.R;
import com.nexo.app.models.Categoria;
import com.nexo.app.models.Producto;
import com.nexo.app.util.Ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Inventario: todos lo ven; solo el administrador crea/edita/elimina productos y categorías. */
public class InventarioFragment extends BaseFragment {

    private final List<Producto> todos = new ArrayList<>();
    private final List<Producto> visibles = new ArrayList<>();
    private final List<Categoria> categorias = new ArrayList<>();
    private final Map<String, String> nombreCat = new HashMap<>();
    private String categoriaSel = null;
    private String query = "";

    private SwipeRefreshLayout swipe;
    private ChipGroup chips;
    private TextView tvVacio, tvResumen;
    private RecyclerView rv;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater i, @Nullable ViewGroup c, @Nullable Bundle s) {
        View v = i.inflate(R.layout.fragment_inventario, c, false);
        swipe = v.findViewById(R.id.swipe);
        chips = v.findViewById(R.id.chips);
        tvVacio = v.findViewById(R.id.tvVacio);
        tvResumen = v.findViewById(R.id.tvResumen);
        rv = v.findViewById(R.id.rv);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        rv.setAdapter(new Adapter());
        rv.setClipToPadding(false);

        swipe.setColorSchemeResources(R.color.nexo_primary);
        swipe.setProgressBackgroundColorSchemeResource(R.color.nexo_surface);
        swipe.setOnRefreshListener(this::cargarTodo);

        ((TextInputEditText) v.findViewById(R.id.etBuscar)).addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence a, int b, int c2, int d) {}
            public void onTextChanged(CharSequence a, int b, int c2, int d) {}
            public void afterTextChanged(Editable e) { query = e.toString().trim().toLowerCase(); filtrar(); }
        });

        ExtendedFloatingActionButton fab = v.findViewById(R.id.fab);
        fab.setVisibility(isAdmin() ? View.VISIBLE : View.GONE);
        fab.setOnClickListener(x -> dialogoProducto(null));
        cargarTodo();
        return v;
    }

    // ---------- Datos ----------
    private void cargarTodo() {
        swipe.setRefreshing(true);
        call(api().categorias("nombre.asc"), cats -> {
            categorias.clear();
            nombreCat.clear();
            if (cats != null) for (Categoria c : cats) { categorias.add(c); nombreCat.put(c.id, c.nombre); }
            pintarChips();
            call(api().productos("eq.true", "nombre.asc"), list -> {
                swipe.setRefreshing(false);
                todos.clear();
                if (list != null) todos.addAll(list);
                filtrar();
            }, m -> { swipe.setRefreshing(false); toast(m); });
        }, m -> { swipe.setRefreshing(false); toast(m); });
    }

    private void pintarChips() {
        chips.removeAllViews();
        addChip("Todas", null, categoriaSel == null);
        for (Categoria c : categorias) addChip(c.nombre, c, c.id.equals(categoriaSel));
        if (isAdmin()) {
            Chip add = (Chip) getLayoutInflater().inflate(R.layout.chip_filtro, chips, false);
            add.setText("+ Categoría");
            add.setCheckable(false);
            add.setOnClickListener(x -> dialogoCategoria(null));
            chips.addView(add);
        }
    }

    private void addChip(String texto, Object cat, boolean checked) {
        Chip c = (Chip) getLayoutInflater().inflate(R.layout.chip_filtro, chips, false);
        c.setText(texto);
        c.setId(View.generateViewId());
        c.setChecked(checked);
        final Categoria cat2 = cat instanceof Categoria ? (Categoria) cat : null;
        c.setOnClickListener(v -> { categoriaSel = cat2 == null ? null : cat2.id; filtrar(); });
        if (cat2 != null && isAdmin()) c.setOnLongClickListener(v -> { dialogoCategoria(cat2); return true; });
        chips.addView(c);
    }

    private void filtrar() {
        visibles.clear();
        int bajos = 0;
        for (Producto p : todos) {
            if (categoriaSel != null && !categoriaSel.equals(p.categoriaId)) continue;
            if (!query.isEmpty() && (p.nombre == null || !p.nombre.toLowerCase().contains(query))) continue;
            visibles.add(p);
            if (p.stockBajo()) bajos++;
        }
        rv.getAdapter().notifyDataSetChanged();
        tvVacio.setVisibility(visibles.isEmpty() ? View.VISIBLE : View.GONE);
        tvResumen.setText(visibles.size() + " productos" + (bajos > 0 ? " · " + bajos + " con stock bajo" : ""));
    }

    // ---------- Diálogos (admin) ----------
    private void dialogoCategoria(@Nullable Categoria edit) {
        View v = getLayoutInflater().inflate(R.layout.dialog_category_form, null);
        TextInputEditText et = v.findViewById(R.id.etNombre);
        if (edit != null) et.setText(edit.nombre);
        MaterialAlertDialogBuilder b = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(edit == null ? "Nueva categoría" : "Editar categoría")
                .setView(v).setNegativeButton("Cancelar", null)
                .setPositiveButton("Guardar", null);
        if (edit != null) b.setNeutralButton("Eliminar", null);
        AlertDialog d = b.create();
        Ui.blurBehind(d);
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x -> {
            String n = String.valueOf(et.getText()).trim();
            if (n.isEmpty()) { et.setError("Escribe un nombre"); return; }
            if (edit == null) {
                call(api().crearCategoria(new Categoria(n)), r -> { d.dismiss(); cargarTodo(); }, this::toast);
            } else {
                JsonObject o = new JsonObject(); o.addProperty("nombre", n);
                call(api().editarCategoria("eq." + edit.id, o), r -> { d.dismiss(); cargarTodo(); }, this::toast);
            }
        });
        if (edit != null) d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(x ->
                confirmar("Eliminar categoría", "Los productos de «" + edit.nombre + "» quedarán sin categoría.", () ->
                        call(api().eliminarCategoria("eq." + edit.id), r -> {
                            d.dismiss();
                            if (edit.id.equals(categoriaSel)) categoriaSel = null;
                            cargarTodo();
                        }, this::toast)));
    }

    private void dialogoProducto(@Nullable Producto edit) {
        View v = getLayoutInflater().inflate(R.layout.dialog_product_form, null);
        TextInputEditText etNombre = v.findViewById(R.id.etNombre), etDesc = v.findViewById(R.id.etDescripcion),
                etPrecio = v.findViewById(R.id.etPrecio), etStock = v.findViewById(R.id.etStock),
                etMin = v.findViewById(R.id.etStockMin), etImg = v.findViewById(R.id.etImagen),
                etCosto = v.findViewById(R.id.etCosto);
        AutoCompleteTextView dd = v.findViewById(R.id.ddCategoria);

        List<String> nombres = new ArrayList<>();
        nombres.add("Sin categoría");
        for (Categoria c : categorias) nombres.add(c.nombre);
        dd.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, nombres));
        final int[] sel = {0};
        dd.setOnItemClickListener((p, view, pos, id) -> sel[0] = pos);
        dd.setText(nombres.get(0), false);

        if (edit != null) {
            etNombre.setText(edit.nombre);
            etDesc.setText(edit.descripcion);
            etPrecio.setText(String.valueOf(edit.precio()));
            etStock.setText(String.valueOf(edit.stock()));
            etMin.setText(String.valueOf(edit.minimo()));
            etCosto.setText(String.valueOf(edit.costo()));
            etImg.setText(edit.imagenUrl);
            for (int k = 0; k < categorias.size(); k++) {
                if (categorias.get(k).id.equals(edit.categoriaId)) { sel[0] = k + 1; dd.setText(nombres.get(k + 1), false); }
            }
        } else {
            etStock.setText("0");
            etMin.setText("5");
            etCosto.setText("0");
        }

        MaterialAlertDialogBuilder b = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(edit == null ? "Nuevo producto" : "Editar producto")
                .setView(v).setNegativeButton("Cancelar", null).setPositiveButton("Guardar", null);
        if (edit != null) b.setNeutralButton("Eliminar", null);
        AlertDialog d = b.create();
        Ui.blurBehind(d);
        d.show();

        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x -> {
            String nombre = String.valueOf(etNombre.getText()).trim();
            double precio, costo; int stock, min;
            try {
                precio = Double.parseDouble(String.valueOf(etPrecio.getText()).trim());
                String cs = String.valueOf(etCosto.getText()).trim();
                costo = cs.isEmpty() ? 0 : Double.parseDouble(cs);
                stock = Integer.parseInt(String.valueOf(etStock.getText()).trim());
                min = Integer.parseInt(String.valueOf(etMin.getText()).trim());
            } catch (NumberFormatException e) { toast("Revisa precio y stock"); return; }
            if (nombre.isEmpty()) { etNombre.setError("Obligatorio"); return; }
            if (precio < 0 || stock < 0 || min < 0 || costo < 0) { toast("No se permiten valores negativos"); return; }
            String catId = sel[0] == 0 ? null : categorias.get(sel[0] - 1).id;
            String desc = String.valueOf(etDesc.getText()).trim();
            String img = String.valueOf(etImg.getText()).trim();

            if (edit == null) {
                Producto p = new Producto();
                p.nombre = nombre; p.precio = precio; p.costo = costo; p.stock = stock; p.stockMinimo = min;
                p.categoriaId = catId;
                p.descripcion = desc.isEmpty() ? null : desc;
                p.imagenUrl = img.isEmpty() ? null : img;
                call(api().crearProducto(p), r -> { d.dismiss(); toast("Producto creado"); cargarTodo(); }, this::toast);
            } else {
                JsonObject o = new JsonObject();
                o.addProperty("nombre", nombre); o.addProperty("precio", precio); o.addProperty("costo", costo);
                o.addProperty("stock", stock); o.addProperty("stock_minimo", min);
                if (catId == null) o.add("categoria_id", JsonNull.INSTANCE); else o.addProperty("categoria_id", catId);
                if (desc.isEmpty()) o.add("descripcion", JsonNull.INSTANCE); else o.addProperty("descripcion", desc);
                if (img.isEmpty()) o.add("imagen_url", JsonNull.INSTANCE); else o.addProperty("imagen_url", img);
                call(api().editarProducto("eq." + edit.id, o), r -> { d.dismiss(); toast("Producto actualizado"); cargarTodo(); }, this::toast);
            }
        });
        if (edit != null) d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(x ->
                confirmar("Eliminar producto", "¿Eliminar «" + edit.nombre + "»? El historial de ventas se conserva.", () ->
                        call(api().eliminarProducto("eq." + edit.id), r -> { d.dismiss(); toast("Producto eliminado"); cargarTodo(); }, this::toast)));
    }

    private void opciones(Producto p) {
        AlertDialog d = new MaterialAlertDialogBuilder(requireContext()).setTitle(p.nombre)
                .setItems(new String[]{"Reponer stock", "Editar producto"}, (dlg, which) -> {
                    if (which == 0) dialogoReponer(p); else dialogoProducto(p);
                }).create();
        Ui.blurBehind(d);
        d.show();
    }

    /** Ingreso de mercadería: suma al stock y queda en el historial con la nota/proveedor. */
    private void dialogoReponer(Producto p) {
        View v = getLayoutInflater().inflate(R.layout.dialog_reponer, null);
        ((TextView) v.findViewById(R.id.tvActual)).setText("Stock actual: " + p.stock() + " uds");
        TextInputEditText etCant = v.findViewById(R.id.etCantidad), etNota = v.findViewById(R.id.etNota);
        AlertDialog d = new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Reponer stock").setView(v)
                .setNegativeButton("Cancelar", null).setPositiveButton("Ingresar", null).create();
        Ui.blurBehind(d);
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x -> {
            int cant;
            try { cant = Integer.parseInt(String.valueOf(etCant.getText()).trim()); }
            catch (NumberFormatException e) { etCant.setError("Escribe una cantidad"); return; }
            if (cant <= 0) { etCant.setError("Debe ser mayor a 0"); return; }
            JsonObject o = new JsonObject();
            o.addProperty("p_producto", p.id);
            o.addProperty("p_cantidad", cant);
            String nota = String.valueOf(etNota.getText()).trim();
            if (!nota.isEmpty()) o.addProperty("p_nota", nota);
            call(api().reponerStock(o), nuevo -> {
                d.dismiss();
                toast("Stock actualizado: " + nuevo + " uds");
                cargarTodo();
            }, this::toast);
        });
    }

    private void confirmar(String titulo, String msg, Runnable ok) {
        AlertDialog d = new MaterialAlertDialogBuilder(requireContext()).setTitle(titulo).setMessage(msg)
                .setNegativeButton("Cancelar", null).setPositiveButton("Eliminar", (a, b) -> ok.run()).create();
        Ui.blurBehind(d);
        d.show();
    }

    // ---------- Lista ----------
    private class Adapter extends RecyclerView.Adapter<Adapter.VH> {
        @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup p, int t) {
            return new VH(LayoutInflater.from(p.getContext()).inflate(R.layout.item_producto, p, false));
        }
        @Override public void onBindViewHolder(@NonNull VH h, int i) {
            Producto p = visibles.get(i);
            h.nombre.setText(p.nombre);
            String cat = nombreCat.get(p.categoriaId);
            h.detalle.setText(cat == null ? "Sin categoría" : cat);
            h.precio.setText(Ui.money(p.precio()));
            h.stock.setText(p.stock() <= 0 ? "Agotado" : p.stock() + " uds");
            h.stock.setBackgroundResource(p.stock() <= 0 ? R.drawable.bg_badge_danger
                    : p.stockBajo() ? R.drawable.bg_badge_warn : R.drawable.bg_badge);
            if (p.imagenUrl != null && !p.imagenUrl.isEmpty()) {
                Glide.with(h.img).load(p.imagenUrl).centerCrop().into(h.img);
            } else {
                Glide.with(h.img).clear(h.img);
                h.img.setImageResource(R.drawable.ic_inventory);
            }
            h.itemView.setOnClickListener(isAdmin() ? v -> opciones(p) : null);
            h.itemView.setClickable(isAdmin());
        }
        @Override public int getItemCount() { return visibles.size(); }

        class VH extends RecyclerView.ViewHolder {
            final TextView nombre, detalle, precio, stock;
            final ImageView img;
            VH(View v) {
                super(v);
                nombre = v.findViewById(R.id.tvNombre); detalle = v.findViewById(R.id.tvDetalle);
                precio = v.findViewById(R.id.tvPrecio); stock = v.findViewById(R.id.tvStock);
                img = v.findViewById(R.id.ivImagen);
            }
        }
    }
}
