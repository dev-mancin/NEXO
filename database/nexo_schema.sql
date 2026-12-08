-- =====================================================================
-- NEXO · Esquema Supabase (idempotente: se puede ejecutar varias veces)
-- Ejecutar en Supabase > SQL Editor.
-- Agrega: perfiles/roles, ventas, detalle de venta, RLS por rol,
-- registro atómico de ventas y resumen para el dashboard.
-- =====================================================================

-- 1) PERFILES (rol por usuario) ---------------------------------------
create table if not exists public.perfiles (
  id        uuid primary key references auth.users(id) on delete cascade,
  nombre    text not null default '',
  email     text,
  rol       text not null default 'vendedor' check (rol in ('administrador','vendedor')),
  activo    boolean not null default true,
  creado_en timestamptz not null default now()
);

create or replace function public.es_admin()
returns boolean language sql stable security definer set search_path = public as $$
  select exists (select 1 from public.perfiles where id = auth.uid() and rol = 'administrador' and activo);
$$;

-- Alta automática de perfil: el PRIMER usuario del sistema es administrador.
create or replace function public.nuevo_usuario()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  insert into public.perfiles (id, email, nombre, rol)
  values (new.id, new.email,
          coalesce(nullif(trim(new.raw_user_meta_data->>'nombre'),''), split_part(new.email,'@',1), ''),
          case when exists (select 1 from public.perfiles) then 'vendedor' else 'administrador' end)
  on conflict (id) do nothing;
  return new;
end $$;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created after insert on auth.users
  for each row execute function public.nuevo_usuario();

-- Perfiles para usuarios que ya existían (el más antiguo = administrador).
insert into public.perfiles (id, email, nombre, rol)
select u.id, u.email, split_part(u.email,'@',1),
       case when u.id = (select id from auth.users order by created_at limit 1)
            then 'administrador' else 'vendedor' end
from auth.users u
on conflict (id) do nothing;

-- 2) MEJORAS A PRODUCTOS / CATEGORÍAS ---------------------------------
alter table public.productos add column if not exists stock_minimo int     not null default 5;
alter table public.productos add column if not exists activo       boolean not null default true;
alter table public.productos alter column user_id set default auth.uid();
alter table public.categorias alter column user_id set default auth.uid();

do $$ begin
  alter table public.productos add constraint productos_precio_ck check (precio >= 0) not valid;
exception when duplicate_object then null; end $$;
do $$ begin
  alter table public.productos add constraint productos_stock_ck check (stock >= 0) not valid;
exception when duplicate_object then null; end $$;

create index if not exists productos_categoria_idx on public.productos (categoria_id);
create index if not exists productos_nombre_idx    on public.productos (lower(nombre));

create or replace function public.touch_actualizado()
returns trigger language plpgsql as $$
begin new.actualizado_en := now(); return new; end $$;

drop trigger if exists productos_touch on public.productos;
create trigger productos_touch before update on public.productos
  for each row execute function public.touch_actualizado();

-- 3) VENTAS -------------------------------------------------------------
create table if not exists public.ventas (
  id          uuid primary key default gen_random_uuid(),
  vendedor_id uuid not null default auth.uid() references public.perfiles(id),
  total       numeric(12,2) not null default 0 check (total >= 0),
  metodo_pago text not null default 'efectivo' check (metodo_pago in ('efectivo','tarjeta','yape','plin','transferencia')),
  cliente     text,
  creado_en   timestamptz not null default now()
);
create index if not exists ventas_fecha_idx    on public.ventas (creado_en desc);
create index if not exists ventas_vendedor_idx on public.ventas (vendedor_id);

create table if not exists public.venta_items (
  id              uuid primary key default gen_random_uuid(),
  venta_id        uuid not null references public.ventas(id) on delete cascade,
  producto_id     uuid references public.productos(id) on delete set null,
  nombre          text not null,                       -- copia del nombre al momento de vender
  cantidad        int  not null check (cantidad > 0),
  precio_unitario numeric(12,2) not null check (precio_unitario >= 0),
  subtotal        numeric(12,2) generated always as (cantidad * precio_unitario) stored
);
create index if not exists venta_items_venta_idx    on public.venta_items (venta_id);
create index if not exists venta_items_producto_idx on public.venta_items (producto_id);

