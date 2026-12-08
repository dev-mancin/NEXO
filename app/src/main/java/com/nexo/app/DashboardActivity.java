package com.nexo.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.PopupMenu;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.gson.JsonObject;
import com.nexo.app.api.RetrofitClient;
import com.nexo.app.config.SessionManager;
import com.nexo.app.ui.CajaFragment;
import com.nexo.app.ui.DashboardFragment;
import com.nexo.app.ui.InventarioFragment;
import com.nexo.app.ui.PlatNegociosFragment;
import com.nexo.app.ui.PlatNovedadesFragment;
import com.nexo.app.ui.PlatResumenFragment;
import com.nexo.app.ui.PlatUsuariosFragment;
import com.nexo.app.ui.PosFragment;
import com.nexo.app.ui.VentasFragment;
import com.nexo.app.util.Api;
import com.nexo.app.util.J;
import com.nexo.app.util.Ui;
import com.nexo.app.util.Vw;

/** Contenedor principal: cabecera (campana, tema, menú) + pestañas inferiores según el rol. */
public class DashboardActivity extends AppCompatActivity {

    private SessionManager session;
    private TextView tvTitulo, tvRol, tvMarca, tvBell;
    private ImageButton btnTheme;
    private boolean plat;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        session = RetrofitClient.session();
        if (!session.isLoggedIn()) { irAAcceso(); return; }
        plat = session.isPlataforma();

        setContentView(R.layout.activity_dashboard);
        Ui.insets(findViewById(R.id.root));

        tvTitulo = findViewById(R.id.tvTitulo);
        tvRol = findViewById(R.id.tvRol);
        tvMarca = findViewById(R.id.tvMarca);
        tvBell = findViewById(R.id.tvBell);
        btnTheme = findViewById(R.id.btnTheme);
        pintarCabecera();

        btnTheme.setOnClickListener(v -> Ui.toggleTheme(this, session));
        findViewById(R.id.btnMenu).setOnClickListener(this::abrirMenu);
        findViewById(R.id.btnBell).setOnClickListener(v -> Novedades.mostrar(this, this::pintarCampana));

