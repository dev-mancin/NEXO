package com.nexo.app;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.gson.JsonObject;
import com.nexo.app.api.RetrofitClient;
import com.nexo.app.util.Net;
import com.nexo.app.util.Ui;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Recuperar contraseña, paso 2: se abre desde el enlace del correo
 * (nexo://reset#access_token=...&type=recovery) y fija la contraseña nueva.
 */
public class NuevaClaveActivity extends AppCompatActivity {

    private String accessToken;
    private TextInputEditText etClave, etClave2;
    private MaterialButton btnGuardar;
    private ProgressBar progress;
    private TextView tvInfo;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_nueva_clave);
        Ui.insets(findViewById(R.id.root));

        etClave = findViewById(R.id.etClave);
        etClave2 = findViewById(R.id.etClave2);
        btnGuardar = findViewById(R.id.btnGuardar);
        progress = findViewById(R.id.progressBar);
        tvInfo = findViewById(R.id.tvInfo);
        findViewById(R.id.btnBack).setOnClickListener(v -> irALogin());

        leerEnlace(getIntent().getData());
        btnGuardar.setOnClickListener(v -> guardar());
    }

    /** El token llega en el fragmento (#...), no en la query. */
    private void leerEnlace(Uri data) {
        String frag = data == null ? null : data.getFragment();
        if (frag == null) frag = data == null ? null : data.getQuery();
        Uri p = Uri.parse("x://x?" + (frag == null ? "" : frag));
        accessToken = p.getQueryParameter("access_token");
        String error = p.getQueryParameter("error_description");

        if (accessToken == null) {
            tvInfo.setText(error != null ? "El enlace no es válido o ya venció. Pide uno nuevo desde «¿Olvidaste tu contraseña?»."
                    : "Abre esta pantalla desde el enlace del correo de recuperación.");
            btnGuardar.setEnabled(false);
            findViewById(R.id.grupoClave).setVisibility(View.GONE);
        }
    }

    private void guardar() {
        String c1 = String.valueOf(etClave.getText());
        String c2 = String.valueOf(etClave2.getText());
        if (c1.length() < 6) { Ui.toast(this, "La contraseña debe tener al menos 6 caracteres"); return; }
        if (!c1.equals(c2)) { Ui.toast(this, "Las contraseñas no coinciden"); return; }

        progress.setVisibility(View.VISIBLE);
        btnGuardar.setEnabled(false);
        JsonObject b = new JsonObject();
        b.addProperty("password", c1);
        RetrofitClient.getApi().updateUser("Bearer " + accessToken, b).enqueue(new Callback<JsonObject>() {
            @Override public void onResponse(Call<JsonObject> c, Response<JsonObject> r) {
                progress.setVisibility(View.GONE);
                if (!r.isSuccessful()) {
                    btnGuardar.setEnabled(true);
                    Ui.toast(NuevaClaveActivity.this, Net.error(r));
                    return;
                }
                Ui.toast(NuevaClaveActivity.this, "Contraseña actualizada. Ya puedes ingresar.");
                RetrofitClient.session().clear();     // por si había otra sesión abierta
                irALogin();
            }
            @Override public void onFailure(Call<JsonObject> c, Throwable t) {
                progress.setVisibility(View.GONE);
                btnGuardar.setEnabled(true);
                Ui.toast(NuevaClaveActivity.this, "Sin conexión. Revisa tu internet.");
            }
        });
    }

    private void irALogin() {
        Intent i = new Intent(this, LoginActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        finish();
    }
}