-- 4) RLS ----------------------------------------------------------------
alter table public.perfiles    enable row level security;
alter table public.productos   enable row level security;
alter table public.categorias  enable row level security;
alter table public.ventas      enable row level security;
alter table public.venta_items enable row level security;

do $$ declare r record; begin
  for r in select policyname, tablename from pg_policies
           where schemaname = 'public'
             and tablename in ('productos','categorias','perfiles','ventas','venta_items')
  loop execute format('drop policy %I on public.%I', r.policyname, r.tablename); end loop;
end $$;

-- Inventario compartido: todos leen, solo el administrador escribe.
create policy productos_select  on public.productos  for select to authenticated using (true);
create policy productos_insert  on public.productos  for insert to authenticated with check (public.es_admin());
create policy productos_update  on public.productos  for update to authenticated using (public.es_admin()) with check (public.es_admin());
create policy productos_delete  on public.productos  for delete to authenticated using (public.es_admin());

create policy categorias_select on public.categorias for select to authenticated using (true);
create policy categorias_insert on public.categorias for insert to authenticated with check (public.es_admin());
create policy categorias_update on public.categorias for update to authenticated using (public.es_admin()) with check (public.es_admin());
create policy categorias_delete on public.categorias for delete to authenticated using (public.es_admin());

-- Perfiles: cada quien ve el suyo, el admin ve y edita todos.
create policy perfiles_select on public.perfiles for select to authenticated using (id = auth.uid() or public.es_admin());
create policy perfiles_update on public.perfiles for update to authenticated using (public.es_admin()) with check (public.es_admin());

-- Ventas: el vendedor ve las suyas, el admin todas. Se crean solo con registrar_venta().
create policy ventas_select on public.ventas for select to authenticated using (vendedor_id = auth.uid() or public.es_admin());
create policy venta_items_select on public.venta_items for select to authenticated
  using (exists (select 1 from public.ventas v where v.id = venta_id and (v.vendedor_id = auth.uid() or public.es_admin())));

-- 5) FUNCIONES ------------------------------------------------------------
-- Venta atómica: valida stock con bloqueo de fila, descuenta y registra el detalle.
-- p_items = [{"producto_id":"<uuid>","cantidad":2}, ...]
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

-- Resumen del dashboard (respeta RLS: el vendedor ve solo sus ventas).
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
  ) into r from public.ventas;

  return r || jsonb_build_object(
    'productos',         (select count(*) from public.productos where activo),
    'stock_bajo',        (select count(*) from public.productos where activo and stock <= stock_minimo),
    'valor_inventario',  (select coalesce(sum(precio * stock), 0) from public.productos where activo),
    'ultimos_7_dias', (
      select coalesce(jsonb_agg(jsonb_build_object('dia', d::date::text, 'total', coalesce(t.total, 0)) order by d), '[]'::jsonb)
      from generate_series(hoy - 6, hoy, interval '1 day') d
      left join (select (creado_en at time zone tz)::date as dia, sum(total) as total from public.ventas group by 1) t
             on t.dia = d::date),
    'top_productos', (
      select coalesce(jsonb_agg(to_jsonb(x)), '[]'::jsonb) from (
        select vi.nombre, sum(vi.cantidad)::int as unidades
        from public.venta_items vi join public.ventas v on v.id = vi.venta_id
        where v.creado_en >= now() - interval '30 days'
        group by vi.nombre order by 2 desc limit 5) x)
  );
end $$;

revoke all on function public.registrar_venta(jsonb, text, text) from public, anon;
revoke all on function public.resumen_dashboard() from public, anon;
grant execute on function public.registrar_venta(jsonb, text, text) to authenticated;
grant execute on function public.resumen_dashboard() to authenticated;
grant execute on function public.es_admin() to authenticated;
