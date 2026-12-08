package com.nexo.app.models;

import com.google.gson.annotations.SerializedName;

/** Fila de public.gastos. */
public class Gasto {
    public String id;
    public String descripcion;
    public Double monto;
    public String categoria;
    public String fecha;                         // yyyy-MM-dd
    @SerializedName("creado_en") public String creadoEn;

    public Gasto() {}
}
