package com.nexo.app;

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
 * Recuperar contraseña, paso 1: Supabase envía un correo con un enlace.
 * Al tocarlo se abre la app (nexo://reset) en NuevaClaveActivity.
 */
public class RecuperarActivity extends AppCompatActivity {

    public static final String REDIRECT = "nexo://reset";

    private TextInputEditText etEmail;
    private MaterialButton btnEnviar;
    private ProgressBar progress;
    private TextView tvInfo;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_recuperar);
        Ui.insets(findViewById(R.id.root));

        etEmail = findViewById(R.id.etEmail);
        btnEnviar = findViewById(R.id.btnEnviar);
        progress = findViewById(R.id.progressBar);
        tvInfo = findViewById(R.id.tvInfo);

        String pre = getIntent().getStringExtra("email");
        if (pre != null) etEmail.setText(pre);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        btnEnviar.setOnClickListener(v -> enviar());
    }

    private void enviar() {
        String email = String.valueOf(etEmail.getText()).trim();
        if (email.isEmpty()) { Ui.toast(this, "Escribe tu correo"); return; }
        progress.setVisibility(View.VISIBLE);
        btnEnviar.setEnabled(false);

        JsonObject b = new JsonObject();
        b.addProperty("email", email);
        RetrofitClient.getApi().recover(REDIRECT, b).enqueue(new Callback<JsonObject>() {
            @Override public void onResponse(Call<JsonObject> c, Response<JsonObject> r) {
                progress.setVisibility(View.GONE);
                btnEnviar.setEnabled(true);
                if (!r.isSuccessful()) { Ui.toast(RecuperarActivity.this, Net.error(r)); return; }
                btnEnviar.setText("Reenviar correo");
                tvInfo.setText("Si el correo está registrado, te enviamos un enlace. Ábrelo desde este mismo celular "
                        + "(revisa también spam) y la app te pedirá tu contraseña nueva.");
            }
            @Override public void onFailure(Call<JsonObject> c, Throwable t) {
                progress.setVisibility(View.GONE);
                btnEnviar.setEnabled(true);
                Ui.toast(RecuperarActivity.this, "Sin conexión. Revisa tu internet.");
            }
        });
    }
}
