package com.nexo.app.models;

import com.google.gson.annotations.SerializedName;

/** Fila de public.movimientos_inventario (historial de stock y precios). */
public class Movimiento {
    public String id;
    @SerializedName("producto_nombre") public String productoNombre;
    public String tipo;   // creacion | venta | ingreso | ajuste | anulacion | precio
    public Integer cantidad;
    @SerializedName("stock_anterior") public Integer stockAnterior;
    @SerializedName("stock_nuevo") public Integer stockNuevo;
    @SerializedName("precio_anterior") public Double precioAnterior;
    @SerializedName("precio_nuevo") public Double precioNuevo;
    public String nota;
    @SerializedName("creado_en") public String creadoEn;
    public Venta.Vendedor perfiles;   // usuario que hizo el movimiento
}
