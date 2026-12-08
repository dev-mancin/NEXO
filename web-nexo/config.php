<?php
// Configuración pública de NEXO Web.
// La clave "publishable" es pública por diseño (igual que en la app Android):
// la seguridad real la dan las políticas RLS de Supabase. NUNCA pongas aquí la clave "secret"/"service_role".
return [
    'url'     => 'https://TU-PROYECTO.supabase.co/',
    'key'     => 'TU_CLAVE_PUBLISHABLE',
    'moneda'  => 'S/ ',
    'metodos' => ['efectivo', 'tarjeta', 'yape', 'plin', 'transferencia'],
    'zona'    => 'America/Lima',
];
