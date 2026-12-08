-- =====================================================================
-- NEXO · Bloque D: multi-negocio, 2FA para administradores, caja,
--                  panel de plataforma, anuncios y control de versiones.
-- Requiere nexo_schema.sql, nexo_bloque_a.sql, _b.sql y _c.sql.
-- Se ejecuta de una sola vez (transacción implícita): si algo falla, no cambia nada.
-- Tus datos actuales pasan a un "Negocio principal" (aprobado) y tu usuario
-- administrador más antiguo queda como SUPERADMIN de la plataforma.
-- =====================================================================

-- 1) NEGOCIOS ---------------------------------------------------------
create table if not exists public.negocios (
  id            uuid primary key default gen_random_uuid(),
  nombre        text not null check (char_length(trim(nombre)) between 2 and 80),
  rubro         text not null default 'Otro' check (char_length(trim(rubro)) between 2 and 40),
  estado        text not null default 'pendiente' check (estado in ('pendiente','aprobado','rechazado','suspendido')),
  codigo        text not null unique default upper(substr(md5(random()::text || clock_timestamp()::text), 1, 10)),
  creado_por    uuid references public.perfiles(id) on delete set null,
  creado_en     timestamptz not null default now(),
  revisado_en   timestamptz,
  nota_revision text
);
alter table public.negocios enable row level security;

alter table public.perfiles add column if not exists negocio_id    uuid references public.negocios(id) on delete set null;
alter table public.perfiles add column if not exists es_superadmin  boolean not null default false;
alter table public.perfiles add column if not exists pendiente      boolean not null default false;
create index if not exists perfiles_negocio_idx on public.perfiles (negocio_id);

alter table public.categorias             add column if not exists negocio_id uuid references public.negocios(id) on delete cascade;
alter table public.productos              add column if not exists negocio_id uuid references public.negocios(id) on delete cascade;
alter table public.ventas                 add column if not exists negocio_id uuid references public.negocios(id) on delete cascade;
alter table public.gastos                 add column if not exists negocio_id uuid references public.negocios(id) on delete cascade;
alter table public.movimientos_inventario add column if not exists negocio_id uuid references public.negocios(id) on delete cascade;

-- 2) MIGRAR LO EXISTENTE a un "Negocio principal" -----------------------
do $$
declare v_admin uuid; v_neg uuid;
begin
  select id into v_admin from public.perfiles where rol = 'administrador' order by creado_en limit 1;
  if v_admin is not null and not exists (select 1 from public.negocios) then
    insert into public.negocios (nombre, rubro, estado, creado_por)
    values ('Negocio principal', 'Otro', 'aprobado', v_admin) returning id into v_neg;
    update public.perfiles set negocio_id = v_neg where negocio_id is null;
    update public.perfiles set es_superadmin = true where id = v_admin;
  else
    select id into v_neg from public.negocios order by creado_en limit 1;
  end if;
  if v_neg is not null then
    update public.categorias             set negocio_id = v_neg where negocio_id is null;
    update public.productos              set negocio_id = v_neg where negocio_id is null;
    update public.ventas                 set negocio_id = v_neg where negocio_id is null;
    update public.gastos                 set negocio_id = v_neg where negocio_id is null;
    update public.movimientos_inventario set negocio_id = v_neg where negocio_id is null;
  end if;
end $$;

-- 3) FUNCIONES DE SEGURIDAD ----------------------------------------------
-- aal2 = el usuario ya pasó el segundo factor (app Authenticator).
create or replace function public.aal2() returns boolean
language sql stable set search_path = public as $$
  select coalesce(auth.jwt() ->> 'aal', '') = 'aal2';
$$;

create or replace function public.mi_negocio_raw() returns uuid
language sql stable security definer set search_path = public as $$
  select negocio_id from public.perfiles where id = auth.uid();
$$;

-- Negocio con el que se puede trabajar ahora (aprobado, usuario activo; admins solo con 2FA).
create or replace function public.mi_negocio() returns uuid
language sql stable security definer set search_path = public as $$
  select p.negocio_id
    from public.perfiles p join public.negocios n on n.id = p.negocio_id
   where p.id = auth.uid() and p.activo and not p.pendiente and n.estado = 'aprobado'
     and (p.rol = 'vendedor' or public.aal2());
$$;

