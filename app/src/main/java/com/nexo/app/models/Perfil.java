package com.nexo.app.models;

/** Fila de public.perfiles. rol = "administrador" | "vendedor". */
public class Perfil {
    public static final String ADMIN = "administrador";
    public static final String VENDEDOR = "vendedor";

    public String id;
    public String nombre;
    public String email;
    public String rol;
    public Boolean activo;

    public boolean esAdmin() { return ADMIN.equals(rol); }
    public boolean estaActivo() { return activo == null || activo; }
}
