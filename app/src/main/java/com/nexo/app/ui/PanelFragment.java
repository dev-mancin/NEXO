package com.nexo.app.ui;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.nexo.app.util.Vw;

/** Base de las pantallas armadas por código: columna con scroll que se recarga en onResume. */
public abstract class PanelFragment extends BaseFragment {
    protected LinearLayout content;

    protected abstract void cargar();

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater i, @Nullable ViewGroup c, @Nullable Bundle s) {
        ScrollView sv = new ScrollView(requireContext());
        sv.setClipToPadding(false);
        content = Vw.col(requireContext());
        int p = Vw.dp(requireContext(), 16);
        content.setPadding(p, Vw.dp(requireContext(), 8), p, p);
        sv.addView(content);
        return sv;
    }

    @Override public void onResume() { super.onResume(); cargar(); }

    protected Context ctx() { return requireContext(); }

    protected void limpiar() { if (content != null) content.removeAllViews(); }

    void rpc(String nombre, JsonObject body, Ok<JsonElement> ok) {
        call(api().rpc("rest/v1/rpc/" + nombre, body == null ? new JsonObject() : body), ok, m -> { toast(m); });
    }

    /** Ejecuta una función, avisa y recarga la pantalla (también si falla, para devolver los interruptores a su estado real). */
    void accion(String nombre, JsonObject body, String okMsg) {
        call(api().rpc("rest/v1/rpc/" + nombre, body), x -> { toast(okMsg); cargar(); }, m -> { toast(m); cargar(); });
    }

    void vacio(String msg) {
        if (content == null) return;
        limpiar();
        content.addView(Vw.muted(ctx(), msg));
    }
}