create or replace function public.es_admin() returns boolean
language sql stable security definer set search_path = public as $$
  select public.aal2() and exists (
    select 1 from public.perfiles p join public.negocios n on n.id = p.negocio_id
     where p.id = auth.uid() and p.rol = 'administrador' and p.activo and not p.pendiente and n.estado = 'aprobado');
$$;

create or replace function public.es_superadmin() returns boolean
language sql stable security definer set search_path = public as $$
  select public.aal2() and exists (
    select 1 from public.perfiles where id = auth.uid() and es_superadmin and activo);
$$;

-- Defaults y obligatoriedad del negocio en cada tabla
alter table public.categorias             alter column negocio_id set default public.mi_negocio();
alter table public.productos              alter column negocio_id set default public.mi_negocio();
alter table public.ventas                 alter column negocio_id set default public.mi_negocio();
alter table public.gastos                 alter column negocio_id set default public.mi_negocio();
alter table public.movimientos_inventario alter column negocio_id set default public.mi_negocio();
do $$ begin
  alter table public.categorias             alter column negocio_id set not null;
  alter table public.productos              alter column negocio_id set not null;
  alter table public.ventas                 alter column negocio_id set not null;
  alter table public.gastos                 alter column negocio_id set not null;
  alter table public.movimientos_inventario alter column negocio_id set not null;
end $$;
create index if not exists categorias_neg_idx on public.categorias (negocio_id);
create index if not exists productos_neg_idx  on public.productos  (negocio_id);
create index if not exists ventas_neg_idx     on public.ventas     (negocio_id, creado_en desc);
create index if not exists gastos_neg_idx     on public.gastos     (negocio_id, fecha desc);
create index if not exists mov_neg_idx        on public.movimientos_inventario (negocio_id, creado_en desc);

-- 4) CAJA, ANUNCIOS, VERSIÓN, AUDITORÍA ------------------------------------
create table if not exists public.cajas (
  id                uuid primary key default gen_random_uuid(),
  negocio_id        uuid not null references public.negocios(id) on delete cascade,
  usuario_id        uuid not null default auth.uid() references public.perfiles(id),
  estado            text not null default 'abierta' check (estado in ('abierta','cerrada')),
  monto_inicial     numeric(12,2) not null default 0 check (monto_inicial >= 0),
  abierta_en        timestamptz not null default now(),
  cerrada_en        timestamptz,
  n_ventas          int,
  total_ventas      numeric(12,2),
  efectivo_esperado numeric(12,2),
  monto_contado     numeric(12,2),
  diferencia        numeric(12,2),
  nota              text
);
create unique index if not exists cajas_una_abierta on public.cajas (usuario_id) where estado = 'abierta';
create index if not exists cajas_neg_idx on public.cajas (negocio_id, abierta_en desc);
alter table public.cajas enable row level security;
alter table public.ventas add column if not exists caja_id uuid references public.cajas(id);

create table if not exists public.anuncios (
  id         uuid primary key default gen_random_uuid(),
  titulo     text not null check (char_length(trim(titulo)) between 2 and 80),
  mensaje    text not null check (char_length(trim(mensaje)) between 2 and 600),
  tipo       text not null default 'aviso' check (tipo in ('actualizacion','aviso','mantenimiento','novedad')),
  activo     boolean not null default true,
  creado_en  timestamptz not null default now(),
  creado_por uuid default auth.uid() references public.perfiles(id) on delete set null
);
alter table public.anuncios enable row level security;

create table if not exists public.app_config (
  id             int primary key default 1 check (id = 1),
  version_code   int  not null default 1,
  version_name   text not null default '1.0',
  apk_url        text,
  notas          text,
  obligatoria    boolean not null default false,
  actualizado_en timestamptz not null default now()
);
insert into public.app_config (id, version_code, version_name, apk_url, notas)
values (1, 2, '2.0', '',
        'Varios negocios, verificación en dos pasos para administradores, caja y novedades.')
on conflict (id) do nothing;
alter table public.app_config enable row level security;

create table if not exists public.auditoria (
  id         uuid primary key default gen_random_uuid(),
  negocio_id uuid references public.negocios(id) on delete set null,
  usuario_id uuid default auth.uid() references public.perfiles(id) on delete set null,
  accion     text not null,
  detalle    jsonb,
  creado_en  timestamptz not null default now()
);
create index if not exists auditoria_idx on public.auditoria (creado_en desc);
alter table public.auditoria enable row level security;

