package com.nexo.app;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.nexo.app.api.RetrofitClient;
import com.nexo.app.config.SessionManager;
import com.nexo.app.util.Ui;

/** Pantalla de arranque: enruta a la compuerta de acceso (sesión válida) o Login. */
public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        Ui.insets(findViewById(R.id.root));

        SessionManager s = RetrofitClient.session();
        boolean ready = s.isLoggedIn();
        findViewById(R.id.root).postDelayed(() -> {
            startActivity(new Intent(this, ready ? AccesoActivity.class : LoginActivity.class));
            finish();
        }, 450);
    }
}
