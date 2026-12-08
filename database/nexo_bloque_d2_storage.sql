-- NEXO · Bloque D2: almacenamiento del APK (ejecutar DESPUÉS de nexo_bloque_d.sql)
-- 9) STORAGE para el APK (público para descargar; solo el superadmin sube) ------
insert into storage.buckets (id, name, public, file_size_limit)
values ('apk', 'apk', true, 52428800)
on conflict (id) do update set public = true, file_size_limit = 52428800;

drop policy if exists apk_insert on storage.objects;
drop policy if exists apk_update on storage.objects;
drop policy if exists apk_delete on storage.objects;
create policy apk_insert on storage.objects for insert to authenticated with check (bucket_id = 'apk' and public.es_superadmin());
create policy apk_update on storage.objects for update to authenticated using (bucket_id = 'apk' and public.es_superadmin()) with check (bucket_id = 'apk' and public.es_superadmin());
create policy apk_delete on storage.objects for delete to authenticated using (bucket_id = 'apk' and public.es_superadmin());