create or replace function public.log_aud(p_negocio uuid, p_accion text, p_detalle jsonb default null) returns void
language sql security definer set search_path = public as $$
  insert into public.auditoria (negocio_id, usuario_id, accion, detalle) values (p_negocio, auth.uid(), p_accion, p_detalle);
$$;

-- 5) ALTA DE USUARIOS: ya nadie es admin por defecto ------------------------
create or replace function public.nuevo_usuario()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  insert into public.perfiles (id, email, nombre, rol, activo)
  values (new.id, new.email,
          coalesce(nullif(trim(new.raw_user_meta_data->>'nombre'), ''), split_part(new.email, '@', 1), ''),
          'vendedor', true)
  on conflict (id) do nothing;
  return new;
end $$;

-- 6) RLS (se recrean TODAS las políticas) -----------------------------------
do $$ declare r record; begin
  for r in select policyname, tablename from pg_policies
           where schemaname = 'public'
             and tablename in ('productos','categorias','perfiles','ventas','venta_items','gastos',
                               'movimientos_inventario','negocios','cajas','anuncios','app_config','auditoria')
  loop execute format('drop policy %I on public.%I', r.policyname, r.tablename); end loop;
end $$;

create policy productos_select on public.productos for select to authenticated using (negocio_id = (select public.mi_negocio()));
create policy productos_insert on public.productos for insert to authenticated with check (public.es_admin() and negocio_id = (select public.mi_negocio()));
create policy productos_update on public.productos for update to authenticated using (public.es_admin() and negocio_id = (select public.mi_negocio())) with check (negocio_id = (select public.mi_negocio()));
create policy productos_delete on public.productos for delete to authenticated using (public.es_admin() and negocio_id = (select public.mi_negocio()));

create policy categorias_select on public.categorias for select to authenticated using (negocio_id = (select public.mi_negocio()));
create policy categorias_insert on public.categorias for insert to authenticated with check (public.es_admin() and negocio_id = (select public.mi_negocio()));
create policy categorias_update on public.categorias for update to authenticated using (public.es_admin() and negocio_id = (select public.mi_negocio())) with check (negocio_id = (select public.mi_negocio()));
create policy categorias_delete on public.categorias for delete to authenticated using (public.es_admin() and negocio_id = (select public.mi_negocio()));

create policy ventas_select on public.ventas for select to authenticated
  using (negocio_id = (select public.mi_negocio()) and (vendedor_id = auth.uid() or public.es_admin()));
create policy venta_items_select on public.venta_items for select to authenticated
  using (exists (select 1 from public.ventas v where v.id = venta_id));

create policy gastos_select on public.gastos for select to authenticated using (public.es_admin() and negocio_id = (select public.mi_negocio()));
create policy gastos_insert on public.gastos for insert to authenticated with check (public.es_admin() and negocio_id = (select public.mi_negocio()));
create policy gastos_delete on public.gastos for delete to authenticated using (public.es_admin() and negocio_id = (select public.mi_negocio()));

create policy mov_select on public.movimientos_inventario for select to authenticated using (public.es_admin() and negocio_id = (select public.mi_negocio()));

create policy cajas_select on public.cajas for select to authenticated
  using (negocio_id = (select public.mi_negocio()) and (usuario_id = auth.uid() or public.es_admin()));

-- Perfiles: cada quien ve el suyo; el admin ve su equipo; la plataforma ve todos. Sin escritura directa.
create policy perfiles_select on public.perfiles for select to authenticated
  using (id = auth.uid() or public.es_superadmin() or (public.es_admin() and negocio_id = (select public.mi_negocio())));

-- Negocios: cada usuario ve el suyo; la plataforma ve todos. Escritura solo por funciones.
create policy negocios_select on public.negocios for select to authenticated
  using (id = (select public.mi_negocio_raw()) or public.es_superadmin());

create policy anuncios_select on public.anuncios for select to authenticated using (activo or public.es_superadmin());
create policy anuncios_insert on public.anuncios for insert to authenticated with check (public.es_superadmin());
create policy anuncios_update on public.anuncios for update to authenticated using (public.es_superadmin()) with check (public.es_superadmin());
create policy anuncios_delete on public.anuncios for delete to authenticated using (public.es_superadmin());

create policy app_config_select on public.app_config for select to anon, authenticated using (true);

