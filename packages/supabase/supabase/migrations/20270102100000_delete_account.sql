-- Lets people delete their own account. The delete-account function carries it out: it lists the
-- account's stored files, deletes the account here in one transaction and then deletes the files.
--
-- What goes: the profile, every map the person owns with all its content (also when it is shared),
-- their comments and reactions anywhere, follows, notifications, API keys, plugin accounts and the
-- sign-in itself. What stays: pins and photos they added to someone else's map, without their name.

-- What the account's screens show before the person confirms.
create function public.account_deletion_summary()
returns jsonb
language sql
stable
security definer
set search_path = ''
as $$
  with me as (select (select auth.uid()) as id),
  owned as (
    select m.id, m.name, m.icon_emoji, m.visibility, m.created_at
    from public.maps m, me
    where m.created_by_user_id = me.id
  )
  select jsonb_build_object(
    'maps', coalesce((
      select jsonb_agg(
        jsonb_build_object(
          'name', o.name,
          'emoji', o.icon_emoji,
          'visibility', o.visibility,
          'pins', (select count(*) from public.pins p where p.map_id = o.id),
          'photos', (select count(*) from public.photos ph where ph.map_id = o.id),
          'members', (
            select count(*) from public.map_members mm, me
            where mm.map_id = o.id and mm.user_id <> me.id
          )
        )
        order by o.created_at
      )
      from owned o
    ), '[]'::jsonb),
    'joined_maps', (
      select count(*) from public.map_members mm, me
      where mm.user_id = me.id and mm.map_id not in (select id from owned)
    ),
    'pins_elsewhere', (
      select count(*) from public.pins p, me
      where p.created_by_user_id = me.id and p.map_id not in (select id from owned)
    ),
    'comments', (
      select count(*) from public.pin_comments c, me
      where c.author_user_id = me.id and c.map_id not in (select id from owned)
    )
  )
  from me
  where me.id is not null;
$$;

revoke all on function public.account_deletion_summary() from public, anon;
grant execute on function public.account_deletion_summary() to authenticated;

-- The stored files that go with the account: its profile photo, and the covers and pin photos of
-- the maps it owns. Files on someone else's map stay with that map.
create function public.account_files(p_user_id uuid)
returns table (bucket_id text, path text)
language sql
stable
security definer
set search_path = ''
as $$
  select f.bucket_id, f.path
  from (
    select 'avatars' as bucket_id, substring(pr.avatar_url from '/avatars/([^?]+)') as path
    from public.profiles pr
    where pr.id = p_user_id
    union
    select 'map-covers', substring(m.cover_url from '/map-covers/([^?]+)')
    from public.maps m
    where m.created_by_user_id = p_user_id
    union
    select 'pin-photos', ph.storage_path
    from public.photos ph
    join public.maps m on m.id = ph.map_id
    where m.created_by_user_id = p_user_id
  ) f
  where f.path is not null;
$$;

revoke all on function public.account_files(uuid) from public, anon, authenticated;
grant execute on function public.account_files(uuid) to service_role;

-- Deletes the account and everything that is only the person's. Not undoable.
create function public.delete_account(p_user_id uuid)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_email text;
begin
  select u.email into v_email from auth.users u where u.id = p_user_id;
  if not found then
    raise exception 'No such account';
  end if;

  -- Comments keep the writer's name, so they go; deleting the account alone would only unlink them.
  delete from public.pin_comments where author_user_id = p_user_id;

  -- Invitations sent to this address, and notifications to others that point to this person.
  delete from public.map_invitations where lower(invitee_email) = lower(v_email);
  delete from public.notifications
  where user_id <> p_user_id and payload::text like '%' || p_user_id::text || '%';

  -- The maps first: an account that still owns a map cannot be deleted. Everything on a map goes
  -- with it.
  delete from public.maps where created_by_user_id = p_user_id;

  -- The rest (profile, memberships, follows, reactions, keys, plugin accounts, sessions, passkeys)
  -- goes with the sign-in.
  delete from auth.users where id = p_user_id;
end;
$$;

revoke all on function public.delete_account(uuid) from public, anon, authenticated;
grant execute on function public.delete_account(uuid) to service_role;
