-- Reporting and blocking, which app stores ask of apps with content made by
-- users.
--
-- Blocking: while either of two people has blocked the other, neither sees the
-- other's profile, maps or comments when signed in, and they cannot follow or
-- invite each other. Maps they are both a member of stay visible.
--
-- Reporting: a signed-in person reports a profile, map, pin or comment. App
-- admins get a notification and act on the report: dismiss it, delete the
-- comment, hide the map or suspend the account.

-- ---------------------------------------------------------------------------
-- Blocks
-- ---------------------------------------------------------------------------

create table public.profile_blocks (
  blocker_id uuid not null references public.profiles (id) on delete cascade,
  blocked_id uuid not null references public.profiles (id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (blocker_id, blocked_id),
  constraint profile_blocks_not_self check (blocker_id <> blocked_id)
);

create index profile_blocks_blocked_id_idx on public.profile_blocks (blocked_id);

alter table public.profile_blocks enable row level security;

-- People see only the blocks they made; changes go through the functions below.
create policy "profile_blocks_select_own"
  on public.profile_blocks for select
  to authenticated
  using (blocker_id = (select auth.uid()));

-- True when the signed-in person and p_user_id have a block between them, in
-- either direction.
create function public.is_blocked_with(p_user_id uuid)
returns boolean
language sql
stable
security definer
set search_path = public
as $$
  select (select auth.uid()) is not null
    and exists (
      select 1
      from public.profile_blocks b
      where (b.blocker_id = (select auth.uid()) and b.blocked_id = p_user_id)
        or (b.blocker_id = p_user_id and b.blocked_id = (select auth.uid()))
    );
$$;

revoke all on function public.is_blocked_with(uuid) from public;
grant execute on function public.is_blocked_with(uuid) to anon, authenticated;

create function public.block_profile(p_profile_id uuid)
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

  if v_uid = p_profile_id then
    raise exception 'You cannot block yourself';
  end if;

  if not exists (select 1 from public.profiles p where p.id = p_profile_id) then
    raise exception 'Profile not found';
  end if;

  insert into public.profile_blocks (blocker_id, blocked_id)
  values (v_uid, p_profile_id)
  on conflict do nothing;

  delete from public.profile_follows pf
  where (pf.follower_id = v_uid and pf.following_id = p_profile_id)
    or (pf.follower_id = p_profile_id and pf.following_id = v_uid);

  -- Invitations between the two that are still waiting for an answer.
  update public.map_invitations mi
  set status = 'cancelled'
  from auth.users au
  where mi.status = 'pending'
    and lower(trim(au.email::text)) = lower(trim(mi.invitee_email))
    and (
      (mi.invited_by_user_id = v_uid and au.id = p_profile_id)
      or (mi.invited_by_user_id = p_profile_id and au.id = v_uid)
    );
end;
$$;

revoke all on function public.block_profile(uuid) from public;
grant execute on function public.block_profile(uuid) to authenticated;

create function public.unblock_profile(p_profile_id uuid)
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

  delete from public.profile_blocks b
  where b.blocker_id = v_uid and b.blocked_id = p_profile_id;
end;
$$;

revoke all on function public.unblock_profile(uuid) from public;
grant execute on function public.unblock_profile(uuid) to authenticated;

-- The people the signed-in person has blocked. Their profiles are hidden from
-- them, so the list cannot be read from the profiles table.
create function public.list_blocked_profiles()
returns table (
  id uuid,
  slug text,
  display_name text,
  avatar_url text,
  gravatar_hash text,
  blocked_at timestamptz
)
language sql
stable
security definer
set search_path = public
as $$
  select p.id, p.slug, p.display_name, p.avatar_url, p.gravatar_hash, b.created_at
  from public.profile_blocks b
  inner join public.profiles p on p.id = b.blocked_id
  where b.blocker_id = (select auth.uid())
  order by b.created_at desc;
$$;

revoke all on function public.list_blocked_profiles() from public;
grant execute on function public.list_blocked_profiles() to authenticated;

-- Follows and invitations between blocked people are refused, however they
-- are made.
-- Follows and invitations are also refused from a suspended account
-- (suspended_at is added below; functions look it up when they run).
create function public.profile_follows_refuse_blocked()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
  if exists (
    select 1
    from public.profile_blocks b
    where (b.blocker_id = new.follower_id and b.blocked_id = new.following_id)
      or (b.blocker_id = new.following_id and b.blocked_id = new.follower_id)
  ) or exists (
    select 1
    from public.profiles p
    where p.id = new.follower_id and p.suspended_at is not null
  ) then
    raise exception 'Profile is not followable';
  end if;
  return new;
end;
$$;

create trigger profile_follows_refuse_blocked
  before insert on public.profile_follows
  for each row execute function public.profile_follows_refuse_blocked();

create function public.map_invitations_refuse_blocked()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
  if exists (
    select 1
    from auth.users au
    inner join public.profile_blocks b
      on (b.blocker_id = au.id and b.blocked_id = new.invited_by_user_id)
      or (b.blocker_id = new.invited_by_user_id and b.blocked_id = au.id)
    where lower(trim(au.email::text)) = lower(trim(new.invitee_email))
  ) or exists (
    select 1
    from public.profiles p
    where p.id = new.invited_by_user_id and p.suspended_at is not null
  ) then
    raise exception 'This person cannot be invited';
  end if;
  return new;
end;
$$;

create trigger map_invitations_refuse_blocked
  before insert on public.map_invitations
  for each row execute function public.map_invitations_refuse_blocked();

-- ---------------------------------------------------------------------------
-- Hidden maps and suspended accounts
-- ---------------------------------------------------------------------------

alter table public.maps
  add column hidden_at timestamptz;

comment on column public.maps.hidden_at is
  'Set by an app admin after a report. A hidden map is private and cannot be shared until an admin restores it.';

alter table public.profiles
  add column suspended_at timestamptz;

comment on column public.profiles.suspended_at is
  'Set by an app admin after a report. A suspended account keeps a private profile and private maps, and cannot comment or react.';

create function public.is_suspended()
returns boolean
language sql
stable
security definer
set search_path = public
as $$
  select exists (
    select 1
    from public.profiles p
    where p.id = (select auth.uid())
      and p.suspended_at is not null
  );
$$;

revoke all on function public.is_suspended() from public;
grant execute on function public.is_suspended() to anon, authenticated;

-- Requests without a signed-in person (migrations, the service role) may
-- change these columns; among people only app admins may.
create function public.maps_guard_hidden()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
  v_by_person boolean := (select auth.uid()) is not null and not public.is_app_admin();
begin
  if v_by_person then
    if tg_op = 'INSERT' then
      new.hidden_at := null;
    elsif new.hidden_at is distinct from old.hidden_at then
      raise exception 'Only an admin can hide or restore a map';
    end if;
  end if;

  if new.visibility <> 'private' and (
    new.hidden_at is not null
    or exists (
      select 1
      from public.profiles p
      where p.id = new.created_by_user_id
        and p.suspended_at is not null
    )
  ) then
    raise exception 'This map was hidden after a report and cannot be shared. Contact us if you think this is a mistake.';
  end if;

  return new;
end;
$$;

create trigger maps_guard_hidden
  before insert or update of visibility, hidden_at, created_by_user_id on public.maps
  for each row execute function public.maps_guard_hidden();

create function public.profiles_guard_suspended()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
  if new.suspended_at is distinct from old.suspended_at
    and (select auth.uid()) is not null
    and not public.is_app_admin()
  then
    raise exception 'Only an admin can suspend an account';
  end if;

  if new.suspended_at is not null and new.visibility <> 'private' then
    raise exception 'This account was suspended after a report, so the profile stays private. Contact us if you think this is a mistake.';
  end if;

  return new;
end;
$$;

create trigger profiles_guard_suspended
  before update of visibility, suspended_at on public.profiles
  for each row execute function public.profiles_guard_suspended();

-- ---------------------------------------------------------------------------
-- What blocked people and suspended accounts can see and do
-- ---------------------------------------------------------------------------

-- Row rules ask this for every pin and photo of a map, so the block check is
-- written out here: a call to is_blocked_with made reading 750 pins six times
-- slower.
create or replace function public.is_map_publicly_readable(p_map_id uuid)
returns boolean
language sql
stable
security definer
set search_path = public
as $$
  select exists (
    select 1
    from public.maps m
    where m.id = p_map_id
      and m.visibility in ('public', 'unlisted')
      and not exists (
        select 1
        from public.profile_blocks b
        where (b.blocker_id = (select auth.uid()) and b.blocked_id = m.created_by_user_id)
          or (b.blocker_id = m.created_by_user_id and b.blocked_id = (select auth.uid()))
      )
  );
$$;

drop policy "maps_select_public" on public.maps;
create policy "maps_select_public"
  on public.maps for select
  to anon, authenticated
  using (
    visibility in ('public', 'unlisted')
    and not public.is_blocked_with(created_by_user_id)
  );

create or replace function public.is_profile_publicly_readable(p_profile_id uuid)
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
      and (
        p.visibility = 'public'
        or (p.visibility = 'restricted' and public.is_approved_follower(p.id))
      )
      and not public.is_blocked_with(p.id)
  );
