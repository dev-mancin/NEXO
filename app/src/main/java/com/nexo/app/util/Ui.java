package com.nexo.app.util;

import android.app.Dialog;
import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatDelegate;

import com.nexo.app.config.Constants;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

public final class Ui {
    private Ui() {}

    // ---- Tema ----
    /** mode: 0 claro, 1 oscuro, otro = sistema. */
    public static void applyTheme(int mode) {
        AppCompatDelegate.setDefaultNightMode(mode == 0 ? AppCompatDelegate.MODE_NIGHT_NO
                : mode == 1 ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
    }

    public static boolean isDark(Context c) {
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    // ---- Efecto blur (Android 12+; en versiones previas queda el cristal translúcido) ----
    public static void blurBehind(Dialog d) {
        Window w = d.getWindow();
        if (w == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return;
        w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
        w.getAttributes().setBlurBehindRadius(28);
        w.setAttributes(w.getAttributes());
    }

    /** Edge-to-edge: aplica como padding las barras del sistema y el teclado. */
    public static void insets(android.view.View root) {
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root, (v, wi) -> {
            androidx.core.graphics.Insets i = wi.getInsets(
                    androidx.core.view.WindowInsetsCompat.Type.systemBars()
                            | androidx.core.view.WindowInsetsCompat.Type.ime());
            v.setPadding(i.left, i.top, i.right, i.bottom);
            return androidx.core.view.WindowInsetsCompat.CONSUMED;
        });
    }

    /** Alterna claro/oscuro y lo guarda. */
    public static void toggleTheme(Context c, com.nexo.app.config.SessionManager s) {
        int next = isDark(c) ? 0 : 1;
        s.setThemeMode(next);
        applyTheme(next);
    }

    public static void toast(Context c, String msg) {
        Toast.makeText(c, msg, Toast.LENGTH_SHORT).show();
    }

    // ---- Formatos ----
    public static String money(double v) {
        return String.format(Locale.US, "%s%,.2f", Constants.MONEDA, v);
    }

    /** Convierte timestamptz ISO de Supabase a fecha local "03 dic · 14:22". */
    public static String fecha(String iso) {
        if (iso == null || iso.length() < 19) return "";
        try {
            SimpleDateFormat in = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US);
            in.setTimeZone(TimeZone.getTimeZone("UTC"));
            Date d = in.parse(iso.substring(0, 19));
            return new SimpleDateFormat("dd MMM · HH:mm", new Locale("es", "PE")).format(d);
        } catch (Exception e) {
            return iso;
        }
    }

    /** timestamptz ISO → "yyyy-MM-dd HH:mm" en hora local (para exportar). */
    public static String fechaIso(String iso) {
        if (iso == null || iso.length() < 19) return "";
        try {
            SimpleDateFormat in = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US);
            in.setTimeZone(TimeZone.getTimeZone("UTC"));
            Date d = in.parse(iso.substring(0, 19));
            return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(d);
        } catch (Exception e) {
            return iso;
        }
    }

    public static String cap(String s) {
        return s == null || s.isEmpty() ? "" : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
