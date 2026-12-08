package com.nexo.app;

import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.textfield.TextInputLayout;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.nexo.app.api.RetrofitClient;
import com.nexo.app.config.Constants;
import com.nexo.app.config.SessionManager;
import com.nexo.app.util.Api;
import com.nexo.app.util.J;
import com.nexo.app.util.Ui;
import com.nexo.app.util.Vw;

/**
 * Compuerta de acceso tras iniciar sesión: verificación en dos pasos (solo administradores),
 * creación/unión a un negocio y espera de aprobación. Cuando todo está en regla abre el Dashboard.
 */
public class AccesoActivity extends AppCompatActivity {

    private SessionManager session;
    private LinearLayout box;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        session = RetrofitClient.session();
        if (!session.isLoggedIn()) { irALogin(null); return; }

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(ContextCompat.getColor(this, R.color.nexo_bg_app));
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        LinearLayout centro = new LinearLayout(this);
        centro.setGravity(Gravity.CENTER);
        centro.setOrientation(LinearLayout.VERTICAL);
        int p = Vw.dp(this, 20);
        centro.setPadding(p, p, p, p);
        box = Vw.card(this);
        box.setPadding(Vw.dp(this, 22), Vw.dp(this, 22), Vw.dp(this, 22), Vw.dp(this, 22));
        centro.addView(box);
        sv.addView(centro, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(sv);
        setContentView(root);
        Ui.insets(root);
        entrar();
    }

    /** ¿Cumple todo lo necesario para usar la app? (misma lógica de la compuerta; la usa el Dashboard al reabrir). */
    public static boolean puedeEntrar(SessionManager s, JsonObject est) {
        JsonObject neg = J.o(est.get("negocio"));
        boolean admin = "administrador".equals(J.s(est, "rol")), sup = J.b(est, "es_superadmin");
        boolean activo = !est.has("activo") || J.b(est, "activo"), pendiente = J.b(est, "pendiente");
        if (!activo || pendiente) return false;
        if ((sup || admin) && !"aal2".equals(s.getAal())) return false;
        if (neg == null) return sup;
        return sup || "aprobado".equals(J.s(neg, "estado"));
    }

    // ---------- flujo ----------
    private void entrar() {
        cargando();
        Api.run(Api.rpc("mi_estado", null), this, e -> {
            JsonObject est = J.o(e);
            if (est == null) { error("No se encontró tu perfil."); return; }
            session.saveEstado(est);
            JsonObject neg = J.o(est.get("negocio"));
            boolean admin = "administrador".equals(J.s(est, "rol")), sup = J.b(est, "es_superadmin");
            boolean activo = !est.has("activo") || J.b(est, "activo"), pendiente = J.b(est, "pendiente");
            if (!activo && !pendiente) { irALogin("Tu cuenta está desactivada. Habla con el administrador de tu negocio."); return; }
            if ((sup || admin) && !"aal2".equals(session.getAal())) { mfa(); return; }
            if (neg == null && !sup) { onboarding(); return; }
            if (neg != null && !sup && !"aprobado".equals(J.s(neg, "estado"))) { espera(false, neg); return; }
            if (pendiente) { espera(true, neg); return; }
            startActivity(new Intent(this, DashboardActivity.class));
            finish();
        }, this::error);
    }