create policy auditoria_select on public.auditoria for select to authenticated
  using (public.es_superadmin() or (public.es_admin() and negocio_id = (select public.mi_negocio())));

-- Privilegios mínimos
revoke all on public.perfiles, public.negocios, public.cajas, public.auditoria, public.app_config, public.anuncios from anon;
revoke all on public.productos, public.categorias, public.ventas, public.venta_items, public.gastos, public.movimientos_inventario from anon;
revoke insert, update, delete on public.perfiles, public.negocios, public.cajas, public.auditoria, public.app_config from authenticated;
grant select on public.app_config to anon;

-- 7) FUNCIONES DE NEGOCIO ---------------------------------------------------
create or replace function public.mi_estado() returns jsonb
language sql stable security definer set search_path = public as $$
  select jsonb_build_object(
    'id', p.id, 'nombre', p.nombre, 'email', p.email, 'rol', p.rol, 'activo', p.activo,
    'pendiente', p.pendiente, 'es_superadmin', p.es_superadmin,
    'negocio', case when n.id is null then null else jsonb_build_object(
        'id', n.id, 'nombre', n.nombre, 'rubro', n.rubro, 'estado', n.estado, 'nota', n.nota_revision,
        'codigo', case when p.rol = 'administrador' then n.codigo end) end)
  from public.perfiles p left join public.negocios n on n.id = p.negocio_id
  where p.id = auth.uid();
$$;

create or replace function public.crear_negocio(p_nombre text, p_rubro text) returns uuid
language plpgsql security definer set search_path = public as $$
declare v_p public.perfiles%rowtype; v_id uuid;
begin
  select * into v_p from public.perfiles where id = auth.uid() for update;
  if not found then raise exception 'Perfil no encontrado'; end if;
  if v_p.negocio_id is not null then raise exception 'Ya perteneces a un negocio'; end if;
  if char_length(trim(coalesce(p_nombre, ''))) < 2 then raise exception 'Escribe el nombre del negocio'; end if;
  if char_length(trim(coalesce(p_rubro, ''))) < 2 then raise exception 'Indica el rubro del negocio'; end if;
  insert into public.negocios (nombre, rubro, creado_por) values (trim(p_nombre), trim(p_rubro), auth.uid()) returning id into v_id;
  update public.perfiles set negocio_id = v_id, rol = 'administrador', activo = true, pendiente = false where id = auth.uid();
  perform public.log_aud(v_id, 'negocio_creado', jsonb_build_object('nombre', trim(p_nombre), 'rubro', trim(p_rubro)));
  return v_id;
end $$;

create or replace function public.unirse_negocio(p_codigo text) returns void
language plpgsql security definer set search_path = public as $$
declare v_p public.perfiles%rowtype; n public.negocios%rowtype;
begin
  select * into v_p from public.perfiles where id = auth.uid() for update;
  if not found then raise exception 'Perfil no encontrado'; end if;
  if v_p.negocio_id is not null then raise exception 'Ya perteneces a un negocio'; end if;
  select * into n from public.negocios where codigo = upper(trim(coalesce(p_codigo, ''))) and estado = 'aprobado';
  if not found then raise exception 'Código no válido'; end if;
  update public.perfiles set negocio_id = n.id, rol = 'vendedor', activo = false, pendiente = true where id = auth.uid();
  perform public.log_aud(n.id, 'solicitud_ingreso', jsonb_build_object('usuario', auth.uid()));
end $$;

create or replace function public.gestionar_miembro(p_id uuid, p_accion text) returns void
language plpgsql security definer set search_path = public as $$
declare v_neg uuid := public.mi_negocio(); t public.perfiles%rowtype;
begin
  if not public.es_admin() or v_neg is null then raise exception 'Solo el administrador del negocio puede hacer esto'; end if;
  select * into t from public.perfiles where id = p_id for update;
  if not found or t.negocio_id is distinct from v_neg then raise exception 'Usuario no encontrado en tu negocio'; end if;
  if t.id = auth.uid() then raise exception 'No puedes cambiar tu propio acceso'; end if;
  if t.es_superadmin then raise exception 'Acción no permitida'; end if;
  if p_accion = 'aprobar' then update public.perfiles set activo = true, pendiente = false where id = p_id;
  elsif p_accion = 'rechazar' or p_accion = 'quitar' then
    update public.perfiles set negocio_id = null, rol = 'vendedor', activo = true, pendiente = false where id = p_id;
  elsif p_accion = 'activar' then update public.perfiles set activo = true, pendiente = false where id = p_id;
  elsif p_accion = 'desactivar' then update public.perfiles set activo = false where id = p_id;
  elsif p_accion = 'admin' then update public.perfiles set rol = 'administrador' where id = p_id;
  elsif p_accion = 'vendedor' then update public.perfiles set rol = 'vendedor' where id = p_id;
  else raise exception 'Acción no válida'; end if;
  perform public.log_aud(v_neg, 'miembro_' || p_accion, jsonb_build_object('usuario', p_id));
