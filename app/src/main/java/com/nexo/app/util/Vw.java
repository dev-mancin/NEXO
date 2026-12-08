package com.nexo.app.util;

import android.content.Context;
import android.graphics.Typeface;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.nexo.app.R;

/** Constructores de vistas con el estilo NEXO (para pantallas armadas por código). */
public final class Vw {
    private Vw() {}

    public static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    public static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return l;
    }

    /** Tarjeta "cristal" con margen inferior. */
    public static LinearLayout card(Context c) {
        LinearLayout l = col(c);
        l.setBackgroundResource(R.drawable.bg_glass);
        int p = dp(c, 16);
        l.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(c, 12);
        l.setLayoutParams(lp);
        return l;
    }

    public static TextView text(Context c, CharSequence t, float sp, int colorRes, boolean bold) {
        TextView v = new TextView(c);
        v.setText(t);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        v.setTextColor(ContextCompat.getColor(c, colorRes));
        if (bold) v.setTypeface(v.getTypeface(), Typeface.BOLD);
        return v;
    }

    public static TextView title(Context c, CharSequence t) { return text(c, t, 17, R.color.nexo_text_primary, true); }
    public static TextView body(Context c, CharSequence t) { return text(c, t, 15, R.color.nexo_text_primary, false); }
    public static TextView muted(Context c, CharSequence t) { return text(c, t, 13, R.color.nexo_text_secondary, false); }

    public static void margin(View v, int top, int bottom) {
        ViewGroup.LayoutParams lp = v.getLayoutParams();
        if (lp instanceof ViewGroup.MarginLayoutParams) {
            ((ViewGroup.MarginLayoutParams) lp).topMargin = top;
            ((ViewGroup.MarginLayoutParams) lp).bottomMargin = bottom;
            v.setLayoutParams(lp);
        }
    }

    /** kind: 0 normal (verde), 1 aviso (ámbar), 2 peligro (rojo). */
    public static TextView badge(Context c, CharSequence t, int kind) {
        TextView v = text(c, t, 12, kind == 2 ? R.color.nexo_danger : kind == 1 ? R.color.nexo_warning : R.color.nexo_primary, true);
        v.setBackgroundResource(kind == 2 ? R.drawable.bg_badge_danger : kind == 1 ? R.drawable.bg_badge_warn : R.drawable.bg_badge);
        v.setPadding(dp(c, 10), dp(c, 3), dp(c, 10), dp(c, 3));
        return v;
    }

    /** estilo: 0 relleno, 1 tonal (contorno), 2 peligro. */
    public static MaterialButton btn(Context c, String t, int estilo, View.OnClickListener l) {
        MaterialButton b = new MaterialButton(c, null, estilo == 1
                ? com.google.android.material.R.attr.materialButtonOutlinedStyle : com.google.android.material.R.attr.materialButtonStyle);
        b.setText(t);
        b.setAllCaps(false);
        b.setCornerRadius(dp(c, 8));
        if (estilo == 2) b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(ContextCompat.getColor(c, R.color.nexo_danger)));
        b.setOnClickListener(l);
        return b;
    }

    public static MaterialButton btnSm(Context c, String t, int estilo, View.OnClickListener l) {
        MaterialButton b = btn(c, t, estilo, l);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        b.setMinHeight(0); b.setMinimumHeight(0);
        b.setInsetTop(0); b.setInsetBottom(0);
        b.setPadding(dp(c, 12), dp(c, 6), dp(c, 12), dp(c, 6));
        return b;
    }

    /** Campo de texto con borde. Devuelve el TextInputLayout; el EditText sale de {@link #edit(TextInputLayout)}. */
    public static TextInputLayout input(Context c, String hint, int inputType) {
        TextInputLayout til = new TextInputLayout(c, null, com.google.android.material.R.attr.textInputOutlinedStyle);
        til.setHint(hint);
        til.setBoxCornerRadii(dp(c, 8), dp(c, 8), dp(c, 8), dp(c, 8));
        TextInputEditText et = new TextInputEditText(til.getContext());
        et.setInputType(inputType);
        if ((inputType & InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0) et.setMinLines(3);
        til.addView(et, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, 8);
        til.setLayoutParams(lp);
        return til;
    }

    public static TextInputEditText edit(TextInputLayout til) { return (TextInputEditText) til.getEditText(); }

    public static String val(TextInputLayout til) {
        return til.getEditText() == null ? "" : String.valueOf(til.getEditText().getText()).trim();
    }

    public static View espacio(Context c, int dp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(c, dp)));
        return v;
    }

    public static LinearLayout.LayoutParams peso(float w) {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, w);
    }

    /** Tarjeta con título, subtítulo y (opcional) fila de acciones a la derecha. */
    public static LinearLayout item(Context c, CharSequence titulo, CharSequence sub, View... acciones) {
        LinearLayout l = card(c);
        l.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12));
        ((LinearLayout.LayoutParams) l.getLayoutParams()).bottomMargin = dp(c, 8);
        l.addView(text(c, titulo, 15, R.color.nexo_text_primary, true));
        if (sub != null && sub.length() > 0) l.addView(muted(c, sub));
        if (acciones != null && acciones.length > 0) {
            LinearLayout r = row(c);
            r.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            r.setPadding(0, dp(c, 8), 0, 0);
            for (View a : acciones) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.leftMargin = dp(c, 8);
                r.addView(a, lp);
            }
            l.addView(r);
        }
        return l;
    }

    /** Filas de dos tarjetas con cifras: cada elemento {etiqueta, valor, detalle}. */
    public static LinearLayout kpis(Context c, String[][] items) {
        LinearLayout out = col(c);
        for (int i = 0; i < items.length; i += 2) {
            LinearLayout r = row(c);
            for (int k = i; k < Math.min(i + 2, items.length); k++) {
                LinearLayout card = col(c);
                card.setBackgroundResource(R.drawable.bg_glass);
                card.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12));
                card.addView(muted(c, items[k][0]));
                card.addView(text(c, items[k][1], 22, R.color.nexo_text_primary, true));
                if (items[k].length > 2) card.addView(muted(c, items[k][2]));
                LinearLayout.LayoutParams lp = peso(1);
                lp.setMargins(k % 2 == 1 ? dp(c, 6) : 0, 0, k % 2 == 0 ? dp(c, 6) : 0, dp(c, 12));
                r.addView(card, lp);
            }
            out.addView(r);
        }
        return out;
    }
}
