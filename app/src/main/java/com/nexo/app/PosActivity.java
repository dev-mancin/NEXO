package com.nexo.app;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.nexo.app.api.RetrofitClient;
import com.nexo.app.config.Constants;
import com.nexo.app.models.CartLine;
import com.nexo.app.util.Net;
import com.nexo.app.util.Ui;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Resumen del carrito, método de pago y confirmación (RPC registrar_venta, atómico en la BD). */
public class PosActivity extends AppCompatActivity {

    private CartAdapter adapter;
    private TextView tvTotal, tvVacio;
    private MaterialButton btnConfirmar;
    private ChipGroup chips;
    private TextInputEditText etCliente;
    private boolean enviando;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_pos);
        Ui.insets(findViewById(R.id.root));

        tvTotal = findViewById(R.id.tvTotal);
        tvVacio = findViewById(R.id.tvVacio);
        btnConfirmar = findViewById(R.id.btnConfirmar);
        etCliente = findViewById(R.id.etCliente);
        chips = findViewById(R.id.chipsPago);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        for (int i = 0; i < Constants.METODOS_PAGO.length; i++) {
            Chip c = (Chip) getLayoutInflater().inflate(R.layout.chip_filtro, chips, false);
            c.setId(View.generateViewId());
            c.setText(Ui.cap(Constants.METODOS_PAGO[i]));
            c.setTag(Constants.METODOS_PAGO[i]);
            chips.addView(c);
            if (i == 0) c.setChecked(true);
        }

        RecyclerView rv = findViewById(R.id.rvCarrito);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new CartAdapter(this::refrescar);
        rv.setAdapter(adapter);

        btnConfirmar.setOnClickListener(v -> confirmar());
        refrescar();
    }

    private void refrescar() {
        boolean vacio = Cart.lines.isEmpty();
        tvVacio.setVisibility(vacio ? View.VISIBLE : View.GONE);
        tvTotal.setText(Ui.money(Cart.total()));
        btnConfirmar.setEnabled(!vacio && !enviando);
    }

    private String metodo() {
        Chip c = findViewById(chips.getCheckedChipId());
        return c == null ? "efectivo" : (String) c.getTag();
    }

    private void confirmar() {
        if (Cart.lines.isEmpty() || enviando) return;
        JsonArray items = new JsonArray();
        for (CartLine l : Cart.lines) {
            JsonObject o = new JsonObject();
            o.addProperty("producto_id", l.producto.id);
            o.addProperty("cantidad", l.cantidad);
            items.add(o);
        }
        JsonObject body = new JsonObject();
        body.add("p_items", items);
        body.addProperty("p_metodo", metodo());
        String cliente = String.valueOf(etCliente.getText()).trim();
        if (!cliente.isEmpty()) body.addProperty("p_cliente", cliente);

        enviando = true;
        btnConfirmar.setEnabled(false);
        btnConfirmar.setText("Registrando…");
        RetrofitClient.getApi().registrarVenta(body).enqueue(new Callback<String>() {
            @Override public void onResponse(Call<String> c, Response<String> r) {
                enviando = false;
                if (r.isSuccessful()) {
                    Ui.toast(PosActivity.this, "Venta registrada · " + Ui.money(Cart.total()));
                    Cart.clear();
                    finish();
                } else {
                    btnConfirmar.setText("Confirmar venta");
                    Ui.toast(PosActivity.this, Net.error(r));
                    refrescar();
                }
            }
            @Override public void onFailure(Call<String> c, Throwable t) {
                enviando = false;
                btnConfirmar.setText("Confirmar venta");
                Ui.toast(PosActivity.this, "Sin conexión. La venta NO se registró.");
                refrescar();
            }
        });
    }
}