end $$;

create or replace function public.regenerar_codigo() returns text
language plpgsql security definer set search_path = public as $$
declare v_neg uuid := public.mi_negocio(); v_cod text;
begin
  if not public.es_admin() or v_neg is null then raise exception 'Solo el administrador puede hacer esto'; end if;
  update public.negocios set codigo = upper(substr(md5(random()::text || clock_timestamp()::text), 1, 10)) where id = v_neg returning codigo into v_cod;
  perform public.log_aud(v_neg, 'codigo_regenerado', null);
  return v_cod;
end $$;

create or replace function public.actualizar_negocio(p_nombre text, p_rubro text) returns void
language plpgsql security definer set search_path = public as $$
declare v_neg uuid := public.mi_negocio();
begin
  if not public.es_admin() or v_neg is null then raise exception 'Solo el administrador puede hacer esto'; end if;
  if char_length(trim(coalesce(p_nombre, ''))) < 2 or char_length(trim(coalesce(p_rubro, ''))) < 2 then raise exception 'Nombre y rubro son obligatorios'; end if;
  update public.negocios set nombre = trim(p_nombre), rubro = trim(p_rubro) where id = v_neg;
end $$;

-- Caja ---------------------------------------------------------------------
create or replace function public.abrir_caja(p_monto numeric default 0, p_nota text default null) returns uuid
language plpgsql security definer set search_path = public as $$
declare v_neg uuid := public.mi_negocio(); v_id uuid;
begin
  if v_neg is null then raise exception 'Tu negocio no está activo'; end if;
  if p_monto is null or p_monto < 0 then raise exception 'El monto inicial no es válido'; end if;
  if exists (select 1 from public.cajas where usuario_id = auth.uid() and estado = 'abierta') then raise exception 'Ya tienes una caja abierta'; end if;
  insert into public.cajas (negocio_id, usuario_id, monto_inicial, nota) values (v_neg, auth.uid(), p_monto, nullif(trim(p_nota), '')) returning id into v_id;
  return v_id;
end $$;

create or replace function public.resumen_caja() returns jsonb
language plpgsql stable security definer set search_path = public as $$
declare c public.cajas%rowtype; v_n int; v_tot numeric; v_ef numeric;
begin
  select * into c from public.cajas where usuario_id = auth.uid() and estado = 'abierta';
  if not found then return null; end if;
  select count(*), coalesce(sum(total), 0), coalesce(sum(total) filter (where metodo_pago = 'efectivo'), 0)
    into v_n, v_tot, v_ef from public.ventas where caja_id = c.id and estado = 'completada';
  return jsonb_build_object('id', c.id, 'abierta_en', c.abierta_en, 'monto_inicial', c.monto_inicial,
    'n_ventas', v_n, 'total_ventas', v_tot, 'efectivo_ventas', v_ef, 'efectivo_esperado', c.monto_inicial + v_ef);
end $$;

create or replace function public.cerrar_caja(p_contado numeric, p_nota text default null) returns jsonb
language plpgsql security definer set search_path = public as $$
declare c public.cajas%rowtype; v_n int; v_tot numeric; v_ef numeric; v_esp numeric;
begin
  if p_contado is null or p_contado < 0 then raise exception 'El monto contado no es válido'; end if;
  select * into c from public.cajas where usuario_id = auth.uid() and estado = 'abierta' for update;
  if not found then raise exception 'No tienes una caja abierta'; end if;
  select count(*), coalesce(sum(total), 0), coalesce(sum(total) filter (where metodo_pago = 'efectivo'), 0)
    into v_n, v_tot, v_ef from public.ventas where caja_id = c.id and estado = 'completada';
  v_esp := c.monto_inicial + v_ef;
  update public.cajas set estado = 'cerrada', cerrada_en = now(), n_ventas = v_n, total_ventas = v_tot,
         efectivo_esperado = v_esp, monto_contado = p_contado, diferencia = p_contado - v_esp,
         nota = coalesce(nullif(trim(p_nota), ''), nota)
   where id = c.id;
  return jsonb_build_object('n_ventas', v_n, 'total_ventas', v_tot, 'efectivo_esperado', v_esp,
                            'monto_contado', p_contado, 'diferencia', p_contado - v_esp);
