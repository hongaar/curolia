-- Unlisted profiles: anyone with the link can view and follow them, like a
-- public profile, but they are not listed in search or What's new, and crawlers
-- are asked to stay away.
--
-- "profiles_select_public" deliberately does not include them: a readable row
-- could be listed through the REST API by anyone. The profile page reads them by
-- slug through get_unlisted_profile instead. For the same reason
-- is_profile_publicly_readable stays false, which also keeps the bio off the
-- owner's public map pages (those can be indexed).

comment on column public.profiles.visibility is
  'public: listed and indexable; unlisted: anyone with the link can view and follow, not listed, crawlers discouraged; restricted: signed-in users see a minimal card and can request to follow, only approved followers see maps, crawlers discouraged; private: only the owner.';

create function public.get_unlisted_profile(p_slug text)
returns table (
  id uuid,
  slug text,
  display_name text,
  bio text,
  avatar_url text,
  gravatar_hash text,
  visibility public.profile_visibility
)
language sql
stable
security definer
set search_path = public
as $$
  select
    p.id,
    p.slug,
    p.display_name,
    p.bio,
    p.avatar_url,
    p.gravatar_hash,
    p.visibility
  from public.profiles p
  where p.slug = lower(trim(p_slug))
    and p.visibility = 'unlisted';
$$;

revoke all on function public.get_unlisted_profile(text) from public;
grant execute on function public.get_unlisted_profile(text) to anon, authenticated;

create or replace function public.can_view_profile_follow_lists(p_profile_id uuid)
returns boolean
language sql
stable
security definer
set search_path = public
as $$
  select
    public.is_profile_publicly_readable(p_profile_id)
    or p_profile_id = (select auth.uid())
    or exists (
      select 1
      from public.profiles p
      where p.id = p_profile_id
        and p.visibility = 'unlisted'
    );
$$;

create or replace function public.is_profile_followable(p_profile_id uuid)
returns boolean
language sql
stable
security definer
set search_path = public
as $$
  select exists (
    select 1
    from public.profiles p
    where p.id = p_profile_id
      and p.visibility in ('public', 'unlisted', 'restricted')
  );
$$;

create or replace function public.set_profile_visibility(p_visibility public.profile_visibility)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
  v_uid uuid := (select auth.uid());
begin
  if v_uid is null then
    raise exception 'Not authenticated';
  end if;

  update public.profiles
  set visibility = p_visibility,
      updated_at = now()
  where id = v_uid;

  -- Leaving restricted: pending requests become approved follows.
  if p_visibility in ('public', 'unlisted') then
    update public.profile_follows
    set status = 'approved'
    where following_id = v_uid and status = 'pending';
  end if;
end;
$$;

create or replace function public.list_profile_map_ids(p_profile_id uuid)
returns setof uuid
language sql
stable
security definer
set search_path = public
as $$
  select m.id
  from public.maps m
  inner join public.profiles pr on pr.id = m.created_by_user_id
  where m.created_by_user_id = p_profile_id
    and (
      -- Public maps on a public or unlisted profile, or for approved followers.
      (
        m.visibility = 'public'
        and (pr.visibility in ('public', 'unlisted') or public.is_approved_follower(pr.id))
      )
      -- Unlisted opt-in maps for approved followers.
      or (
        m.visibility = 'unlisted'
        and m.show_on_profile
        and pr.visibility <> 'private'
        and public.is_approved_follower(pr.id)
      )
      -- Maps the viewer is a member of.
      or exists (
        select 1 from public.map_members mm
        where mm.map_id = m.id and mm.user_id = (select auth.uid())
      )
    );
$$;

-- Followed feed: followers of an unlisted profile already have its link.
create or replace function public.list_followed_recent_public_maps(p_limit integer default 12)
returns table (
  map_id uuid,
  name text,
  slug text,
  description text,
  cover_url text,
  icon_emoji text,
  updated_at timestamptz,
  visited_at timestamptz,
  owner_profile_slug text,
  owner_display_name text,
  owner_avatar_url text,
  owner_gravatar_hash text,
  pin_count bigint
)
language sql
stable
security definer
set search_path = public
as $$
  select
    m.id,
    m.name,
    m.slug,
    m.description,
    m.cover_url,
    m.icon_emoji,
    m.updated_at,
    null::timestamptz,
    pr.slug,
    pr.display_name,
    pr.avatar_url,
    pr.gravatar_hash,
    public.home_map_pin_count(m.id)
  from public.profile_follows pf
  inner join public.maps m on m.created_by_user_id = pf.following_id
  inner join public.profiles pr on pr.id = m.created_by_user_id
  where pf.follower_id = (select auth.uid())
    and pf.status = 'approved'
    and (m.visibility = 'public' or (m.visibility = 'unlisted' and m.show_on_profile))
    and pr.visibility in ('public', 'unlisted', 'restricted')
  order by m.updated_at desc
  limit greatest(p_limit, 0);
$$;
