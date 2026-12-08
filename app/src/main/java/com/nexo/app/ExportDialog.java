package com.nexo.app;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.nexo.app.api.RetrofitClient;
import com.nexo.app.models.Categoria;
import com.nexo.app.models.Gasto;
import com.nexo.app.models.Movimiento;
import com.nexo.app.models.Producto;
import com.nexo.app.models.Venta;
import com.nexo.app.util.Csv;
import com.nexo.app.util.Net;
import com.nexo.app.util.Ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Solo administrador: exporta datos a CSV (se abre en Excel / Google Sheets). */
public final class ExportDialog {
    private ExportDialog() {}

    public static void show(AppCompatActivity act) {
        String[] opciones = {"Ventas (con detalle y ganancia)", "Inventario", "Gastos", "Historial de inventario"};
        AlertDialog d = new MaterialAlertDialogBuilder(act).setTitle("Exportar a Excel")
                .setItems(opciones, (dlg, which) -> {
                    Ui.toast(act, "Preparando archivo…");
                    switch (which) {
                        case 0: ventas(act); break;
                        case 1: inventario(act); break;
                        case 2: gastos(act); break;
                        default: movimientos(act);
                    }
                }).setNegativeButton("Cancelar", null).create();
        Ui.blurBehind(d);
        d.show();
    }

    private static void ventas(AppCompatActivity act) {
        RetrofitClient.getApi().ventasExport().enqueue(cb(act, "ventas", (List<Venta> list) -> {
            List<String[]> rows = new ArrayList<>();
            rows.add(new String[]{"Fecha", "Vendedor", "Cliente", "Método de pago", "Estado", "Producto",
                    "Cantidad", "Precio unit.", "Costo unit.", "Subtotal", "Ganancia", "Total venta"});
            for (Venta v : list) {
                if (v.items == null || v.items.isEmpty()) continue;
                boolean ok = !v.anulada();
                for (Venta.Item it : v.items) {
                    int q = it.cantidad == null ? 0 : it.cantidad;
                    double pu = it.precioUnitario == null ? 0 : it.precioUnitario;
                    double cu = it.costoUnitario == null ? 0 : it.costoUnitario;
                    rows.add(new String[]{
                            Ui.fechaIso(v.creadoEn),
                            v.perfiles != null && v.perfiles.nombre != null ? v.perfiles.nombre : "",
                            v.cliente, v.metodoPago, ok ? "completada" : "anulada", it.nombre,
                            String.valueOf(q), Csv.num(pu), Csv.num(cu), Csv.num(pu * q),
                            ok ? Csv.num((pu - cu) * q) : "0.00", Csv.num(v.total)});
                }
            }
            return rows;
        }));
    }

    private static void inventario(AppCompatActivity act) {
        RetrofitClient.getApi().categorias("nombre.asc").enqueue(new Callback<List<Categoria>>() {
            @Override public void onResponse(Call<List<Categoria>> c, Response<List<Categoria>> rc) {
                Map<String, String> cat = new HashMap<>();
                if (rc.isSuccessful() && rc.body() != null) for (Categoria x : rc.body()) cat.put(x.id, x.nombre);
                RetrofitClient.getApi().productos("eq.true", "nombre.asc").enqueue(cb(act, "inventario", (List<Producto> list) -> {
                    List<String[]> rows = new ArrayList<>();
                    rows.add(new String[]{"Producto", "Categoría", "Precio", "Costo", "Margen unit.", "Stock",
                            "Stock mínimo", "Valor en venta", "Valor al costo"});
                    for (Producto p : list) {
                        rows.add(new String[]{p.nombre, cat.get(p.categoriaId), Csv.num(p.precio()), Csv.num(p.costo()),
                                Csv.num(p.precio() - p.costo()), String.valueOf(p.stock()), String.valueOf(p.minimo()),
                                Csv.num(p.precio() * p.stock()), Csv.num(p.costo() * p.stock())});
                    }
                    return rows;
                }));
            }
            @Override public void onFailure(Call<List<Categoria>> c, Throwable t) { Ui.toast(act, "Sin conexión. Revisa tu internet."); }
        });
    }

    private static void gastos(AppCompatActivity act) {
        RetrofitClient.getApi().gastos().enqueue(cb(act, "gastos", (List<Gasto> list) -> {
            List<String[]> rows = new ArrayList<>();
            rows.add(new String[]{"Fecha", "Descripción", "Categoría", "Monto"});
            for (Gasto g : list) rows.add(new String[]{g.fecha, g.descripcion, g.categoria, Csv.num(g.monto)});
            return rows;
        }));
    }

    private static void movimientos(AppCompatActivity act) {
        RetrofitClient.getApi().movimientosExport().enqueue(cb(act, "historial_inventario", (List<Movimiento> list) -> {
            List<String[]> rows = new ArrayList<>();
            rows.add(new String[]{"Fecha", "Producto", "Tipo", "Cantidad", "Stock anterior", "Stock nuevo",
                    "Precio anterior", "Precio nuevo", "Usuario", "Nota"});
            for (Movimiento m : list) {
                rows.add(new String[]{Ui.fechaIso(m.creadoEn), m.productoNombre, m.tipo,
                        m.cantidad == null ? "" : String.valueOf(m.cantidad),
                        m.stockAnterior == null ? "" : String.valueOf(m.stockAnterior),
                        m.stockNuevo == null ? "" : String.valueOf(m.stockNuevo),
                        Csv.num(m.precioAnterior), Csv.num(m.precioNuevo),
                        m.perfiles != null ? m.perfiles.nombre : "", m.nota});
            }
            return rows;
        }));
    }

    // ---- utilidades ----
    private interface Builder<T> { List<String[]> build(List<T> data); }

    private static <T> Callback<List<T>> cb(AppCompatActivity act, String nombre, Builder<T> b) {
        return new Callback<List<T>>() {
            @Override public void onResponse(Call<List<T>> c, Response<List<T>> r) {
                if (act.isFinishing()) return;
                if (!r.isSuccessful() || r.body() == null) { Ui.toast(act, Net.error(r)); return; }
                if (r.body().isEmpty()) { Ui.toast(act, "No hay datos para exportar"); return; }
                try { Csv.share(act, nombre, b.build(r.body())); }
                catch (Exception e) { Ui.toast(act, "No se pudo crear el archivo: " + e.getMessage()); }
            }
            @Override public void onFailure(Call<List<T>> c, Throwable t) {
                if (!act.isFinishing()) Ui.toast(act, "Sin conexión. Revisa tu internet.");
            }
        };
    }
}