end $$;

-- Venta atómica, con caja obligatoria y aislada por negocio -------------------
create or replace function public.registrar_venta(p_items jsonb, p_metodo text default 'efectivo', p_cliente text default null)
returns uuid language plpgsql security definer set search_path = public as $$
declare
  v_neg uuid := public.mi_negocio(); v_caja uuid;
  v_id uuid; v_total numeric := 0; it jsonb; p public.productos%rowtype; cant int;
begin
  if auth.uid() is null then raise exception 'No autenticado'; end if;
  if v_neg is null then raise exception 'Tu negocio o tu usuario no están activos'; end if;
  if p_items is null or jsonb_typeof(p_items) <> 'array' or jsonb_array_length(p_items) = 0 then
    raise exception 'El carrito está vacío';
  end if;
  select id into v_caja from public.cajas where usuario_id = auth.uid() and estado = 'abierta';
  if v_caja is null then raise exception 'Abre tu caja antes de vender'; end if;

  insert into public.ventas (negocio_id, caja_id, vendedor_id, total, metodo_pago, cliente)
  values (v_neg, v_caja, auth.uid(), 0, coalesce(p_metodo, 'efectivo'), nullif(trim(p_cliente), '')) returning id into v_id;

  perform set_config('nexo.tipo', 'venta', true);
  perform set_config('nexo.venta', v_id::text, true);
  perform set_config('nexo.nota', '', true);

  for it in select * from jsonb_array_elements(p_items) loop
    cant := (it->>'cantidad')::int;
    if cant is null or cant <= 0 then raise exception 'Cantidad inválida'; end if;
    select * into p from public.productos where id = (it->>'producto_id')::uuid and activo and negocio_id = v_neg for update;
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

create or replace function public.reponer_stock(p_producto uuid, p_cantidad int, p_nota text default null)
returns int language plpgsql security definer set search_path = public as $$
declare v_stock int; v_neg uuid := public.mi_negocio();
begin
  if not public.es_admin() or v_neg is null then raise exception 'Solo el administrador puede reponer stock'; end if;
  if p_cantidad is null or p_cantidad <= 0 then raise exception 'La cantidad debe ser mayor a 0'; end if;
  perform set_config('nexo.tipo', 'ingreso', true);
  perform set_config('nexo.venta', '', true);
  perform set_config('nexo.nota', coalesce(nullif(trim(p_nota), ''), 'Ingreso de mercadería'), true);
  update public.productos set stock = stock + p_cantidad where id = p_producto and negocio_id = v_neg returning stock into v_stock;
  if not found then raise exception 'Producto no encontrado'; end if;
  return v_stock;
end $$;

create or replace function public.anular_venta(p_venta uuid, p_motivo text default null)
returns void language plpgsql security definer set search_path = public as $$
declare v public.ventas%rowtype; it record; v_neg uuid := public.mi_negocio();
begin
  if not public.es_admin() or v_neg is null then raise exception 'Solo el administrador puede anular ventas'; end if;
  select * into v from public.ventas where id = p_venta and negocio_id = v_neg for update;
  if not found then raise exception 'Venta no encontrada'; end if;
  if v.estado = 'anulada' then raise exception 'La venta ya estaba anulada'; end if;

  perform set_config('nexo.tipo', 'anulacion', true);
  perform set_config('nexo.venta', p_venta::text, true);
  perform set_config('nexo.nota', coalesce(nullif(trim(p_motivo), ''), 'Venta anulada'), true);

  for it in select producto_id, cantidad from public.venta_items where venta_id = p_venta and producto_id is not null loop
    update public.productos set stock = stock + it.cantidad where id = it.producto_id and negocio_id = v_neg;
  end loop;

  update public.ventas set estado = 'anulada', anulada_en = now(), anulada_por = auth.uid(), motivo_anulacion = nullif(trim(p_motivo), '')
   where id = p_venta;
  perform public.log_aud(v_neg, 'venta_anulada', jsonb_build_object('venta', p_venta, 'motivo', p_motivo));
