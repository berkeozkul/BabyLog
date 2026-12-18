-- v4: (1) Tam erişim dışındaki üyeler kayıt silemez (sunucuda zorunlu).
--     (2) Anı/ilk'lere kalp ve yorum: salt okunur üyeler dahil herkes bırakabilir.

create or replace function public.update_family_state(new_state text, expected_version bigint)
returns bigint language plpgsql security definer set search_path = public as $$
declare family uuid; p text; next_version bigint; old_state jsonb; ns jsonb := new_state::jsonb; k text;
begin
  select family_id, perms into family, p from family_members where user_id = auth.uid() limit 1;
  if family is null then raise exception 'not_member'; end if;
  if p = 'read' then raise exception 'read_only'; end if;
  if p <> 'full' and (select role from family_members where user_id = auth.uid() limit 1) <> 'Yönetici' then
    select state into old_state from families where id = family;
    foreach k in array array['events', 'milestones', 'growth'] loop
      if exists (
        select 1 from jsonb_array_elements(coalesce(old_state->k, '[]'::jsonb)) o
        where not exists (select 1 from jsonb_array_elements(coalesce(ns->k, '[]'::jsonb)) n where n->>'id' = o->>'id')
      ) then raise exception 'delete_not_allowed'; end if;
    end loop;
  end if;
  update families set state = ns, version = version + 1, updated_at = now()
  where id = family and version = expected_version returning version into next_version;
  if next_version is null then raise exception 'sync conflict'; end if;
  return next_version;
end; $$;

create table if not exists public.memory_reactions (
  id bigserial primary key,
  family_id uuid not null references public.families(id) on delete cascade,
  milestone_id bigint not null,
  user_id uuid not null default auth.uid(),
  kind text not null check (kind in ('heart', 'comment')),
  body text,
  created_at timestamptz not null default now()
);
alter table public.memory_reactions enable row level security;
-- Doğrudan erişim yok; yalnızca aşağıdaki fonksiyonlar.

create or replace function public.add_reaction(milestone bigint, kind text, body text default null)
returns void language plpgsql security definer set search_path = public as $$
declare fam uuid;
begin
  select family_id into fam from family_members where user_id = auth.uid() limit 1;
  if fam is null then raise exception 'not_member'; end if;
  if kind = 'heart' then
    -- Kalp aç/kapat
    if exists (select 1 from memory_reactions r where r.family_id = fam and r.milestone_id = milestone and r.user_id = auth.uid() and r.kind = 'heart') then
      delete from memory_reactions r where r.family_id = fam and r.milestone_id = milestone and r.user_id = auth.uid() and r.kind = 'heart';
      return;
    end if;
  elsif coalesce(length(trim(body)), 0) = 0 or length(body) > 500 then raise exception 'invalid comment';
  end if;
  insert into memory_reactions(family_id, milestone_id, kind, body) values (fam, milestone, kind, nullif(trim(body), ''));
end; $$;

create or replace function public.get_reactions()
returns jsonb language sql security definer set search_path = public as $$
  select coalesce(jsonb_agg(jsonb_build_object(
    'milestone', r.milestone_id, 'kind', r.kind, 'body', r.body, 'at', r.created_at,
    'name', coalesce(nullif(m.display_name, ''), m.relation, ''), 'me', r.user_id = auth.uid()
  ) order by r.created_at), '[]'::jsonb)
  from memory_reactions r
  join family_members me on me.user_id = auth.uid() and me.family_id = r.family_id
  left join family_members m on m.user_id = r.user_id and m.family_id = r.family_id;
$$;

revoke all on function public.add_reaction(bigint, text, text) from public;
revoke all on function public.get_reactions() from public;
grant execute on function public.add_reaction(bigint, text, text) to authenticated;
grant execute on function public.get_reactions() to authenticated;
grant execute on function public.update_family_state(text, bigint) to authenticated;
