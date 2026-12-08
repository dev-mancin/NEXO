-- NEXO · Bloque C: el gráfico de 7 días ahora también devuelve las UNIDADES vendidas por día.
create or replace function public.resumen_dashboard()
returns jsonb language plpgsql stable security invoker set search_path = public as $$
declare
  tz  constant text := 'America/Lima';
  hoy date := (now() at time zone 'America/Lima')::date;
  mes timestamp := date_trunc('month', (now() at time zone 'America/Lima')::date::timestamp);
  r jsonb;
  v_total_hoy numeric; v_total_mes numeric;
  v_costo_hoy numeric; v_costo_mes numeric; v_gastos_mes numeric;
begin
  select jsonb_build_object(
    'ventas_hoy', count(*) filter (where (creado_en at time zone tz)::date = hoy),
    'total_hoy',  coalesce(sum(total) filter (where (creado_en at time zone tz)::date = hoy), 0),
    'total_mes',  coalesce(sum(total) filter (where date_trunc('month', creado_en at time zone tz) = mes), 0)
  ) into r from public.ventas where estado = 'completada';
  v_total_hoy := (r->>'total_hoy')::numeric;
  v_total_mes := (r->>'total_mes')::numeric;

  select coalesce(sum(vi.cantidad * vi.costo_unitario) filter (where (v.creado_en at time zone tz)::date = hoy), 0),
         coalesce(sum(vi.cantidad * vi.costo_unitario) filter (where date_trunc('month', v.creado_en at time zone tz) = mes), 0)
    into v_costo_hoy, v_costo_mes
    from public.venta_items vi join public.ventas v on v.id = vi.venta_id
   where v.estado = 'completada';

  select coalesce(sum(monto) filter (where date_trunc('month', fecha::timestamp) = mes), 0)
    into v_gastos_mes from public.gastos;

  return r || jsonb_build_object(
    'productos',         (select count(*) from public.productos where activo),
    'stock_bajo',        (select count(*) from public.productos where activo and stock <= stock_minimo),
    'valor_inventario',  (select coalesce(sum(precio * stock), 0) from public.productos where activo),
    'ganancia_hoy',      v_total_hoy - v_costo_hoy,
    'gastos_mes',        v_gastos_mes,
    'ganancia_mes',      v_total_mes - v_costo_mes - v_gastos_mes,
    'stock_bajo_lista', (
      select coalesce(jsonb_agg(to_jsonb(x)), '[]'::jsonb) from (
        select nombre, stock, stock_minimo from public.productos
        where activo and stock <= stock_minimo order by stock asc, nombre limit 8) x),
    'ultimos_7_dias', (
      select coalesce(jsonb_agg(jsonb_build_object('dia', d::date::text, 'total', coalesce(t.total, 0),
                                                   'unidades', coalesce(t.unidades, 0)) order by d), '[]'::jsonb)
      from generate_series(hoy - 6, hoy, interval '1 day') d
      left join (select (v.creado_en at time zone tz)::date as dia, sum(v.total) as total, sum(x.u) as unidades
                 from public.ventas v
                 left join lateral (select coalesce(sum(cantidad), 0) as u from public.venta_items where venta_id = v.id) x on true
                 where v.estado = 'completada' group by 1) t
             on t.dia = d::date),
    'top_productos', (
      select coalesce(jsonb_agg(to_jsonb(x)), '[]'::jsonb) from (
        select vi.nombre, sum(vi.cantidad)::int as unidades
        from public.venta_items vi join public.ventas v on v.id = vi.venta_id
        where v.estado = 'completada' and v.creado_en >= now() - interval '30 days'
        group by vi.nombre order by 2 desc limit 5) x)
  );
end $$;

revoke all on function public.resumen_dashboard() from public, anon;
grant execute on function public.resumen_dashboard() to authenticated;
