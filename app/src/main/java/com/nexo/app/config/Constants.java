package com.nexo.app.config;

public class Constants {
    // Reemplaza estos dos valores por los de TU proyecto de Supabase (Project Settings > API).
    // La clave "publishable" es pública por diseño; la seguridad la dan las políticas RLS.
    public static final String SUPABASE_URL = "https://TU-PROYECTO.supabase.co/";
    public static final String SUPABASE_ANON_KEY = "TU_CLAVE_PUBLISHABLE";
    public static final String MONEDA = "S/ ";
    public static final String[] METODOS_PAGO = {"efectivo", "tarjeta", "yape", "plin", "transferencia"};

    public static final String[] RUBROS = {"Ferretería", "Bodega / Minimarket", "Restaurante / Cafetería", "Farmacia / Botica",
            "Ropa y calzado", "Librería / Papelería", "Panadería / Pastelería", "Electrónica / Celulares",
            "Belleza / Peluquería", "Taller / Repuestos", "Servicios", "Otro"};
}
