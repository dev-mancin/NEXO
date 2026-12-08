package com.nexo.app;

import com.nexo.app.models.CartLine;
import com.nexo.app.models.Producto;

import java.util.ArrayList;
import java.util.List;

/** Carrito en memoria compartido entre la pestaña "Vender" y la pantalla de cobro. */
public final class Cart {
    public static final List<CartLine> lines = new ArrayList<>();

    private Cart() {}

    /** @return false si ya no hay más stock disponible para añadir. */
    public static boolean add(Producto p) {
        for (CartLine l : lines) {
            if (l.producto.id.equals(p.id)) {
                if (l.cantidad >= p.stock()) return false;
                l.cantidad++;
                return true;
            }
        }
        if (p.stock() <= 0) return false;
        lines.add(new CartLine(p, 1));
        return true;
    }

    public static int qty(String productoId) {
        for (CartLine l : lines) if (l.producto.id.equals(productoId)) return l.cantidad;
        return 0;
    }

    public static int count() { int n = 0; for (CartLine l : lines) n += l.cantidad; return n; }
    public static double total() { double t = 0; for (CartLine l : lines) t += l.subtotal(); return t; }
    public static void clear() { lines.clear(); }
}
