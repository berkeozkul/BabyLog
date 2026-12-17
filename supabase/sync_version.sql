-- Eşitleme önce yalnızca sürüm numarasını sorar; tüm aile verisi sadece değiştiğinde indirilir.
-- (Önceden her ~4 sn'de tüm durum indiriliyordu ve ücretsiz kotadaki veri çıkışını aşıyordu.)
create or replace function public.get_family_version()
returns bigint
language sql security definer set search_path = public
as $$
  select f.version from families f join family_members m on m.family_id = f.id
  where m.user_id = auth.uid() limit 1;
$$;
revoke all on function public.get_family_version() from public;
grant execute on function public.get_family_version() to authenticated;