end $$;

-- El historial toma el negocio del producto
create or replace function public.log_movimiento_producto()
returns trigger language plpgsql security definer set search_path = public as $$
declare
  v_tipo  text := coalesce(nullif(current_setting('nexo.tipo', true), ''), 'ajuste');
  v_nota  text := nullif(current_setting('nexo.nota', true), '');
  v_venta uuid := nullif(current_setting('nexo.venta', true), '')::uuid;
begin
  if tg_op = 'INSERT' then
    insert into public.movimientos_inventario (negocio_id, producto_id, producto_nombre, tipo, cantidad, stock_anterior, stock_nuevo, precio_nuevo, nota)
    values (new.negocio_id, new.id, new.nombre, 'creacion', new.stock, 0, new.stock, new.precio, 'Producto creado');
    return new;
  end if;
  if new.stock is distinct from old.stock then
    insert into public.movimientos_inventario (negocio_id, producto_id, producto_nombre, tipo, cantidad, stock_anterior, stock_nuevo, nota, venta_id)
    values (new.negocio_id, new.id, new.nombre, v_tipo, new.stock - old.stock, old.stock, new.stock, v_nota, v_venta);
  end if;
  if new.precio is distinct from old.precio then
    insert into public.movimientos_inventario (negocio_id, producto_id, producto_nombre, tipo, precio_anterior, precio_nuevo)
    values (new.negocio_id, new.id, new.nombre, 'precio', old.precio, new.precio);
  end if;
  return new;
end $$;

-- 8) FUNCIONES DE LA PLATAFORMA (solo superadmin con 2FA) ---------------------
create or replace function public.admin_resumen_plataforma() returns jsonb
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.es_superadmin() then raise exception 'Solo el administrador de la plataforma'; end if;
  return jsonb_build_object(
    'negocios',    (select count(*) from public.negocios),
    'pendientes',  (select count(*) from public.negocios where estado = 'pendiente'),
    'aprobados',   (select count(*) from public.negocios where estado = 'aprobado'),
    'suspendidos', (select count(*) from public.negocios where estado in ('suspendido','rechazado')),
    'usuarios',    (select count(*) from public.perfiles),
    'ventas_hoy',  (select count(*) from public.ventas where estado = 'completada'
                    and (creado_en at time zone 'America/Lima')::date = (now() at time zone 'America/Lima')::date),
    'por_rubro',   (select coalesce(jsonb_agg(jsonb_build_object('rubro', rubro, 'n', n) order by n desc), '[]'::jsonb)
                    from (select rubro, count(*) n from public.negocios where estado = 'aprobado' group by rubro) x));
end $$;

create or replace function public.admin_listar_negocios() returns jsonb
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.es_superadmin() then raise exception 'Solo el administrador de la plataforma'; end if;
  return (select coalesce(jsonb_agg(to_jsonb(x) order by x.orden, x.creado_en desc), '[]'::jsonb) from (
    select n.id, n.nombre, n.rubro, n.estado, n.codigo, n.creado_en, n.nota_revision,
           case n.estado when 'pendiente' then 0 else 1 end as orden,
           (select coalesce(nullif(p.nombre, ''), p.email) from public.perfiles p where p.id = n.creado_por) as duenio,
           (select p.email from public.perfiles p where p.id = n.creado_por) as email,
           (select count(*) from public.perfiles p where p.negocio_id = n.id and p.activo) as usuarios,
           (select count(*) from public.ventas v where v.negocio_id = n.id and v.estado = 'completada') as ventas,
           (select max(v.creado_en) from public.ventas v where v.negocio_id = n.id) as ultima_venta
      from public.negocios n) x);
end $$;

create or replace function public.admin_set_estado_negocio(p_id uuid, p_estado text, p_nota text default null) returns void
language plpgsql security definer set search_path = public as $$
begin
  if not public.es_superadmin() then raise exception 'Solo el administrador de la plataforma'; end if;
  if p_estado not in ('pendiente','aprobado','rechazado','suspendido') then raise exception 'Estado no válido'; end if;
  update public.negocios set estado = p_estado, revisado_en = now(), nota_revision = nullif(trim(p_nota), '') where id = p_id;
  if not found then raise exception 'Negocio no encontrado'; end if;
  perform public.log_aud(p_id, 'negocio_' || p_estado, jsonb_build_object('nota', p_nota));
