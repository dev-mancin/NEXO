-- =====================================================================
-- NEXO · Bloque A: trazabilidad de inventario (idempotente)
--   1) Historial de movimientos (automático, por trigger)
--   2) Reponer stock (RPC)
--   3) Alertas de stock bajo en el resumen
--   6) Anular venta (devuelve stock, no borra)
-- Requiere haber ejecutado antes nexo_schema.sql
-- =====================================================================

-- Ventas: estado y datos de anulación
alter table public.ventas add column if not exists estado text not null default 'completada';
do $$ begin
  alter table public.ventas add constraint ventas_estado_ck check (estado in ('completada','anulada'));
exception when duplicate_object then null; end $$;
alter table public.ventas add column if not exists anulada_en timestamptz;
alter table public.ventas add column if not exists anulada_por uuid references public.perfiles(id);
alter table public.ventas add column if not exists motivo_anulacion text;

-- Historial de movimientos de inventario
create table if not exists public.movimientos_inventario (
  id              uuid primary key default gen_random_uuid(),
  producto_id     uuid references public.productos(id) on delete set null,
  producto_nombre text not null,
  tipo            text not null check (tipo in ('creacion','venta','ingreso','ajuste','anulacion','precio')),
  cantidad        int  not null default 0,          -- variación de stock (+ entra, - sale)
  stock_anterior  int,
  stock_nuevo     int,
  precio_anterior numeric(12,2),
  precio_nuevo    numeric(12,2),
  nota            text,
  venta_id        uuid references public.ventas(id) on delete set null,
  usuario_id      uuid default auth.uid() references public.perfiles(id) on delete set null,
  creado_en       timestamptz not null default now()
);
create index if not exists mov_fecha_idx    on public.movimientos_inventario (creado_en desc);
create index if not exists mov_producto_idx on public.movimientos_inventario (producto_id);

alter table public.movimientos_inventario enable row level security;
drop policy if exists mov_select on public.movimientos_inventario;
create policy mov_select on public.movimientos_inventario for select to authenticated using (public.es_admin());

-- Registro automático: cualquier cambio de stock o precio en productos deja huella.
-- El tipo lo fijan las funciones (venta/ingreso/anulacion); una edición directa cuenta como "ajuste".
create or replace function public.log_movimiento_producto()
returns trigger language plpgsql security definer set search_path = public as $$
declare
  v_tipo  text := coalesce(nullif(current_setting('nexo.tipo', true), ''), 'ajuste');
  v_nota  text := nullif(current_setting('nexo.nota', true), '');
  v_venta uuid := nullif(current_setting('nexo.venta', true), '')::uuid;
begin
  if tg_op = 'INSERT' then
    insert into public.movimientos_inventario (producto_id, producto_nombre, tipo, cantidad, stock_anterior, stock_nuevo, precio_nuevo, nota)
    values (new.id, new.nombre, 'creacion', new.stock, 0, new.stock, new.precio, 'Producto creado');
    return new;
  end if;
  if new.stock is distinct from old.stock then
    insert into public.movimientos_inventario (producto_id, producto_nombre, tipo, cantidad, stock_anterior, stock_nuevo, nota, venta_id)
    values (new.id, new.nombre, v_tipo, new.stock - old.stock, old.stock, new.stock, v_nota, v_venta);
  end if;
  if new.precio is distinct from old.precio then
    insert into public.movimientos_inventario (producto_id, producto_nombre, tipo, precio_anterior, precio_nuevo)
    values (new.id, new.nombre, 'precio', old.precio, new.precio);
  end if;
  return new;
end $$;

drop trigger if exists productos_log on public.productos;
create trigger productos_log after insert or update on public.productos
  for each row execute function public.log_movimiento_producto();

