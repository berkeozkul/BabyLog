-- Canlı etkinlik push adresleri. family_sync_v2.sql'den SONRA SQL Editor'da bir kez çalıştırılır.
-- Tekrar çalıştırmak güvenlidir.

create table if not exists public.push_tokens (
  device_id text not null,
  kind text not null check (kind in ('start', 'activity')),
  token text not null,
  user_id uuid not null,
  family_id uuid not null references public.families(id) on delete cascade,
  updated_at timestamptz not null default now(),
  primary key (device_id, kind)
);
-- Yalnızca sunucu (Edge Function, service role) okur; istemciler sadece aşağıdaki fonksiyonla yazar.
alter table public.push_tokens enable row level security;

create or replace function public.register_push_token(device_id text, push_token text, token_kind text)
returns void language plpgsql security definer set search_path = public as $$
declare fam uuid := _my_family();
begin
  if fam is null then raise exception 'not_member'; end if;
  if token_kind not in ('start', 'activity') then raise exception 'invalid kind'; end if;
  insert into push_tokens(device_id, kind, token, user_id, family_id)
    values (register_push_token.device_id, token_kind, push_token, auth.uid(), fam)
    on conflict (device_id, kind) do update
      set token = excluded.token, user_id = excluded.user_id, family_id = excluded.family_id, updated_at = now();
end; $$;

revoke all on function public.register_push_token(text, text, text) from public;
grant execute on function public.register_push_token(text, text, text) to authenticated;
