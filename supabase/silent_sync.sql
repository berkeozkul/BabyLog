-- Sessiz push ile anlık eşitleme. live_push.sql'den SONRA SQL Editor'da bir kez çalıştırılır.
-- Tekrar çalıştırmak güvenlidir. Telefonların normal APNs adresi ("device") da kaydedilebilir.
alter table public.push_tokens drop constraint if exists push_tokens_kind_check;
alter table public.push_tokens add constraint push_tokens_kind_check check (kind in ('start', 'activity', 'device'));

create or replace function public.register_push_token(device_id text, push_token text, token_kind text)
returns void language plpgsql security definer set search_path = public as $$
declare fam uuid := _my_family();
begin
  if fam is null then raise exception 'not_member'; end if;
  if token_kind not in ('start', 'activity', 'device') then raise exception 'invalid kind'; end if;
  insert into push_tokens(device_id, kind, token, user_id, family_id)
    values (register_push_token.device_id, token_kind, push_token, auth.uid(), fam)
    on conflict (device_id, kind) do update
      set token = excluded.token, user_id = excluded.user_id, family_id = excluded.family_id, updated_at = now();
end; $$;

revoke all on function public.register_push_token(text, text, text) from public;
grant execute on function public.register_push_token(text, text, text) to authenticated;
