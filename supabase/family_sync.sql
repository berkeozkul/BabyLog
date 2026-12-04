-- Supabase SQL Editor'da bir kez çalıştırılır.
-- Anonim giriş: Authentication > Providers > Anonymous Sign-Ins açık olmalıdır.

create table if not exists public.families (
  id uuid primary key default gen_random_uuid(),
  invite_code text unique not null,
  state jsonb not null default '{}'::jsonb,
  version bigint not null default 0,
  updated_at timestamptz not null default now()
);

create table if not exists public.family_members (
  family_id uuid not null references public.families(id) on delete cascade,
  user_id uuid not null,
  primary key (family_id, user_id)
);

alter table public.families enable row level security;
alter table public.family_members enable row level security;

create or replace function public.create_family()
returns text
language plpgsql security definer set search_path = public
as $$
declare new_code text; new_id uuid;
begin
  if auth.uid() is null then raise exception 'authentication required'; end if;
  loop
    new_code := upper(substr(encode(gen_random_bytes(6), 'hex'), 1, 6));
    exit when not exists (select 1 from families where invite_code = new_code);
  end loop;
  insert into families(invite_code) values (new_code) returning id into new_id;
  insert into family_members(family_id, user_id) values (new_id, auth.uid());
  return new_code;
end; $$;

create or replace function public.join_family(invite_code text)
returns text
language plpgsql security definer set search_path = public
as $$
declare found_id uuid; normalized text := upper(invite_code);
begin
  if auth.uid() is null then raise exception 'authentication required'; end if;
  select id into found_id from families where families.invite_code = normalized;
  if found_id is null then raise exception 'invalid invite code'; end if;
  insert into family_members(family_id, user_id) values (found_id, auth.uid()) on conflict do nothing;
  return normalized;
end; $$;

create or replace function public.get_family_state()
returns jsonb
language sql security definer set search_path = public
as $$
  select jsonb_build_object('state', f.state::text, 'version', f.version)
  from families f join family_members m on m.family_id = f.id
  where m.user_id = auth.uid() limit 1;
$$;

create or replace function public.update_family_state(new_state text, expected_version bigint)
returns bigint
language plpgsql security definer set search_path = public
as $$
declare family uuid; next_version bigint;
begin
  select family_id into family from family_members where user_id = auth.uid() limit 1;
  update families set state = new_state::jsonb, version = version + 1, updated_at = now()
  where id = family and version = expected_version returning version into next_version;
  if next_version is null then raise exception 'sync conflict'; end if;
  return next_version;
end; $$;

revoke all on function public.create_family() from public;
revoke all on function public.join_family(text) from public;
revoke all on function public.get_family_state() from public;
revoke all on function public.update_family_state(text, bigint) from public;
grant execute on function public.create_family() to authenticated;
grant execute on function public.join_family(text) to authenticated;
grant execute on function public.get_family_state() to authenticated;
grant execute on function public.update_family_state(text, bigint) to authenticated;
