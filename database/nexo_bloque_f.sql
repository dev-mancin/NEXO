-- Bloque F: panel general centralizado del administrador de la plataforma (solo conteos, sin dinero)
create or replace function public.admin_resumen_plataforma() returns jsonb
language plpgsql stable security definer set search_path = public as $$
declare hoy date := (now() at time zone 'America/Lima')::date;
begin
  if not public.es_superadmin() then raise exception 'Solo el administrador de la plataforma'; end if;
  return jsonb_build_object(
    'negocios',    (select count(*) from public.negocios),
    'pendientes',  (select count(*) from public.negocios where estado = 'pendiente'),
    'aprobados',   (select count(*) from public.negocios where estado = 'aprobado'),
    'suspendidos', (select count(*) from public.negocios where estado in ('suspendido','rechazado')),
    'usuarios',    (select count(*) from public.perfiles),
    'vendedores',  (select count(*) from public.perfiles where rol = 'vendedor' and not es_superadmin),
    'administradores', (select count(*) from public.perfiles where rol = 'administrador' and not es_superadmin),
    'inactivos',   (select count(*) from public.perfiles where not activo),
    'sin_negocio', (select count(*) from public.perfiles where negocio_id is null and not es_superadmin),
    'ventas_hoy',  (select count(*) from public.ventas where estado = 'completada' and (creado_en at time zone 'America/Lima')::date = hoy),
    'ventas_total',(select count(*) from public.ventas where estado = 'completada'),
    'negocios_activos_hoy', (select count(distinct negocio_id) from public.ventas where estado = 'completada' and (creado_en at time zone 'America/Lima')::date = hoy),
    'por_rubro',   (select coalesce(jsonb_agg(jsonb_build_object('rubro', rubro, 'n', n) order by n desc), '[]'::jsonb)
                    from (select rubro, count(*) n from public.negocios where estado = 'aprobado' group by rubro) x),
    'ventas_14d',  (select coalesce(jsonb_agg(jsonb_build_object('dia', d, 'n', (select count(*) from public.ventas v where v.estado = 'completada' and (v.creado_en at time zone 'America/Lima')::date = d)) order by d), '[]'::jsonb)
                    from generate_series(hoy - 13, hoy, interval '1 day') g(d0), lateral (select d0::date as d) q),
    'usuarios_14d',(select coalesce(jsonb_agg(jsonb_build_object('dia', d, 'n', (select count(*) from public.perfiles p where (p.creado_en at time zone 'America/Lima')::date = d)) order by d), '[]'::jsonb)
                    from generate_series(hoy - 13, hoy, interval '1 day') g(d0), lateral (select d0::date as d) q),
    'top_negocios_hoy', (select coalesce(jsonb_agg(jsonb_build_object('nombre', nombre, 'n', n) order by n desc), '[]'::jsonb)
                    from (select ng.nombre, count(*) n from public.ventas v join public.negocios ng on ng.id = v.negocio_id
                          where v.estado = 'completada' and (v.creado_en at time zone 'America/Lima')::date = hoy
                          group by ng.nombre order by n desc limit 5) x)
  );
end $$;