$$;

drop policy "profiles_select_public" on public.profiles;
create policy "profiles_select_public"
  on public.profiles for select
  to anon, authenticated
  using (
    (
      visibility = 'public'
      or (visibility = 'restricted' and public.is_approved_follower(id))
    )
    and not public.is_blocked_with(id)
  );

create or replace function public.get_unlisted_profile(p_slug text)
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
    and p.visibility = 'unlisted'
    and not public.is_blocked_with(p.id);
$$;

create or replace function public.get_restricted_profile_card(p_slug text)
returns table (
  id uuid,
  slug text,
  display_name text,
  avatar_url text,
  gravatar_hash text,
  follow_status public.follow_status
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
    p.avatar_url,
    p.gravatar_hash,
    (
      select pf.status
      from public.profile_follows pf
      where pf.follower_id = (select auth.uid())
        and pf.following_id = p.id
    )
  from public.profiles p
  where lower(p.slug) = lower(p_slug)
    and p.visibility = 'restricted'
    and (select auth.uid()) is not null
    and not public.is_blocked_with(p.id);
$$;

create or replace function public.list_discover_recent_public_maps(p_limit integer default 12)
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
  from public.maps m
  inner join public.profiles pr on pr.id = m.created_by_user_id
  where m.visibility = 'public'
    and pr.visibility in ('public', 'restricted')
    and m.created_by_user_id <> (select auth.uid())
    and not public.is_blocked_with(m.created_by_user_id)
    and not exists (
      select 1
      from public.profile_follows pf
      where pf.follower_id = (select auth.uid())
        and pf.following_id = m.created_by_user_id
        and pf.status = 'approved'
    )
  order by m.updated_at desc
  limit greatest(p_limit, 0);
$$;

-- Comments and reactions of a blocked person are hidden wherever they are,
-- also on a map both can open. Suspended accounts cannot add any.
create policy "pin_comments_hide_blocked"
  on public.pin_comments as restrictive for select
  to anon, authenticated
  using (author_user_id is null or not public.is_blocked_with(author_user_id));

create policy "pin_reactions_hide_blocked"
  on public.pin_reactions as restrictive for select
  to anon, authenticated
  using (user_id is null or not public.is_blocked_with(user_id));

create policy "pin_comments_refuse_suspended"
  on public.pin_comments as restrictive for insert
  to anon, authenticated
  with check (not public.is_suspended());

create policy "pin_reactions_refuse_suspended"
  on public.pin_reactions as restrictive for insert
  to anon, authenticated
  with check (not public.is_suspended());

-- ---------------------------------------------------------------------------
-- Reports
-- ---------------------------------------------------------------------------

-- The page where admins read reports.
insert into private.reserved_profile_names (name, kind) values ('reports', 'page');

create type public.report_target as enum ('profile', 'map', 'pin', 'comment');

create type public.report_reason as enum (
  'spam',
  'harassment',
  'hate',
  'sexual',
  'child_safety',
  'violence',
  'illegal',
  'privacy',
  'other'
);

create type public.report_status as enum ('open', 'resolved', 'dismissed');

-- What an admin did with a report.
create type public.report_action as enum (
  'dismiss',
  'delete_comment',
  'hide_map',
  'suspend_account'
);

-- A report keeps its own copy of what was reported (snapshot) and no foreign
-- key to it, so it still says what it was about after that is changed or
-- deleted.
create table public.content_reports (
  id uuid primary key default gen_random_uuid(),
  reporter_user_id uuid references auth.users (id) on delete set null,
  target_type public.report_target not null,
  target_id uuid not null,
  target_user_id uuid,
  map_id uuid,
  reason public.report_reason not null,
  details text,
  snapshot jsonb not null default '{}'::jsonb,
  status public.report_status not null default 'open',
  action public.report_action,
  resolved_at timestamptz,
  resolved_by_user_id uuid references auth.users (id) on delete set null,
  created_at timestamptz not null default now(),
  constraint content_reports_details_length check (details is null or length(details) <= 2000)
);

create unique index content_reports_one_open_per_reporter
  on public.content_reports (reporter_user_id, target_type, target_id)
  where status = 'open';

create index content_reports_status_created_at_idx
  on public.content_reports (status, created_at desc);

create index content_reports_target_idx
  on public.content_reports (target_type, target_id);

alter table public.content_reports enable row level security;

-- Only app admins read reports. They are written by report_content and
-- changed by resolve_content_report.
create policy "content_reports_select_admin"
  on public.content_reports for select
  to authenticated
  using ((select public.is_app_admin()));

create function public.report_content(
  p_target_type public.report_target,
  p_target_id uuid,
  p_reason public.report_reason,
  p_details text default null
)
returns uuid
language plpgsql
security definer
set search_path = public
as $$
declare
  v_uid uuid := (select auth.uid());
  v_details text := nullif(trim(coalesce(p_details, '')), '');
  v_target_user_id uuid;
  v_map_id uuid;
  v_snapshot jsonb;
  v_label text;
  v_report_id uuid;
begin
  if v_uid is null then
    raise exception 'Not authenticated';
  end if;

  if length(coalesce(v_details, '')) > 2000 then
    raise exception 'Keep the note under 2000 characters';
  end if;

  if (
    select count(*)
    from public.content_reports r
    where r.reporter_user_id = v_uid
      and r.created_at > now() - interval '1 day'
  ) >= 20 then
    raise exception 'You have sent many reports today. Try again tomorrow.';
  end if;

  -- The person must be able to see what they report.
  if p_target_type = 'profile' then
    select p.id,
      jsonb_build_object(
        'title', p.display_name,
        'text', p.bio,
        'path', '/' || p.slug
      )
    into v_target_user_id, v_snapshot
    from public.profiles p
    where p.id = p_target_id
      and p.visibility <> 'private';
    v_label := 'profile';
  elsif p_target_type = 'map' then
    select m.created_by_user_id, m.id,
      jsonb_build_object(
        'title', m.name,
        'text', m.description,
        'path', public.map_view_path(m.id)
      )
    into v_target_user_id, v_map_id, v_snapshot
    from public.maps m
    where m.id = p_target_id
      and public.can_view_map(m.id);
    v_label := 'map';
  elsif p_target_type = 'pin' then
    select coalesce(pin.created_by_user_id, m.created_by_user_id), m.id,
      jsonb_build_object(
        'title', pin.title,
        'text', pin.description,
        'path', public.pin_detail_path(pin.id)
      )
    into v_target_user_id, v_map_id, v_snapshot
    from public.pins pin
    inner join public.maps m on m.id = pin.map_id
    where pin.id = p_target_id
      and public.can_view_map(m.id);
    v_label := 'pin';
  else
    select c.author_user_id, c.map_id,
      jsonb_build_object(
        'title', c.author_display_name,
        'text', c.body,
        'path', public.pin_detail_path(c.pin_id)
      )
    into v_target_user_id, v_map_id, v_snapshot
    from public.pin_comments c
    where c.id = p_target_id
      and public.can_view_map(c.map_id);
    v_label := 'comment';
  end if;

  if v_snapshot is null then
    raise exception 'This can no longer be reported';
  end if;

  if v_target_user_id = v_uid then
    raise exception 'You cannot report something of your own';
  end if;

  select r.id into v_report_id
  from public.content_reports r
  where r.reporter_user_id = v_uid
    and r.target_type = p_target_type
    and r.target_id = p_target_id
    and r.status = 'open';

  -- A second report of the same thing replaces the reason and note of the first.
  if v_report_id is not null then
    update public.content_reports r
    set reason = p_reason,
        details = v_details,
        snapshot = v_snapshot
    where r.id = v_report_id;
    return v_report_id;
  end if;

  insert into public.content_reports (
    reporter_user_id, target_type, target_id, target_user_id, map_id,
    reason, details, snapshot
  )
  values (
    v_uid, p_target_type, p_target_id, v_target_user_id, v_map_id,
    p_reason, v_details, v_snapshot
  )
  returning id into v_report_id;

  insert into public.notifications (user_id, type, title, body, payload, action_path)
  select
    a.user_id,
    'content_report'::public.notification_type,
    'New report',
    format(
      'A %s was reported: %s',
      v_label,
      coalesce(nullif(left(coalesce(v_snapshot ->> 'title', v_snapshot ->> 'text'), 80), ''), 'no name')
    ),
    jsonb_build_object('report_id', v_report_id),
    '/reports'
  from public.app_admins a;

  return v_report_id;
end;
$$;

revoke all on function public.report_content(public.report_target, uuid, public.report_reason, text) from public;
grant execute on function public.report_content(public.report_target, uuid, public.report_reason, text) to authenticated;

-- Reports for the admin page, newest first, with what is true now: whether
-- the comment still exists, the map is hidden and the account is suspended.
create function public.list_content_reports(p_status public.report_status default 'open')
returns table (
  id uuid,
  created_at timestamptz,
  target_type public.report_target,
  target_id uuid,
  reason public.report_reason,
  details text,
  snapshot jsonb,
  status public.report_status,
  action public.report_action,
  resolved_at timestamptz,
  reporter_name text,
  reporter_slug text,
  target_user_id uuid,
  target_user_name text,
  target_user_slug text,
  target_user_suspended boolean,
  map_id uuid,
  map_name text,
  map_hidden boolean,
  comment_exists boolean
)
language plpgsql
stable
security definer
set search_path = public
as $$
begin
  if not public.is_app_admin() then
    raise exception 'Only admins can read reports';
  end if;

  return query
  select
    r.id,
    r.created_at,
    r.target_type,
    r.target_id,
    r.reason,
    r.details,
    r.snapshot,
    r.status,
    r.action,
    r.resolved_at,
    reporter.display_name,
    reporter.slug,
    r.target_user_id,
    target_user.display_name,
    target_user.slug,
    target_user.suspended_at is not null,
    r.map_id,
    m.name,
    m.hidden_at is not null,
    r.target_type = 'comment'
      and exists (select 1 from public.pin_comments c where c.id = r.target_id)
  from public.content_reports r
  left join public.profiles reporter on reporter.id = r.reporter_user_id
  left join public.profiles target_user on target_user.id = r.target_user_id
  left join public.maps m on m.id = r.map_id
  where r.status = p_status
    or (p_status = 'resolved' and r.status = 'dismissed')
  order by r.created_at desc
  limit 200;
end;
$$;

revoke all on function public.list_content_reports(public.report_status) from public;
grant execute on function public.list_content_reports(public.report_status) to authenticated;

create function public.count_open_content_reports()
returns integer
language sql
stable
security definer
set search_path = public
as $$
  select case
    when public.is_app_admin() then (
      select count(*)::integer from public.content_reports r where r.status = 'open'
    )
    else 0
  end;
$$;

revoke all on function public.count_open_content_reports() from public;
grant execute on function public.count_open_content_reports() to authenticated;

create function public.moderation_notify(p_user_id uuid, p_title text, p_body text)
returns void
language plpgsql
security definer
set search_path = public
as $$
begin
  insert into public.notifications (user_id, type, title, body, payload, action_path)
  values (
    p_user_id,
    'moderation_notice'::public.notification_type,
    p_title,
    p_body,
    '{}'::jsonb,
    '/contact'
  );
end;
$$;

revoke all on function public.moderation_notify(uuid, text, text) from public, anon, authenticated;

create function public.hide_map(p_map_id uuid)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
  v_owner uuid;
  v_name text;
begin
  if not public.is_app_admin() then
    raise exception 'Only admins can hide a map';
  end if;

  update public.maps m
  set visibility = 'private',
      hidden_at = now()
  where m.id = p_map_id
    and m.hidden_at is null
  returning m.created_by_user_id, m.name into v_owner, v_name;

  if v_owner is not null then
    perform public.moderation_notify(
      v_owner,
      'Map hidden',
      format(
        'Your map "%s" was reported and is now private. Contact us if you think this is a mistake.',
        v_name
      )
    );
  end if;
end;
$$;

revoke all on function public.hide_map(uuid) from public;
grant execute on function public.hide_map(uuid) to authenticated;

-- A restored map stays private; its owner can share it again.
create function public.restore_map(p_map_id uuid)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
  v_owner uuid;
  v_name text;
begin
  if not public.is_app_admin() then
    raise exception 'Only admins can restore a map';
  end if;

  update public.maps m
  set hidden_at = null
  where m.id = p_map_id
    and m.hidden_at is not null
  returning m.created_by_user_id, m.name into v_owner, v_name;

  if v_owner is not null then
    perform public.moderation_notify(
      v_owner,
      'Map restored',
      format('Your map "%s" can be shared again.', v_name)
    );
  end if;
end;
$$;

revoke all on function public.restore_map(uuid) from public;
grant execute on function public.restore_map(uuid) to authenticated;

create function public.suspend_account(p_user_id uuid)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
  v_now timestamptz := now();
begin
  if not public.is_app_admin() then
    raise exception 'Only admins can suspend an account';
  end if;

  if p_user_id = (select auth.uid()) then
    raise exception 'You cannot suspend your own account';
  end if;

  update public.profiles p
  set visibility = 'private',
      suspended_at = v_now
  where p.id = p_user_id
    and p.suspended_at is null;

  if not found then
    return;
  end if;

  -- Maps hidden by the suspension carry its time, so lifting it restores
  -- those and leaves maps that were hidden one by one.
  update public.maps m
  set visibility = 'private',
      hidden_at = v_now
  where m.created_by_user_id = p_user_id
    and m.hidden_at is null;

  perform public.moderation_notify(
    p_user_id,
    'Account suspended',
    'Your account was reported. Your profile and maps are now private, and you cannot comment or react. Contact us if you think this is a mistake.'
  );
end;
$$;

revoke all on function public.suspend_account(uuid) from public;
grant execute on function public.suspend_account(uuid) to authenticated;

create function public.unsuspend_account(p_user_id uuid)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
  v_suspended_at timestamptz;
begin
  if not public.is_app_admin() then
    raise exception 'Only admins can lift a suspension';
  end if;

  select p.suspended_at into v_suspended_at
  from public.profiles p
  where p.id = p_user_id;

  if v_suspended_at is null then
    return;
  end if;

  update public.profiles p
  set suspended_at = null
  where p.id = p_user_id;

  update public.maps m
  set hidden_at = null
  where m.created_by_user_id = p_user_id
    and m.hidden_at = v_suspended_at;

  perform public.moderation_notify(
    p_user_id,
    'Suspension lifted',
    'Your account is no longer suspended. Your profile and maps are still private; you can share them again.'
  );
end;
$$;

revoke all on function public.unsuspend_account(uuid) from public;
grant execute on function public.unsuspend_account(uuid) to authenticated;

-- Closes a report with what the admin did, and with it every other open
-- report about the same thing.
create function public.resolve_content_report(
  p_report_id uuid,
  p_action public.report_action
)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
  v_report public.content_reports%rowtype;
begin
  if not public.is_app_admin() then
    raise exception 'Only admins can close a report';
  end if;

  select * into v_report
  from public.content_reports r
  where r.id = p_report_id;

  if v_report.id is null then
    raise exception 'Report not found';
  end if;

  if p_action = 'delete_comment' then
    if v_report.target_type <> 'comment' then
      raise exception 'This report is not about a comment';
    end if;
    delete from public.pin_comments c where c.id = v_report.target_id;
  elsif p_action = 'hide_map' then
    if v_report.map_id is null then
      raise exception 'This report is not about a map';
    end if;
    perform public.hide_map(v_report.map_id);
  elsif p_action = 'suspend_account' then
    if v_report.target_user_id is null then
      raise exception 'This report is not about an account';
    end if;
    perform public.suspend_account(v_report.target_user_id);
  end if;

  update public.content_reports r
  set status = case
        when p_action = 'dismiss' then 'dismissed'::public.report_status
        else 'resolved'::public.report_status
      end,
      action = p_action,
      resolved_at = now(),
      resolved_by_user_id = (select auth.uid())
  where r.status = 'open'
    and r.target_type = v_report.target_type
    and r.target_id = v_report.target_id;
end;
$$;

revoke all on function public.resolve_content_report(uuid, public.report_action) from public;
grant execute on function public.resolve_content_report(uuid, public.report_action) to authenticated;
