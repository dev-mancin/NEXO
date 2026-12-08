package com.nexo.app.models;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/** Respuesta del RPC resumen_dashboard(). */
public class Resumen {
    @SerializedName("ventas_hoy") public int ventasHoy;
    @SerializedName("total_hoy") public double totalHoy;
    @SerializedName("total_mes") public double totalMes;
    @SerializedName("ganancia_hoy") public double gananciaHoy;
    @SerializedName("gastos_mes") public double gastosMes;
    @SerializedName("ganancia_mes") public double gananciaMes;
    public int productos;
    @SerializedName("stock_bajo") public int stockBajo;
    @SerializedName("valor_inventario") public double valorInventario;
    @SerializedName("ultimos_7_dias") public List<Dia> ultimos7Dias;
    @SerializedName("top_productos") public List<Top> topProductos;

    @SerializedName("stock_bajo_lista") public List<Bajo> stockBajoLista;

    public static class Bajo {
        public String nombre;
        public int stock;
        @SerializedName("stock_minimo") public int stockMinimo;
    }

    public static class Dia { public String dia; public double total; public double unidades; }
    public static class Top { public String nombre; public int unidades; }
}
