-- Aile kodu v3: yönetici onayı olmadan doğrudan katılım, role göre varsayılan izinler,
-- yönetici için üye düzenleme/çıkarma, katılım olayları (yöneticiye bildirim), 24 saatlik
-- tek kullanımlık kod ve cihaz başına 5 hatalı denemede 15 dakika bekleme.
-- family_sync_v2.sql ve live_push.sql'den SONRA Supabase SQL Editor'da bir kez çalıştırılır.
-- Tekrar çalıştırmak güvenlidir.

-- İzinler: full (tam erişim) · log_health (kayıt ekleme + sağlık) · log (yalnızca kayıt ekleme) · read (salt okunur)
alter table public.family_members add column if not exists relation text not null default '';
alter table public.family_members add column if not exists perms text not null default 'full';

create or replace function public._perms_for(relation text)
returns text language sql immutable as $$
  select case
    when relation in ('Anne', 'Baba') then 'full'
    when relation in ('Anneanne', 'Babaanne', 'Dede') then 'log_health'
    when relation = 'Bakıcı' then 'log'
    else 'read'
  end;
$$;

-- Hatalı kod denemeleri (cihaz kimliği ve oturum başına)
create table if not exists public.join_attempts (
  id bigserial primary key,
  device_id text not null default '',
  user_id uuid,
  at timestamptz not null default now()
);
create index if not exists join_attempts_device_at on public.join_attempts(device_id, at);
create index if not exists join_attempts_user_at on public.join_attempts(user_id, at);
alter table public.join_attempts enable row level security;

-- Yöneticiye gösterilecek "X aileye katıldı" olayları
create table if not exists public.member_events (
  id bigserial primary key,
  family_id uuid not null references public.families(id) on delete cascade,
  text text not null,
  at timestamptz not null default now(),
  seen_by uuid[] not null default '{}'
);
alter table public.member_events enable row level security;

create or replace function public._is_admin()
returns boolean language sql security definer set search_path = public as $$
  select exists (select 1 from family_members where user_id = auth.uid() and role = 'Yönetici');
$$;

-- Kodlar 24 saat geçerli
create or replace function public.create_family(display_name text default '', baby_names text default '')
returns text language plpgsql security definer set search_path = public as $$
declare new_code text; new_id uuid;
begin
  if auth.uid() is null then raise exception 'authentication required'; end if;
  new_code := _new_invite_code();
  insert into families(invite_code, invite_expires_at, baby_names)
    values (new_code, now() + interval '24 hours', coalesce(create_family.baby_names, ''))
    returning id into new_id;
  insert into family_members(family_id, user_id, display_name, role, relation, perms)
    values (new_id, auth.uid(), coalesce(create_family.display_name, ''), 'Yönetici', '', 'full');
  return new_code;
end; $$;

create or replace function public.new_invite_code()
returns text language plpgsql security definer set search_path = public as $$
declare fam uuid := _my_family(); c text;
begin
  if fam is null then raise exception 'not_member'; end if;
  insert into used_invites(code, family_id) select invite_code, id from families where id = fam on conflict do nothing;
  c := _new_invite_code();
  update families set invite_code = c, invite_expires_at = now() + interval '24 hours' where id = fam;
  return c;
end; $$;

-- Kodu denetler. Hata durumunda istisna ATMAZ, {"error": ...} döndürür; böylece hatalı deneme kaydı
-- geri alınmaz. Hatalar: rate_limited · invalid · expired · used · already_member
create or replace function public.check_invite(invite_code text, device_id text default '')
returns jsonb language plpgsql security definer set search_path = public as $$
declare f families%rowtype; fails int; err text; wait_until timestamptz;
begin
  if auth.uid() is null then raise exception 'authentication required'; end if;
  select count(*), max(at) + interval '15 minutes' into fails, wait_until from join_attempts a
    where a.at > now() - interval '15 minutes'
      and ((check_invite.device_id <> '' and a.device_id = check_invite.device_id) or a.user_id = auth.uid());
  if fails >= 5 then return jsonb_build_object('error', 'rate_limited', 'retry_at', wait_until); end if;

  select * into f from families where families.invite_code = check_invite.invite_code;
  if exists (select 1 from used_invites u where u.code = check_invite.invite_code) then err := 'used';
  elsif f.id is null then err := 'invalid';
  elsif f.invite_expires_at < now() then err := 'expired';
  elsif exists (select 1 from family_members m where m.family_id = f.id and m.user_id = auth.uid()) then err := 'already_member';
  end if;
  if err is not null then
    if err <> 'already_member' then
      insert into join_attempts(device_id, user_id) values (coalesce(check_invite.device_id, ''), auth.uid());
    end if;
    return jsonb_build_object('error', err);
  end if;

  return jsonb_build_object(
    'inviter', coalesce((select m.display_name from family_members m where m.family_id = f.id and m.role = 'Yönetici' order by m.joined_at limit 1), ''),
    'babies', f.baby_names,
    'members', coalesce((select jsonb_agg(m.display_name order by m.joined_at) from family_members m where m.family_id = f.id), '[]'::jsonb)
  );
end; $$;

