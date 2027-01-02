-- Lets people delete their own account. The delete-account function carries it out: it deletes
-- the account here in one transaction and then the stored files that went with it.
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

-- Deletes the account and everything that is only the person's, and answers which stored files go
-- with it: `[{"bucket_id": …, "path": …}]`. Not undoable. One JSON value, because the REST API cuts
-- long lists of rows off. An account with thousands of pins may take longer than the API's usual
-- few seconds.
create function public.delete_account(p_user_id uuid)
returns jsonb
language plpgsql
security definer
set search_path = ''
set statement_timeout = '60s'
as $$
declare
  v_email text;
  v_map_ids text[];
  v_files jsonb;
begin
  select u.email into v_email from auth.users u where u.id = p_user_id;
  if not found then
    raise exception 'No such account';
  end if;

  select coalesce(array_agg(m.id::text), '{}') into v_map_ids
  from public.maps m
  where m.created_by_user_id = p_user_id;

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

  -- Files in the folders of the person and their maps, and anything else they uploaded, as far as
  -- nothing uses them now. That leaves out their photos on someone else's map, and includes files
  -- that pins deleted earlier left behind.
  select coalesce(jsonb_agg(jsonb_build_object('bucket_id', o.bucket_id, 'path', o.name)), '[]'::jsonb)
  into v_files
  from storage.objects o
  where (
      (o.bucket_id = 'avatars' and split_part(o.name, '/', 1) = p_user_id::text)
      or (
        o.bucket_id in ('pin-photos', 'map-covers')
        and split_part(o.name, '/', 1) = any (v_map_ids)
      )
      or (
        o.bucket_id in ('avatars', 'pin-photos', 'map-covers')
        and o.owner_id = p_user_id::text
      )
    )
    and not exists (
      select 1 from private.used_files f
      where f.bucket_id = o.bucket_id and f.path = o.name
    );

  return v_files;
end;
$$;

revoke all on function public.delete_account(uuid) from public, anon, authenticated;
grant execute on function public.delete_account(uuid) to service_role;

-- The page that explains it, so that no profile takes its address.
insert into private.reserved_profile_names (name, kind) values ('delete-account', 'page');
