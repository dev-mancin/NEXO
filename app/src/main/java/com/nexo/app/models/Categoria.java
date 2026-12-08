package com.nexo.app.models;

import com.google.gson.annotations.SerializedName;

import java.io.Serializable;

/** Fila de public.categorias. */
public class Categoria implements Serializable {
    public String id;
    @SerializedName("user_id") public String userId;
    public String nombre;

    public Categoria() {}
    public Categoria(String nombre) { this.nombre = nombre; }

    @Override public String toString() { return nombre; }
}
