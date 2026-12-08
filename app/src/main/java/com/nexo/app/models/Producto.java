package com.nexo.app.models;

import com.google.gson.annotations.SerializedName;

import java.io.Serializable;

/** Fila de public.productos. Los campos nulos no se envían (Gson los omite). */
public class Producto implements Serializable {
    public String id;
    @SerializedName("user_id") public String userId;
    @SerializedName("categoria_id") public String categoriaId;
    public String nombre;
    public String descripcion;
    public Double precio;
    public Double costo;
    public Integer stock;
    @SerializedName("stock_minimo") public Integer stockMinimo;
    public Boolean activo;
    @SerializedName("imagen_url") public String imagenUrl;

    public double precio() { return precio == null ? 0 : precio; }
    public double costo() { return costo == null ? 0 : costo; }
    public int stock() { return stock == null ? 0 : stock; }
    public int minimo() { return stockMinimo == null ? 5 : stockMinimo; }
    public boolean stockBajo() { return stock() <= minimo(); }
}
