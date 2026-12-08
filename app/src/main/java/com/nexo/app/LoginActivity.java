package com.nexo.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.ProgressBar;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.nexo.app.api.RetrofitClient;
import com.nexo.app.api.SupabaseApi;
import com.nexo.app.config.SessionManager;
import com.nexo.app.models.AuthRequest;
import com.nexo.app.models.AuthResponse;
import com.nexo.app.util.Net;
import com.nexo.app.util.Ui;


import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LoginActivity extends AppCompatActivity {

    private TextInputEditText etEmail, etPassword;
    private MaterialButton btnLogin;
    private ProgressBar progress;
    private SessionManager session;
    private SupabaseApi api;
    private com.google.android.material.textfield.TextInputLayout tilNombre;
    private TextInputEditText etNombre;
    private android.widget.TextView tvToggle, tvOlvide;
    private boolean registro;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);
        Ui.insets(findViewById(R.id.root));

        session = RetrofitClient.session();
        api = RetrofitClient.getApi();

        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);
        progress = findViewById(R.id.progressBar);

        tilNombre = findViewById(R.id.tilNombre);
        etNombre = findViewById(R.id.etNombre);
        tvToggle = findViewById(R.id.tvToggle);

        btnLogin.setOnClickListener(v -> { if (registro) registrar(); else login(); });
        etPassword.setOnEditorActionListener((v, a, e) -> {
            if (a == EditorInfo.IME_ACTION_DONE) { btnLogin.performClick(); return true; }
            return false;
        });
        tvToggle.setOnClickListener(v -> setModoRegistro(!registro));
        tvOlvide = findViewById(R.id.tvOlvide);
        tvOlvide.setOnClickListener(v -> {
            Intent i = new Intent(this, RecuperarActivity.class);
            i.putExtra("email", String.valueOf(etEmail.getText()).trim());
            startActivity(i);
        });
        findViewById(R.id.btnTheme).setOnClickListener(v -> Ui.toggleTheme(this, session));
        String aviso = getIntent().getStringExtra("aviso");
        if (aviso != null) Ui.toast(this, aviso);
    }

    private void setModoRegistro(boolean on) {
        registro = on;
        tilNombre.setVisibility(on ? View.VISIBLE : View.GONE);
        btnLogin.setText(on ? "Crear cuenta" : "Ingresar");
        tvToggle.setText(on ? "¿Ya tienes cuenta? Ingresar" : "¿No tienes cuenta? Crear cuenta");
        tvOlvide.setVisibility(on ? View.GONE : View.VISIBLE);
    }

    /** Registro con confirmación por correo. Luego creas tu negocio o te unes a uno con su código. */
    private void registrar() {
        String nombre = String.valueOf(etNombre.getText()).trim();
        String email = String.valueOf(etEmail.getText()).trim();
        String pass = String.valueOf(etPassword.getText());
        if (nombre.isEmpty() || email.isEmpty() || pass.isEmpty()) { Ui.toast(this, "Completa nombre, correo y contraseña"); return; }
        if (pass.length() < 8) { Ui.toast(this, "La contraseña debe tener al menos 8 caracteres"); return; }
        loading(true);

        com.google.gson.JsonObject data = new com.google.gson.JsonObject();
        data.addProperty("nombre", nombre);
        com.google.gson.JsonObject body = new com.google.gson.JsonObject();
        body.addProperty("email", email);
        body.addProperty("password", pass);
        body.add("data", data);

        api.signup(body).enqueue(new Callback<com.google.gson.JsonObject>() {
            @Override public void onResponse(Call<com.google.gson.JsonObject> c, Response<com.google.gson.JsonObject> r) {
                loading(false);
                if (!r.isSuccessful()) { Ui.toast(LoginActivity.this, Net.error(r)); return; }
                new com.google.android.material.dialog.MaterialAlertDialogBuilder(LoginActivity.this)
                        .setTitle("Revisa tu correo")
                        .setMessage("Te enviamos un enlace de confirmación a " + email
                                + ". Ábrelo para activar tu cuenta y luego ingresa con tu correo y contraseña.")
                        .setPositiveButton("Entendido", (d, w) -> { setModoRegistro(false); etPassword.setText(""); })
                        .show();
            }
            @Override public void onFailure(Call<com.google.gson.JsonObject> c, Throwable t) {
                loading(false);
                Ui.toast(LoginActivity.this, "Sin conexión. Revisa tu internet.");
            }
        });
    }

    private void login() {
        String email = String.valueOf(etEmail.getText()).trim();
        String pass = String.valueOf(etPassword.getText());
        if (email.isEmpty() || pass.isEmpty()) { Ui.toast(this, "Completa correo y contraseña"); return; }
        loading(true);

        api.login(new AuthRequest(email, pass)).enqueue(new Callback<AuthResponse>() {
            @Override public void onResponse(Call<AuthResponse> c, Response<AuthResponse> r) {
                if (!r.isSuccessful() || r.body() == null || r.body().user == null) {
                    loading(false);
                    Ui.toast(LoginActivity.this, Net.error(r));
                    return;
                }
                session.saveTokens(r.body().accessToken, r.body().refreshToken, r.body().user.id);
                startActivity(new Intent(LoginActivity.this, AccesoActivity.class));   // 2FA, negocio y aprobación
                finish();
            }
            @Override public void onFailure(Call<AuthResponse> c, Throwable t) {
                loading(false);
                Ui.toast(LoginActivity.this, "Sin conexión. Revisa tu internet.");
            }
        });
    }

    private void loading(boolean on) {
        progress.setVisibility(on ? View.VISIBLE : View.GONE);
        btnLogin.setEnabled(!on);
    }
}
