package com.nexo.app.util;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Genera CSV compatible con Excel (UTF-8 con BOM, separador ";") y abre el menú de compartir. */
public final class Csv {
    private Csv() {}

    public static String esc(String s) {
        if (s == null) return "";
        if (s.contains(";") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    public static String num(Double d) { return d == null ? "" : String.format(Locale.US, "%.2f", d); }
    public static String num(double d) { return String.format(Locale.US, "%.2f", d); }

    /** Escribe el archivo en caché y lanza el selector de compartir (Drive, WhatsApp, correo, Excel...). */
    public static void share(Context ctx, String baseName, List<String[]> rows) throws Exception {
        File dir = new File(ctx.getCacheDir(), "exports");
        if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("No se pudo crear la carpeta");
        String stamp = new SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(new Date());
        File f = new File(dir, "NEXO_" + baseName + "_" + stamp + ".csv");

        try (OutputStreamWriter w = new OutputStreamWriter(new FileOutputStream(f), StandardCharsets.UTF_8)) {
            w.write('﻿');                 // BOM: Excel respeta tildes y ñ
            w.write("sep=;\r\n");              // fuerza el separador en Excel
            for (String[] row : rows) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < row.length; i++) {
                    if (i > 0) sb.append(';');
                    sb.append(esc(row[i]));
                }
                w.write(sb.append("\r\n").toString());
            }
        }

        Uri uri = FileProvider.getUriForFile(ctx, ctx.getPackageName() + ".fileprovider", f);
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/csv");
        send.putExtra(Intent.EXTRA_STREAM, uri);
        send.putExtra(Intent.EXTRA_SUBJECT, "NEXO · " + baseName);
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        ctx.startActivity(Intent.createChooser(send, "Exportar " + baseName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }
}