        BottomNavigationView nav = findViewById(R.id.bottomNav);
        nav.getMenu().clear();
        nav.inflateMenu(plat ? R.menu.menu_plataforma : R.menu.menu_bottom);
        nav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            Fragment f = id == R.id.nav_pos ? new PosFragment()
                    : id == R.id.nav_inventario ? new InventarioFragment()
                    : id == R.id.nav_ventas ? new VentasFragment()
                    : id == R.id.nav_caja ? new CajaFragment()
                    : id == R.id.nav_p_resumen ? new PlatResumenFragment()
                    : id == R.id.nav_p_negocios ? new PlatNegociosFragment()
                    : id == R.id.nav_p_usuarios ? new PlatUsuariosFragment()
                    : id == R.id.nav_p_novedades ? new PlatNovedadesFragment()
                    : new DashboardFragment();
            getSupportFragmentManager().beginTransaction()
                    .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
                    .replace(R.id.container, f).commit();
            return true;
        });
        if (savedInstanceState == null) nav.setSelectedItemId(plat ? R.id.nav_p_resumen : R.id.nav_dashboard);

        validarEstado();
        Novedades.cargar(this, this::pintarCampana);
        Novedades.chequearVersion(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (session != null && !session.isLoggedIn()) irAAcceso();   // el refresh falló y se limpió la sesión
    }

    private void pintarCampana() {
        int n = Novedades.sinLeer();
        tvBell.setVisibility(n > 0 ? View.VISIBLE : View.GONE);
        tvBell.setText(n > 9 ? "9+" : String.valueOf(n));
    }

    private void pintarCabecera() {
        String n = session.getNombre();
        tvTitulo.setText("Hola, " + (n.isEmpty() ? "equipo" : Ui.cap(n)));
        tvRol.setText(plat ? "Plataforma" : session.isAdmin() ? "Administrador" : "Vendedor");
        tvMarca.setText(!plat && !session.getNegocioNombre().isEmpty() ? "NEXO · " + session.getNegocioNombre().toUpperCase() : "NEXO");
        btnTheme.setImageResource(Ui.isDark(this) ? R.drawable.ic_sun : R.drawable.ic_moon);
    }

    /** Al abrir: si cambió el rol, el negocio o el acceso, vuelve a la compuerta de seguridad. */
    private void validarEstado() {
        Api.run(Api.rpc("mi_estado", null), this, e -> {
            JsonObject est = J.o(e);
            if (est == null) return;
            String rolAntes = session.getRol(), negAntes = session.getNegocioId();
            session.saveEstado(est);
            if (!AccesoActivity.puedeEntrar(session, est)) { irAAcceso(); return; }
            if (!rolAntes.equals(session.getRol()) || !negAntes.equals(session.getNegocioId())) recreate();
        }, m -> {});
    }

    private void abrirMenu(View anchor) {
        PopupMenu m = new PopupMenu(this, anchor);
        m.getMenuInflater().inflate(R.menu.menu_main, m.getMenu());
        boolean adm = session.isAdmin() && !plat;
        m.getMenu().findItem(R.id.action_equipo).setVisible(adm);
        m.getMenu().findItem(R.id.action_minegocio).setVisible(adm);
        m.getMenu().findItem(R.id.action_movimientos).setVisible(adm);
        m.getMenu().findItem(R.id.action_gastos).setVisible(adm);
        m.getMenu().findItem(R.id.action_exportar).setVisible(adm);
        m.getMenu().findItem(R.id.action_backup).setVisible(adm);
        m.getMenu().findItem(R.id.action_modo).setVisible(session.isSuper() && session.tieneNegocio());
        m.getMenu().findItem(R.id.action_modo).setTitle(plat ? "Ir a mi negocio" : "Ir al panel de la plataforma");
        m.setOnMenuItemClickListener(i -> {
            int id = i.getItemId();
            if (id == R.id.action_logout) {
                new MaterialAlertDialogBuilder(this).setTitle("Cerrar sesión")
                        .setMessage("¿Quieres salir de NEXO?")
                        .setNegativeButton("Cancelar", null)
                        .setPositiveButton("Salir", (d, w) -> { Cart.clear(); session.clear(); irAAcceso(); })
                        .show();
            } else if (id == R.id.action_gastos) {
                startActivity(new Intent(this, GastosActivity.class));
            } else if (id == R.id.action_exportar) {
                ExportDialog.show(this);
            } else if (id == R.id.action_backup) {
                BackupManager.show(this);
            } else if (id == R.id.action_movimientos) {
                startActivity(new Intent(this, MovimientosActivity.class));
            } else if (id == R.id.action_equipo) {
                EquipoDialog.show(this);
            } else if (id == R.id.action_minegocio) {
                miNegocio();
            } else if (id == R.id.action_novedades) {
                Novedades.mostrar(this, this::pintarCampana);
            } else if (id == R.id.action_modo) {
                session.setPlataforma(!plat);
                Cart.clear();
                recreate();
            }
            return true;
        });
        m.show();
    }

    /** Editar nombre y rubro del negocio. */
    private void miNegocio() {
        android.widget.LinearLayout f = Vw.col(this);
        f.setPadding(Vw.dp(this, 20), Vw.dp(this, 4), Vw.dp(this, 20), 0);
        com.google.android.material.textfield.TextInputLayout nombre = Vw.input(this, "Nombre del negocio", android.text.InputType.TYPE_CLASS_TEXT);
        nombre.getEditText().setText(session.getNegocioNombre());
        android.widget.Spinner rubro = new android.widget.Spinner(this);
        rubro.setAdapter(new android.widget.ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, com.nexo.app.config.Constants.RUBROS));
        com.google.android.material.textfield.TextInputLayout otro = Vw.input(this, "¿Cuál es tu rubro?", android.text.InputType.TYPE_CLASS_TEXT);
        otro.setVisibility(View.GONE);
        rubro.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> p, View v, int pos, long id) {
                otro.setVisibility("Otro".equals(com.nexo.app.config.Constants.RUBROS[pos]) ? View.VISIBLE : View.GONE);
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> p) {}
        });
        f.addView(nombre); f.addView(Vw.espacio(this, 8)); f.addView(rubro); f.addView(otro);
        androidx.appcompat.app.AlertDialog d = new MaterialAlertDialogBuilder(this).setTitle("Mi negocio").setView(f)
                .setNegativeButton("Cancelar", null).setPositiveButton("Guardar", null).create();
        Ui.blurBehind(d);
        d.show();
        d.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String r = "Otro".equals(com.nexo.app.config.Constants.RUBROS[rubro.getSelectedItemPosition()]) ? Vw.val(otro)
                    : com.nexo.app.config.Constants.RUBROS[rubro.getSelectedItemPosition()];
            if (Vw.val(nombre).length() < 2 || r.length() < 2) { Ui.toast(this, "Nombre y rubro son obligatorios"); return; }
            v.setEnabled(false);
            Api.run(Api.rpc("actualizar_negocio", J.obj("p_nombre", Vw.val(nombre), "p_rubro", r)), this, x -> {
                d.dismiss();
                Ui.toast(this, "Negocio actualizado");
                Api.run(Api.rpc("mi_estado", null), this, e -> { if (J.o(e) != null) session.saveEstado(J.o(e)); recreate(); }, mm -> recreate());
            }, msg -> { v.setEnabled(true); Ui.toast(this, msg); });
        });
    }

    private void irAAcceso() {
        Intent i = new Intent(this, session != null && session.isLoggedIn() ? AccesoActivity.class : LoginActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        finish();
    }
}
