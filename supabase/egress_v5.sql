-- v5: Veri çıkışını (egress) düşürür. sync_version.sql ve roles_v4.sql'den SONRA çalıştırın.
-- (1) Fotoğraflar aile durumunun içinde değil, ayrı tabloda durur; her telefon bir fotoğrafı yalnızca bir kez indirir.
-- (2) Her değişiklik küçük bir yama olarak saklanır; diğer telefon tüm durumu değil yalnızca yamaları indirir.

create table if not exists public.family_blobs (
  family_id uuid not null references public.families(id) on delete cascade,
  hash text not null,
  data text not null,
  created_at timestamptz not null default now(),
  primary key (family_id, hash)
);
alter table public.family_blobs enable row level security; -- yalnızca aşağıdaki fonksiyonlarla erişilir

create table if not exists public.family_patches (
  family_id uuid not null references public.families(id) on delete cascade,
  version bigint not null,
  patch jsonb not null,
  created_at timestamptz not null default now(),
  primary key (family_id, version)
);
alter table public.family_patches enable row level security;

create or replace function public.put_blob(hash text, data text)
returns void language plpgsql security definer set search_path = public as $$
declare fam uuid; p text;
begin
  select family_id, perms into fam, p from family_members where user_id = auth.uid() limit 1;
  if fam is null then raise exception 'not_member'; end if;
  if p = 'read' then raise exception 'read_only'; end if;
  if length(data) > 2000000 then raise exception 'too_large'; end if;
  insert into family_blobs(family_id, hash, data) values (fam, put_blob.hash, put_blob.data)
  on conflict do nothing; -- sütun adı yazılmaz: 'hash' parametreyle çakışıp hata verir
end; $$;

-- İstenen fotoğraflar: { "hash": "base64", ... }
create or replace function public.get_blobs(hashes text[])
returns jsonb language sql security definer set search_path = public as $$
  select coalesce(jsonb_object_agg(b.hash, b.data), '{}'::jsonb)
  from family_blobs b join family_members m on m.family_id = b.family_id
  where m.user_id = auth.uid() and b.hash = any(hashes);
$$;

-- Tam durumu yazar (yükleme ücretsizdir) ve diğer telefonlar için yamayı saklar.
create or replace function public.update_family_state_v5(new_state text, expected_version bigint, patch text default null)
returns bigint language plpgsql security definer set search_path = public as $$
declare fam uuid; v bigint;
begin
  v := update_family_state(new_state, expected_version);
  select family_id into fam from family_members where user_id = auth.uid() limit 1;
  if patch is not null then
    insert into family_patches(family_id, version, patch) values (fam, v, patch::jsonb)
    on conflict (family_id, version) do update set patch = excluded.patch;
  end if;
  delete from family_patches where family_id = fam and version < v - 300;
  return v;
end; $$;

-- [since]'ten sonraki tüm yamalar kesintisizse { version, patches: [...] }, değilse null (istemci tam durumu çeker).
create or replace function public.get_family_patches(since bigint)
returns jsonb language plpgsql security definer set search_path = public as $$
declare fam uuid; cur bigint; n bigint; arr jsonb;
begin
  select f.id, f.version into fam, cur from families f join family_members m on m.family_id = f.id
  where m.user_id = auth.uid() limit 1;
  if fam is null or cur <= since or cur - since > 300 then return null; end if;
  select count(*), coalesce(jsonb_agg(p.patch order by p.version), '[]'::jsonb) into n, arr
  from family_patches p where p.family_id = fam and p.version > since and p.version <= cur;
  if n <> cur - since then return null; end if;
  return jsonb_build_object('version', cur, 'patches', arr);
end; $$;

revoke all on function public.put_blob(text, text) from public;
revoke all on function public.get_blobs(text[]) from public;
revoke all on function public.update_family_state_v5(text, bigint, text) from public;
revoke all on function public.get_family_patches(bigint) from public;
grant execute on function public.put_blob(text, text) to authenticated;
grant execute on function public.get_blobs(text[]) to authenticated;
grant execute on function public.update_family_state_v5(text, bigint, text) to authenticated;
grant execute on function public.get_family_patches(bigint) to authenticated;
