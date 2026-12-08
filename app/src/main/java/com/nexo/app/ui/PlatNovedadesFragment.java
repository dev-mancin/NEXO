package com.nexo.app.ui;

import android.text.InputType;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.Spinner;

import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.TextInputLayout;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.nexo.app.Novedades;
import com.nexo.app.util.Api;
import com.nexo.app.util.J;
import com.nexo.app.util.Ui;
import com.nexo.app.util.Vw;

/** Anuncios para todos los usuarios y publicación de nuevas versiones de la app. */
public class PlatNovedadesFragment extends PanelFragment {
    private static final String[] TIPOS = {"aviso", "actualizacion", "mantenimiento", "novedad"};

    @Override protected void cargar() {
        call(Api.get("rest/v1/app_config?select=*&id=eq.1"), cfg -> call(Api.get("rest/v1/anuncios?select=*&order=creado_en.desc&limit=50"),
                an -> pintar(cfg == null || cfg.size() == 0 ? new JsonObject() : cfg.get(0).getAsJsonObject(), an == null ? new JsonArray() : an), this::toast), this::toast);
    }

    private void pintar(JsonObject c, JsonArray an) {
        if (content == null) return;
        limpiar();
        // --- publicar anuncio ---
        LinearLayout a = Vw.card(ctx());
        a.addView(Vw.title(ctx(), "Publicar anuncio"));
        a.addView(Vw.muted(ctx(), "Lo verán todos los usuarios en la campana de novedades (web y app)."));
        Spinner tipo = new Spinner(ctx());
        String[] nombres = new String[TIPOS.length];
        for (int i = 0; i < TIPOS.length; i++) nombres[i] = Novedades.tipo(TIPOS[i]);
        tipo.setAdapter(new ArrayAdapter<>(ctx(), android.R.layout.simple_spinner_dropdown_item, nombres));
        TextInputLayout titulo = Vw.input(ctx(), "Título", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        TextInputLayout msg = Vw.input(ctx(), "Mensaje", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        a.addView(tipo); a.addView(titulo); a.addView(msg);
        a.addView(Vw.espacio(ctx(), 8));
        a.addView(Vw.btn(ctx(), "Publicar", 0, v -> {
            if (Vw.val(titulo).length() < 2 || Vw.val(msg).length() < 2) { toast("Escribe título y mensaje"); return; }
            v.setEnabled(false);
            call(api().post("rest/v1/anuncios", J.obj("tipo", TIPOS[tipo.getSelectedItemPosition()], "titulo", Vw.val(titulo), "mensaje", Vw.val(msg))),
                    x -> { toast("Anuncio publicado"); cargar(); }, m -> { v.setEnabled(true); toast(m); });
        }));
        content.addView(a);

        // --- publicar versión ---
        LinearLayout ver = Vw.card(ctx());
        ver.addView(Vw.title(ctx(), "Versión de la app"));
        ver.addView(Vw.muted(ctx(), "Actual: v" + J.s(c, "version_name") + " (código " + J.i(c, "version_code") + "). La app avisa cuando hay una versión mayor. "
                + "Para subir el archivo APK usa la versión web (Novedades); aquí puedes pegar su enlace https."));
        TextInputLayout code = Vw.input(ctx(), "Código (número)", InputType.TYPE_CLASS_NUMBER);
        code.getEditText().setText(String.valueOf(J.i(c, "version_code") + 1));
        TextInputLayout name = Vw.input(ctx(), "Nombre de versión", InputType.TYPE_CLASS_TEXT);
        name.getEditText().setText(J.s(c, "version_name"));
        TextInputLayout notas = Vw.input(ctx(), "Novedades de esta versión", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        notas.getEditText().setText(J.s(c, "notas"));
        TextInputLayout url = Vw.input(ctx(), "Enlace https del APK", InputType.TYPE_TEXT_VARIATION_URI | InputType.TYPE_CLASS_TEXT);
        url.getEditText().setText(J.s(c, "apk_url"));
        MaterialCheckBox avisar = new MaterialCheckBox(ctx());
        avisar.setText("Avisar a todos con un anuncio");
        avisar.setChecked(true);
        MaterialCheckBox oblig = new MaterialCheckBox(ctx());
        oblig.setText("Actualización obligatoria");
        oblig.setChecked(J.b(c, "obligatoria"));
        ver.addView(code); ver.addView(name); ver.addView(notas); ver.addView(url); ver.addView(avisar); ver.addView(oblig);
        ver.addView(Vw.btn(ctx(), "Publicar versión", 0, b -> {
            int cod;
            try { cod = Integer.parseInt(Vw.val(code)); } catch (Exception e) { toast("Código no válido"); return; }
            b.setEnabled(false);
            call(api().rpc("rest/v1/rpc/publicar_version", J.obj("p_code", cod, "p_name", Vw.val(name), "p_url", Vw.val(url).isEmpty() ? null : Vw.val(url),
                    "p_notas", Vw.val(notas).isEmpty() ? null : Vw.val(notas), "p_obligatoria", oblig.isChecked(), "p_avisar", avisar.isChecked())),
                    x -> { toast("Versión publicada"); cargar(); }, m -> { b.setEnabled(true); toast(m); });
        }));
        content.addView(ver);

        // --- lista ---
        View t = Vw.title(ctx(), "Anuncios publicados");
        content.addView(t);
        Vw.margin(t, Vw.dp(ctx(), 4), Vw.dp(ctx(), 8));
        if (an.size() == 0) content.addView(Vw.muted(ctx(), "Aún no hay anuncios."));
        for (JsonElement e : an) {
            JsonObject x = e.getAsJsonObject();
            String id = J.s(x, "id");
            LinearLayout it = Vw.item(ctx(), J.s(x, "titulo") + " · " + Novedades.tipo(J.s(x, "tipo")), Ui.fecha(J.s(x, "creado_en")) + "\n" + J.s(x, "mensaje"));
            LinearLayout r = Vw.row(ctx());
            MaterialSwitch sw = new MaterialSwitch(ctx());
            sw.setText("Visible");
            sw.setChecked(J.b(x, "activo"));
            sw.setOnClickListener(s -> call(api().patch("rest/v1/anuncios?id=eq." + id, J.obj("activo", sw.isChecked())), z -> {}, m -> { toast(m); cargar(); }));
            r.addView(sw, Vw.peso(1));
            r.addView(Vw.btnSm(ctx(), "Borrar", 1, s -> new MaterialAlertDialogBuilder(ctx()).setTitle("Borrar anuncio")
                    .setMessage("Dejará de mostrarse a todos los usuarios.").setNegativeButton("Cancelar", null)
                    .setPositiveButton("Borrar", (d, w) -> call(api().delete("rest/v1/anuncios?id=eq." + id), z -> cargar(), this::toast)).show()));
            it.addView(r);
            content.addView(it);
        }
    }
}
