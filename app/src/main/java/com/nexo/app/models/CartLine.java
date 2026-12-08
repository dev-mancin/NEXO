package com.nexo.app.models;

/** Línea del carrito: producto + cantidad. */
public class CartLine {
    public final Producto producto;
    public int cantidad;

    public CartLine(Producto producto, int cantidad) {
        this.producto = producto;
        this.cantidad = cantidad;
    }

    public double subtotal() { return producto.precio() * cantidad; }
}