-- registrar_venta: ahora marca el movimiento como "venta" y lo enlaza a la venta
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
    insert into public.venta_items (venta_id, producto_id, nombre, cantidad, precio_unitario)
    values (v_id, p.id, p.nombre, cant, p.precio);
    v_total := v_total + p.precio * cant;
  end loop;

  update public.ventas set total = v_total where id = v_id;
  return v_id;
end $$;

-- Reponer stock (solo administrador)
create or replace function public.reponer_stock(p_producto uuid, p_cantidad int, p_nota text default null)
returns int language plpgsql security definer set search_path = public as $$
declare v_stock int;
begin
  if not public.es_admin() then raise exception 'Solo el administrador puede reponer stock'; end if;
  if p_cantidad is null or p_cantidad <= 0 then raise exception 'La cantidad debe ser mayor a 0'; end if;
  perform set_config('nexo.tipo', 'ingreso', true);
  perform set_config('nexo.venta', '', true);
  perform set_config('nexo.nota', coalesce(nullif(trim(p_nota), ''), 'Ingreso de mercadería'), true);
  update public.productos set stock = stock + p_cantidad where id = p_producto returning stock into v_stock;
  if not found then raise exception 'Producto no encontrado'; end if;
  return v_stock;
end $$;

-- Anular venta (solo administrador): devuelve el stock y deja la venta marcada, sin borrarla
create or replace function public.anular_venta(p_venta uuid, p_motivo text default null)
returns void language plpgsql security definer set search_path = public as $$
declare v public.ventas%rowtype; it record;
begin
  if not public.es_admin() then raise exception 'Solo el administrador puede anular ventas'; end if;
  select * into v from public.ventas where id = p_venta for update;
  if not found then raise exception 'Venta no encontrada'; end if;
  if v.estado = 'anulada' then raise exception 'La venta ya estaba anulada'; end if;

  perform set_config('nexo.tipo', 'anulacion', true);
  perform set_config('nexo.venta', p_venta::text, true);
  perform set_config('nexo.nota', coalesce(nullif(trim(p_motivo), ''), 'Venta anulada'), true);

  for it in select producto_id, cantidad from public.venta_items where venta_id = p_venta and producto_id is not null loop
    update public.productos set stock = stock + it.cantidad where id = it.producto_id;
  end loop;

  update public.ventas
     set estado = 'anulada', anulada_en = now(), anulada_por = auth.uid(),
         motivo_anulacion = nullif(trim(p_motivo), '')
   where id = p_venta;
end $$;

-- Resumen: ignora ventas anuladas e incluye la lista de productos por agotarse
create or replace function public.resumen_dashboard()
returns jsonb language plpgsql stable security invoker set search_path = public as $$
declare
  tz  constant text := 'America/Lima';
  hoy date := (now() at time zone 'America/Lima')::date;
  r jsonb;
begin
  select jsonb_build_object(
    'ventas_hoy', count(*) filter (where (creado_en at time zone tz)::date = hoy),
    'total_hoy',  coalesce(sum(total) filter (where (creado_en at time zone tz)::date = hoy), 0),
    'total_mes',  coalesce(sum(total) filter (where date_trunc('month', creado_en at time zone tz) = date_trunc('month', hoy::timestamp)), 0)
  ) into r from public.ventas where estado = 'completada';

  return r || jsonb_build_object(
    'productos',         (select count(*) from public.productos where activo),
    'stock_bajo',        (select count(*) from public.productos where activo and stock <= stock_minimo),
    'valor_inventario',  (select coalesce(sum(precio * stock), 0) from public.productos where activo),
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
revoke all on function public.reponer_stock(uuid, int, text)     from public, anon;
revoke all on function public.anular_venta(uuid, text)           from public, anon;
revoke all on function public.resumen_dashboard()                from public, anon;
grant execute on function public.registrar_venta(jsonb, text, text) to authenticated;
grant execute on function public.reponer_stock(uuid, int, text)     to authenticated;
grant execute on function public.anular_venta(uuid, text)           to authenticated;
grant execute on function public.resumen_dashboard()                to authenticated;