end $$;

create or replace function public.admin_listar_usuarios() returns jsonb
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.es_superadmin() then raise exception 'Solo el administrador de la plataforma'; end if;
  return (select coalesce(jsonb_agg(to_jsonb(x) order by x.creado_en desc), '[]'::jsonb) from (
    select p.id, p.nombre, p.email, p.rol, p.activo, p.pendiente, p.es_superadmin, p.creado_en,
           n.nombre as negocio, n.rubro
      from public.perfiles p left join public.negocios n on n.id = p.negocio_id) x);
end $$;

create or replace function public.admin_set_usuario_activo(p_id uuid, p_activo boolean) returns void
language plpgsql security definer set search_path = public as $$
begin
  if not public.es_superadmin() then raise exception 'Solo el administrador de la plataforma'; end if;
  if p_id = auth.uid() then raise exception 'No puedes desactivarte a ti mismo'; end if;
  update public.perfiles set activo = p_activo, pendiente = false where id = p_id and not es_superadmin;
  if not found then raise exception 'Usuario no encontrado'; end if;
  perform public.log_aud(null, case when p_activo then 'usuario_activado' else 'usuario_desactivado' end, jsonb_build_object('usuario', p_id));
end $$;

create or replace function public.publicar_version(p_code int, p_name text, p_url text, p_notas text, p_obligatoria boolean, p_avisar boolean)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not public.es_superadmin() then raise exception 'Solo el administrador de la plataforma'; end if;
  if p_code is null or p_code < 1 or char_length(trim(coalesce(p_name, ''))) < 1 then raise exception 'Versión no válida'; end if;
  if p_url is not null and p_url <> '' and p_url !~* '^https://' then raise exception 'El enlace del APK debe empezar con https://'; end if;
  update public.app_config set version_code = p_code, version_name = trim(p_name), apk_url = nullif(trim(p_url), ''),
         notas = nullif(trim(p_notas), ''), obligatoria = coalesce(p_obligatoria, false), actualizado_en = now() where id = 1;
  if coalesce(p_avisar, false) then
    insert into public.anuncios (titulo, mensaje, tipo)
    values ('Nueva versión ' || trim(p_name), coalesce(nullif(trim(p_notas), ''), 'Ya está disponible una actualización de NEXO.'), 'actualizacion');
  end if;
  perform public.log_aud(null, 'version_publicada', jsonb_build_object('codigo', p_code, 'nombre', p_name));
end $$;

-- 9) PERMISOS DE EJECUCIÓN ---------------------------------------------------
revoke all on function
  public.aal2(), public.mi_negocio_raw(), public.mi_negocio(), public.es_admin(), public.es_superadmin(),
  public.mi_estado(), public.crear_negocio(text, text), public.unirse_negocio(text), public.gestionar_miembro(uuid, text),
  public.regenerar_codigo(), public.actualizar_negocio(text, text), public.abrir_caja(numeric, text), public.resumen_caja(),
  public.cerrar_caja(numeric, text), public.registrar_venta(jsonb, text, text), public.reponer_stock(uuid, int, text),
  public.anular_venta(uuid, text), public.log_aud(uuid, text, jsonb),
  public.admin_resumen_plataforma(), public.admin_listar_negocios(), public.admin_set_estado_negocio(uuid, text, text),
  public.admin_listar_usuarios(), public.admin_set_usuario_activo(uuid, boolean),
  public.publicar_version(int, text, text, text, boolean, boolean)
  from public, anon;

grant execute on function
  public.aal2(), public.mi_negocio_raw(), public.mi_negocio(), public.es_admin(), public.es_superadmin(),
  public.mi_estado(), public.crear_negocio(text, text), public.unirse_negocio(text), public.gestionar_miembro(uuid, text),
  public.regenerar_codigo(), public.actualizar_negocio(text, text), public.abrir_caja(numeric, text), public.resumen_caja(),
  public.cerrar_caja(numeric, text), public.registrar_venta(jsonb, text, text), public.reponer_stock(uuid, int, text),
  public.anular_venta(uuid, text),
  public.admin_resumen_plataforma(), public.admin_listar_negocios(), public.admin_set_estado_negocio(uuid, text, text),
  public.admin_listar_usuarios(), public.admin_set_usuario_activo(uuid, boolean),
  public.publicar_version(int, text, text, text, boolean, boolean)
  to authenticated;