-- Doğrudan katılım: onay yok; izinler seçilen role göre gelir.
create or replace function public.join_family_v3(invite_code text, display_name text, relation text, device_id text default '')
returns text language plpgsql security definer set search_path = public as $$
declare f families%rowtype; chk jsonb; rel text := coalesce(join_family_v3.relation, 'Diğer');
begin
  chk := check_invite(join_family_v3.invite_code, join_family_v3.device_id);
  if chk ? 'error' then raise exception '%', chk->>'error'; end if;
  select * into f from families where families.invite_code = join_family_v3.invite_code for update;
  -- Aynı anda iki kişi denerse ikincisi burada düşer
  if exists (select 1 from used_invites u where u.code = f.invite_code) then raise exception 'used'; end if;
  insert into used_invites(code, family_id) values (f.invite_code, f.id);
  insert into family_members(family_id, user_id, display_name, role, relation, perms)
    values (f.id, auth.uid(), coalesce(join_family_v3.display_name, ''), 'Üye', rel, _perms_for(rel))
    on conflict do nothing;
  insert into member_events(family_id, text, seen_by)
    values (f.id, coalesce(nullif(join_family_v3.display_name, ''), 'Yeni üye') || ' aileye katıldı · ' || rel, array[auth.uid()]);
  update families set invite_code = _new_invite_code(), invite_expires_at = now() + interval '24 hours' where id = f.id;
  return join_family_v3.invite_code;
end; $$;

-- Üye listesi: yönetici için kimlik ve izinler de gelir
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
      'admin', _is_admin(),
      'members', coalesce((
        select jsonb_agg(jsonb_build_object(
          'id', m.user_id, 'name', m.display_name, 'role', m.role, 'relation', m.relation, 'perms', m.perms,
          'joined_at', m.joined_at,
          'online', m.last_seen > now() - interval '5 minutes', 'me', m.user_id = auth.uid()
        ) order by m.joined_at)
        from family_members m where m.family_id = f.id), '[]'::jsonb)
    ) from families f where f.id = fam
  );
end; $$;

-- Yönetici: üyenin rolünü / izinlerini değiştir
create or replace function public.update_member(member_id uuid, relation text, perms text)
returns void language plpgsql security definer set search_path = public as $$
declare fam uuid := _my_family();
begin
  if not _is_admin() then raise exception 'not_admin'; end if;
  if perms not in ('full', 'log_health', 'log', 'read') then raise exception 'invalid perms'; end if;
  update family_members m set relation = update_member.relation, perms = update_member.perms
    where m.family_id = fam and m.user_id = update_member.member_id and m.role <> 'Yönetici';
end; $$;

-- Yönetici: üyeyi aileden çıkar
create or replace function public.remove_member(member_id uuid)
returns void language plpgsql security definer set search_path = public as $$
declare fam uuid := _my_family();
begin
  if not _is_admin() then raise exception 'not_admin'; end if;
  delete from family_members m where m.family_id = fam and m.user_id = remove_member.member_id and m.role <> 'Yönetici';
  delete from push_tokens p where p.family_id = fam and p.user_id = remove_member.member_id;
end; $$;

-- Görülmemiş üye olayları (yalnız yönetici); okununca işaretlenir
create or replace function public.take_member_events()
returns jsonb language plpgsql security definer set search_path = public as $$
declare fam uuid := _my_family(); res jsonb;
begin
  if fam is null or not _is_admin() then return '[]'::jsonb; end if;
  select coalesce(jsonb_agg(e.text order by e.at), '[]'::jsonb) into res from member_events e
    where e.family_id = fam and not (auth.uid() = any(e.seen_by)) and e.at > now() - interval '7 days';
  update member_events e set seen_by = e.seen_by || auth.uid()
    where e.family_id = fam and not (auth.uid() = any(e.seen_by));
  return res;
end; $$;

-- Salt okunur üyeler aile verisini değiştiremez
create or replace function public.update_family_state(new_state text, expected_version bigint)
returns bigint language plpgsql security definer set search_path = public as $$
declare family uuid; p text; next_version bigint;
begin
  select family_id, perms into family, p from family_members where user_id = auth.uid() limit 1;
  if family is null then raise exception 'not_member'; end if;
  if p = 'read' then raise exception 'read_only'; end if;
  update families set state = new_state::jsonb, version = version + 1, updated_at = now()
  where id = family and version = expected_version returning version into next_version;
  if next_version is null then raise exception 'sync conflict'; end if;
  return next_version;
end; $$;

-- Eski onaysız-rol akışı kapatılır; v3 istemci join_family_v3 kullanır.
revoke all on function public.join_family(text, text) from authenticated;
revoke all on function public.preview_invite(text) from authenticated;

revoke all on function public._perms_for(text) from public;
revoke all on function public._is_admin() from public;
revoke all on function public.check_invite(text, text) from public;
revoke all on function public.join_family_v3(text, text, text, text) from public;
revoke all on function public.update_member(uuid, text, text) from public;
revoke all on function public.remove_member(uuid) from public;
revoke all on function public.take_member_events() from public;
grant execute on function public.check_invite(text, text) to authenticated;
grant execute on function public.join_family_v3(text, text, text, text) to authenticated;
grant execute on function public.update_member(uuid, text, text) to authenticated;
grant execute on function public.remove_member(uuid) to authenticated;
grant execute on function public.take_member_events() to authenticated;
grant execute on function public.get_family_info() to authenticated;
grant execute on function public.update_family_state(text, bigint) to authenticated;