    private void irALogin(String aviso) {
        session.clear();
        Cart.clear();
        Intent i = new Intent(this, LoginActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        if (aviso != null) i.putExtra("aviso", aviso);
        startActivity(i);
        finish();
    }

    // ---------- pantallas ----------
    private void pantalla(String titulo, String sub, View... vistas) {
        box.removeAllViews();
        TextView logo = Vw.text(this, "NEXO", 13, R.color.nexo_primary, true);
        logo.setLetterSpacing(0.16f);
        box.addView(logo);
        TextView t = Vw.text(this, titulo, 22, R.color.nexo_text_primary, true);
        box.addView(t);
        if (sub != null && !sub.isEmpty()) box.addView(Vw.muted(this, sub));
        box.addView(Vw.espacio(this, 10));
        for (View v : vistas) box.addView(v);
        TextView salir = Vw.text(this, "Cerrar sesión", 14, R.color.nexo_primary, true);
        salir.setGravity(Gravity.END);
        salir.setPadding(0, Vw.dp(this, 16), 0, 0);
        salir.setOnClickListener(v -> irALogin(null));
        box.addView(salir, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void cargando() {
        box.removeAllViews();
        ProgressBar pb = new ProgressBar(this);
        box.setGravity(Gravity.CENTER);
        box.addView(pb);
    }

    private void error(String msg) {
        pantalla("No se pudo continuar", "", Vw.body(this, msg), Vw.espacio(this, 12), Vw.btn(this, "Reintentar", 0, v -> entrar()));
    }

    // ---------- verificación en dos pasos ----------
    private void mfa() {
        cargando();
        Api.run(RetrofitClient.getApi().usuario(), this, u -> {
            String verificado = null;
            JsonArray fs = u != null && u.has("factors") && u.get("factors").isJsonArray() ? u.getAsJsonArray("factors") : new JsonArray();
            for (JsonElement fe : fs) {
                JsonObject f = fe.getAsJsonObject();
                if (!"totp".equals(J.s(f, "factor_type"))) continue;
                if ("verified".equals(J.s(f, "status"))) verificado = J.s(f, "id");
            }
            if (verificado != null) { pedirCodigo(verificado, null, null); return; }
            for (JsonElement fe : fs) {   // limpia intentos de configuración anteriores sin terminar
                JsonObject f = fe.getAsJsonObject();
                if ("totp".equals(J.s(f, "factor_type"))) RetrofitClient.getApi().mfaBorrar(J.s(f, "id")).enqueue(new retrofit2.Callback<Void>() {
                    @Override public void onResponse(retrofit2.Call<Void> c, retrofit2.Response<Void> r) {}
                    @Override public void onFailure(retrofit2.Call<Void> c, Throwable t) {}
                });
            }
            JsonObject body = J.obj("factor_type", "totp", "friendly_name", "NEXO " + Long.toString(System.currentTimeMillis(), 36), "issuer", "NEXO");
            Api.run(RetrofitClient.getApi().mfaEnrolar(body), this, r -> {
                JsonObject t = J.o(r.get("totp"));
                pedirCodigo(J.s(r, "id"), J.s(t, "secret"), J.s(t, "uri"));
            }, this::error);
        }, this::error);
    }

    private void pedirCodigo(String factorId, String secreto, String uri) {
        box.setGravity(Gravity.NO_GRAVITY);
        TextInputLayout code = Vw.input(this, "Código de 6 dígitos", InputType.TYPE_CLASS_NUMBER);
        code.getEditText().setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(6)});
        code.getEditText().setTextSize(22);
        code.getEditText().setGravity(Gravity.CENTER);
        View ok = Vw.btn(this, "Verificar", 0, v -> verificar(factorId, Vw.val(code), v));
        if (secreto == null) {
            pantalla("Verifica tu identidad", "Verificación en dos pasos",
                    Vw.muted(this, "Abre tu app Authenticator y escribe el código de 6 dígitos de NEXO."), code, Vw.espacio(this, 12), ok);
            return;
        }
        LinearLayout clave = Vw.row(this);
        clave.setBackgroundResource(R.drawable.bg_badge);
        clave.setPadding(Vw.dp(this, 12), Vw.dp(this, 10), Vw.dp(this, 12), Vw.dp(this, 10));
        TextView tv = Vw.text(this, secreto, 16, R.color.nexo_text_primary, true);
        tv.setTypeface(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD);
        tv.setTextIsSelectable(true);
        clave.addView(tv, Vw.peso(1));
        clave.addView(Vw.btnSm(this, "Copiar", 1, v -> {
            ((ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("clave", secreto));
            Ui.toast(this, "Clave copiada");
        }));
        View abrir = Vw.btn(this, "Abrir en mi app Authenticator", 1, v -> {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(uri))); }
            catch (ActivityNotFoundException e) {
                Ui.toast(this, "Instala Google Authenticator (o Microsoft Authenticator) y vuelve a intentar");
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=com.google.android.apps.authenticator2"))); } catch (Exception ignore) {}
            }
        });
        pantalla("Activa tu verificación", "Obligatoria para administradores",
                Vw.muted(this, "1. Instala Google Authenticator, Microsoft Authenticator o Authy.\n2. Toca el botón de abajo (o escribe esta clave en la app).\n3. Escribe el código de 6 dígitos que muestra."),
                Vw.espacio(this, 10), abrir, Vw.espacio(this, 8), Vw.muted(this, "Clave manual"), clave, code, Vw.espacio(this, 12), ok);
    }

    private void verificar(String factorId, String codigo, View boton) {
        if (codigo.length() != 6) { Ui.toast(this, "Escribe los 6 dígitos"); return; }
        boton.setEnabled(false);
        Api.run(RetrofitClient.getApi().mfaReto(factorId, new JsonObject()), this, ch -> {
            JsonObject body = J.obj("challenge_id", J.s(ch, "id"), "code", codigo);
            Api.run(RetrofitClient.getApi().mfaVerificar(factorId, body), this, a -> {
                if (a == null || a.accessToken == null) { boton.setEnabled(true); Ui.toast(this, "No se pudo verificar"); return; }
                session.saveTokens(a.accessToken, a.refreshToken, null);
                entrar();
            }, m -> { boton.setEnabled(true); Ui.toast(this, m); });
        }, m -> { boton.setEnabled(true); Ui.toast(this, m); });
    }

    // ---------- negocio ----------
    private void onboarding() {
        box.setGravity(Gravity.NO_GRAVITY);
        TextInputLayout nombre = Vw.input(this, "Nombre del negocio", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        Spinner rubro = new Spinner(this);
        rubro.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, Constants.RUBROS));
        TextInputLayout otro = Vw.input(this, "¿Cuál es tu rubro?", InputType.TYPE_CLASS_TEXT);
        otro.setVisibility(View.GONE);
        rubro.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> p, View v, int pos, long id) {
                otro.setVisibility("Otro".equals(Constants.RUBROS[pos]) ? View.VISIBLE : View.GONE);
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> p) {}
        });
        View crear = Vw.btn(this, "Crear negocio", 0, v -> {
            String r = "Otro".equals(Constants.RUBROS[rubro.getSelectedItemPosition()]) ? Vw.val(otro) : Constants.RUBROS[rubro.getSelectedItemPosition()];
            if (Vw.val(nombre).length() < 2 || r.length() < 2) { Ui.toast(this, "Escribe el nombre y el rubro"); return; }
            v.setEnabled(false);
            Api.run(Api.rpc("crear_negocio", J.obj("p_nombre", Vw.val(nombre), "p_rubro", r)), this, x -> {
                Ui.toast(this, "Negocio creado. Ahora activa tu verificación en dos pasos.");
                entrar();
            }, m -> { v.setEnabled(true); Ui.toast(this, m); });
        });
        TextInputLayout codigo = Vw.input(this, "Código del negocio", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        View unir = Vw.btn(this, "Enviar solicitud", 1, v -> {
            if (Vw.val(codigo).isEmpty()) { Ui.toast(this, "Escribe el código"); return; }
            v.setEnabled(false);
            Api.run(Api.rpc("unirse_negocio", J.obj("p_codigo", Vw.val(codigo))), this, x -> entrar(),
                    m -> { v.setEnabled(true); Ui.toast(this, m); });
        });
        pantalla("Bienvenido", "Elige cómo empezar",
                Vw.title(this, "Crear mi negocio"),
                Vw.muted(this, "Serás el administrador. El equipo de NEXO revisa y aprueba cada negocio antes de activarlo."),
                nombre, Vw.espacio(this, 6), Vw.muted(this, "Rubro"), rubro, otro, Vw.espacio(this, 10), crear,
                Vw.espacio(this, 22), Vw.title(this, "Unirme a un negocio"),
                Vw.muted(this, "Pide el código al administrador de tu negocio. Él debe aprobar tu ingreso."),
                codigo, Vw.espacio(this, 10), unir);
    }

    private void espera(boolean miembro, JsonObject neg) {
        box.setGravity(Gravity.NO_GRAVITY);
        String nom = neg == null ? "" : J.s(neg, "nombre"), est = neg == null ? "" : J.s(neg, "estado"), nota = neg == null ? "" : J.s(neg, "nota");
        String t, m;
        if (miembro) { t = "Esperando aprobación"; m = "Tu solicitud para unirte a «" + nom + "» está pendiente. El administrador de ese negocio debe aprobarte."; nota = ""; }
        else if ("rechazado".equals(est)) { t = "Negocio no aprobado"; m = "Tu negocio «" + nom + "» no fue aprobado por ahora."; }
        else if ("suspendido".equals(est)) { t = "Negocio suspendido"; m = "El acceso de «" + nom + "» está suspendido temporalmente."; }
        else { t = "Negocio en revisión"; m = "Tu negocio «" + nom + "» fue enviado. El administrador de NEXO lo revisará; apenas lo apruebe podrás usarlo."; nota = ""; }
        pantalla(t, nom, Vw.body(this, m), nota.isEmpty() ? Vw.espacio(this, 0) : Vw.muted(this, "Motivo: " + nota),
                Vw.espacio(this, 14), Vw.btn(this, "Actualizar estado", 0, v -> entrar()));
    }
}
