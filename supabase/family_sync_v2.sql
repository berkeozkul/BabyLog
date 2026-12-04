-- Aile kodu v2: 6 haneli sayısal, 48 saat geçerli, tek kullanımlık davet kodları,
-- üye listesi ve katılmadan önce önizleme.
-- family_sync.sql'den SONRA Supabase SQL Editor'da bir kez çalıştırılır. Tekrar çalıştırmak güvenlidir.

create extension if not exists pgcrypto;

alter table public.families add column if not exists invite_expires_at timestamptz not null default now() + interval '48 hours';
alter table public.families add column if not exists baby_names text not null default '';
alter table public.family_members add column if not exists display_name text not null default '';
alter table public.family_members add column if not exists role text not null default 'Ebeveyn';
alter table public.family_members add column if not exists joined_at timestamptz not null default now();
alter table public.family_members add column if not exists last_seen timestamptz not null default now();

create table if not exists public.used_invites (
  code text primary key,
  family_id uuid not null references public.families(id) on delete cascade,
  used_at timestamptz not null default now()
);
alter table public.used_invites enable row level security;

create or replace function public._new_invite_code()
returns text language plpgsql security definer set search_path = public, extensions as $$
declare c text;
begin
  loop
    c := lpad((('x' || encode(gen_random_bytes(4), 'hex'))::bit(32)::bigint % 1000000)::text, 6, '0');
    exit when not exists (select 1 from families where invite_code = c)
          and not exists (select 1 from used_invites where code = c);
  end loop;
  return c;
end; $$;

create or replace function public._my_family()
returns uuid language sql security definer set search_path = public as $$
  select family_id from family_members where user_id = auth.uid() limit 1;
$$;

drop function if exists public.create_family();
create or replace function public.create_family(display_name text default '', baby_names text default '')
returns text language plpgsql security definer set search_path = public as $$
declare new_code text; new_id uuid;
begin
  if auth.uid() is null then raise exception 'authentication required'; end if;
  new_code := _new_invite_code();
  insert into families(invite_code, invite_expires_at, baby_names)
    values (new_code, now() + interval '48 hours', coalesce(create_family.baby_names, ''))
    returning id into new_id;
  insert into family_members(family_id, user_id, display_name, role)
    values (new_id, auth.uid(), coalesce(create_family.display_name, ''), 'Yönetici');
  return new_code;
end; $$;

-- Katılmadan önce: kimin daveti, hangi bebekler. Hata durumları: invalid / expired / used / already_member
create or replace function public.preview_invite(invite_code text)
returns jsonb language plpgsql security definer set search_path = public as $$
declare f families%rowtype; inviter text;
begin
  if auth.uid() is null then raise exception 'authentication required'; end if;
  if exists (select 1 from used_invites u where u.code = preview_invite.invite_code) then raise exception 'used'; end if;
  select * into f from families where families.invite_code = preview_invite.invite_code;
  if f.id is null then raise exception 'invalid'; end if;
  if f.invite_expires_at < now() then raise exception 'expired'; end if;
  if exists (select 1 from family_members m where m.family_id = f.id and m.user_id = auth.uid()) then raise exception 'already_member'; end if;
  select m.display_name into inviter from family_members m where m.family_id = f.id order by m.joined_at limit 1;
  return jsonb_build_object('inviter', coalesce(inviter, ''), 'babies', f.baby_names);
end; $$;

drop function if exists public.join_family(text);
create or replace function public.join_family(invite_code text, display_name text default '')
returns text language plpgsql security definer set search_path = public as $$
declare f families%rowtype;
begin
  perform preview_invite(join_family.invite_code);
  select * into f from families where families.invite_code = join_family.invite_code for update;
  insert into family_members(family_id, user_id, display_name, role)
    values (f.id, auth.uid(), coalesce(join_family.display_name, ''), 'Ebeveyn')
    on conflict do nothing;
  insert into used_invites(code, family_id) values (f.invite_code, f.id);
  update families set invite_code = _new_invite_code(), invite_expires_at = now() + interval '48 hours' where id = f.id;
  return join_family.invite_code;
end; $$;

create or replace function public.new_invite_code()
returns text language plpgsql security definer set search_path = public as $$
declare fam uuid := _my_family(); c text;
begin
  if fam is null then raise exception 'not_member'; end if;
  insert into used_invites(code, family_id) select invite_code, id from families where id = fam on conflict do nothing;
  c := _new_invite_code();
  update families set invite_code = c, invite_expires_at = now() + interval '48 hours' where id = fam;
  return c;
end; $$;

create or replace function public.get_family_info()
returns jsonb language plpgsql security definer set search_path = public as $$
declare fam uuid := _my_family();
begin
  if fam is null then raise exception 'not_member'; end if;
  update family_members set last_seen = now() where user_id = auth.uid();
  return (
    select jsonb_build_object(
      'code', f.invite_code,
      'expires_at', f.invite_expires_at,
      'members', coalesce((
        select jsonb_agg(jsonb_build_object(
          'name', m.display_name, 'role', m.role, 'joined_at', m.joined_at,
          'online', m.last_seen > now() - interval '5 minutes', 'me', m.user_id = auth.uid()
        ) order by m.joined_at)
        from family_members m where m.family_id = f.id), '[]'::jsonb)
    ) from families f where f.id = fam
  );
end; $$;

create or replace function public.leave_family()
returns void language sql security definer set search_path = public as $$
  delete from family_members where user_id = auth.uid();
$$;

revoke all on function public._new_invite_code() from public;
revoke all on function public._my_family() from public;
revoke all on function public.create_family(text, text) from public;
revoke all on function public.preview_invite(text) from public;
revoke all on function public.join_family(text, text) from public;
revoke all on function public.new_invite_code() from public;
revoke all on function public.get_family_info() from public;
revoke all on function public.leave_family() from public;
grant execute on function public.create_family(text, text) to authenticated;
grant execute on function public.preview_invite(text) to authenticated;
grant execute on function public.join_family(text, text) to authenticated;
grant execute on function public.new_invite_code() to authenticated;
grant execute on function public.get_family_info() to authenticated;
grant execute on function public.leave_family() to authenticated;
