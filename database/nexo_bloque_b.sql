-- =====================================================================
-- NEXO · Bloque B: costos, gastos y ganancia (idempotente)
-- Requiere nexo_schema.sql y nexo_bloque_a.sql
-- =====================================================================

-- Costo de compra por producto y costo congelado en cada venta
alter table public.productos   add column if not exists costo numeric(12,2) not null default 0;
do $$ begin
  alter table public.productos add constraint productos_costo_ck check (costo >= 0) not valid;
exception when duplicate_object then null; end $$;
alter table public.venta_items add column if not exists costo_unitario numeric(12,2) not null default 0;

-- Gastos del negocio (alquiler, servicios, sueldos...). Solo administrador.
create table if not exists public.gastos (
  id          uuid primary key default gen_random_uuid(),
  descripcion text not null,
  monto       numeric(12,2) not null check (monto > 0),
  categoria   text,
  fecha       date not null default ((now() at time zone 'America/Lima')::date),
  usuario_id  uuid default auth.uid() references public.perfiles(id) on delete set null,
  creado_en   timestamptz not null default now()
);
create index if not exists gastos_fecha_idx on public.gastos (fecha desc);

alter table public.gastos enable row level security;
drop policy if exists gastos_select on public.gastos;
drop policy if exists gastos_insert on public.gastos;
drop policy if exists gastos_delete on public.gastos;
create policy gastos_select on public.gastos for select to authenticated using (public.es_admin());
create policy gastos_insert on public.gastos for insert to authenticated with check (public.es_admin());
create policy gastos_delete on public.gastos for delete to authenticated using (public.es_admin());

-- registrar_venta: guarda el costo del producto al momento de vender
create or replace function public.registrar_venta(p_items jsonb, p_metodo text default 'efectivo', p_cliente text default null)
returns uuid language plpgsql security definer set search_path = public as $$
declare
  v_id uuid; v_total numeric := 0; it jsonb; p public.productos%rowtype; cant int;
begin
  if auth.uid() is null then raise exception 'No autenticado'; end if;
  if not exists (select 1 from public.perfiles where id = auth.uid() and activo) then
    raise exception 'Usuario inactivo';
  end if;
  if p_items is null or jsonb_typeof(p_items) <> 'array' or jsonb_array_length(p_items) = 0 then
    raise exception 'El carrito está vacío';
  end if;

  insert into public.ventas (vendedor_id, total, metodo_pago, cliente)
  values (auth.uid(), 0, coalesce(p_metodo,'efectivo'), nullif(trim(p_cliente),'')) returning id into v_id;

  perform set_config('nexo.tipo', 'venta', true);
  perform set_config('nexo.venta', v_id::text, true);
  perform set_config('nexo.nota', '', true);

  for it in select * from jsonb_array_elements(p_items) loop
    cant := (it->>'cantidad')::int;
    if cant is null or cant <= 0 then raise exception 'Cantidad inválida'; end if;
    select * into p from public.productos where id = (it->>'producto_id')::uuid and activo for update;
    if not found then raise exception 'Producto no disponible'; end if;
    if p.stock < cant then raise exception 'Stock insuficiente de "%" (quedan %)', p.nombre, p.stock; end if;
    update public.productos set stock = stock - cant where id = p.id;
    insert into public.venta_items (venta_id, producto_id, nombre, cantidad, precio_unitario, costo_unitario)
    values (v_id, p.id, p.nombre, cant, p.precio, p.costo);
    v_total := v_total + p.precio * cant;
  end loop;

  update public.ventas set total = v_total where id = v_id;
  return v_id;
end $$;

-- Resumen: agrega ganancia del día, gastos y ganancia neta del mes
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
      select coalesce(jsonb_agg(jsonb_build_object('dia', d::date::text, 'total', coalesce(t.total, 0)) order by d), '[]'::jsonb)
      from generate_series(hoy - 6, hoy, interval '1 day') d
      left join (select (creado_en at time zone tz)::date as dia, sum(total) as total
                 from public.ventas where estado = 'completada' group by 1) t
             on t.dia = d::date),
    'top_productos', (
      select coalesce(jsonb_agg(to_jsonb(x)), '[]'::jsonb) from (
        select vi.nombre, sum(vi.cantidad)::int as unidades
        from public.venta_items vi join public.ventas v on v.id = vi.venta_id
        where v.estado = 'completada' and v.creado_en >= now() - interval '30 days'
        group by vi.nombre order by 2 desc limit 5) x)
  );
end $$;

revoke all on function public.registrar_venta(jsonb, text, text) from public, anon;
revoke all on function public.resumen_dashboard()                from public, anon;
grant execute on function public.registrar_venta(jsonb, text, text) to authenticated;
grant execute on function public.resumen_dashboard()                to authenticated;
