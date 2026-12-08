package com.nexo.app.models;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/** Venta con su detalle y el vendedor embebidos (select=*,venta_items(*),perfiles(nombre)). */
public class Venta {
    public String id;
    @SerializedName("vendedor_id") public String vendedorId;
    public Double total;
    @SerializedName("metodo_pago") public String metodoPago;
    public String cliente;
    public String estado;                                   // "completada" | "anulada"
    @SerializedName("motivo_anulacion") public String motivoAnulacion;
    @SerializedName("creado_en") public String creadoEn;

    public boolean anulada() { return "anulada".equals(estado); }
    @SerializedName("venta_items") public List<Item> items;
    public Vendedor perfiles;

    public static class Item {
        public String nombre;
        public Integer cantidad;
        @SerializedName("precio_unitario") public Double precioUnitario;
        @SerializedName("costo_unitario") public Double costoUnitario;
        public Double subtotal;
    }

    public static class Vendedor {
        public String nombre;
    }
}
