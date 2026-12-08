package com.nexo.app.util;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import androidx.core.content.ContextCompat;

import com.nexo.app.R;

import java.util.ArrayList;
import java.util.List;

/**
 * Gráfico de barras minimalista (sin dependencias): unidades vendidas por día.
 * Eje izquierdo adaptable: 1-2 unidades → marcas 1, 2; 30 → 10, 20, 30; 120 → 50, 100, 150…
 */
public class BarChartView extends View {
    private final List<String> labels = new ArrayList<>();
    private final List<Double> values = new ArrayList<>();
    private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint barLast = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint axisText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    public BarChartView(Context c, AttributeSet a) {
        super(c, a);
        bar.setColor(ContextCompat.getColor(c, R.color.nexo_primary_container));
        barLast.setColor(ContextCompat.getColor(c, R.color.nexo_primary));
        float sp11 = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 11, getResources().getDisplayMetrics());
        text.setColor(ContextCompat.getColor(c, R.color.nexo_text_secondary));
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(sp11);
        axisText.setColor(ContextCompat.getColor(c, R.color.nexo_text_secondary));
        axisText.setTextAlign(Paint.Align.RIGHT);
        axisText.setTextSize(sp11);
        grid.setColor(ContextCompat.getColor(c, R.color.nexo_text_secondary));
        grid.setAlpha(45);
        grid.setStrokeWidth(Math.max(1f, getResources().getDisplayMetrics().density * 0.8f));
    }

    public void setData(List<String> l, List<Double> v) {
        labels.clear(); labels.addAll(l);
        values.clear(); values.addAll(v);
        invalidate();
    }

    /** Paso "bonito" entero (1, 2, 5, 10, 20, 50…) para tener unas 3-5 marcas. */
    static int paso(double max) {
        double rough = Math.max(1, max) / 4.0;
        double mag = Math.pow(10, Math.floor(Math.log10(rough)));
        double norm = rough / mag;
        double nice = norm <= 1 ? 1 : norm <= 2 ? 2 : norm <= 5 ? 5 : 10;
        return (int) Math.max(1, Math.round(nice * mag));
    }

    @Override protected void onDraw(Canvas c) {
        int n = values.size();
        if (n == 0) return;
        float d = getResources().getDisplayMetrics().density;
        double max = 0;
        for (double v : values) max = Math.max(max, v);
        int step = paso(max);
        int top = Math.max(step, (int) (Math.ceil(max / step) * step));

        float axisW = axisText.measureText(String.valueOf(top)) + 10 * d;
        float labelH = 18 * d, padTop = 14 * d;
        float chartH = getHeight() - labelH - padTop;
        float base = padTop + chartH;
        float left = axisW, plotW = getWidth() - axisW;

        // líneas guía + números del eje (0 abajo, y cada "step" hasta el tope)
        for (int t = step; t <= top; t += step) {
            float y = base - (t / (float) top) * chartH;
            c.drawLine(left, y, getWidth(), y, grid);
            c.drawText(String.valueOf(t), axisW - 6 * d, y + axisText.getTextSize() * 0.35f, axisText);
        }
        c.drawLine(left, base, getWidth(), base, grid);
        c.drawText("0", axisW - 6 * d, base + axisText.getTextSize() * 0.35f - 1 * d, axisText);

        float slot = plotW / n, w = slot * 0.5f;
        for (int i = 0; i < n; i++) {
            double val = values.get(i);
            float h = (float) (val / top) * chartH;
            if (val > 0 && h < 4 * d) h = 4 * d;
            float cx = left + slot * i + slot / 2f;
            r.set(cx - w / 2, base - Math.max(h, 2 * d), cx + w / 2, base);
            c.drawRoundRect(r, 6 * d, 6 * d, i == n - 1 ? barLast : bar);
            if (val > 0) c.drawText(String.valueOf(Math.round(val)), cx, r.top - 4 * d, text);
            c.drawText(labels.get(i), cx, getHeight() - 3 * d, text);
        }
    }
}
