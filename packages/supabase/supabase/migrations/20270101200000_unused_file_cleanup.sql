-- Deletes stored images that nothing uses any more. Once a day, unused files go on a list; a file
-- that has been on it for a week is deleted through the storage API (the storage-cleanup function),
-- because deleting it with SQL would leave the file itself behind.
-- It starts in list-only mode: `unused_files_delete` in private.worker_config switches deleting on.

create table private.unused_files (
  bucket_id text not null,
  path text not null,
  size_bytes bigint,
  stored_at timestamptz not null,
  found_at timestamptz not null default now(),
  deleted_at timestamptz,
  primary key (bucket_id, path)
);

comment on table private.unused_files is
  'Stored files that nothing uses: waiting for a week (deleted_at is null) or already deleted.';

create table private.storage_cleanup_runs (
  id bigint generated always as identity primary key,
  ran_at timestamptz not null default now(),
  waiting integer not null,
  due integer not null,
  -- Why the run deleted nothing; null when it asked for the due files to be deleted.
  held_because text
);

comment on table private.storage_cleanup_runs is
  'One row for each daily run of the storage cleanup.';

alter table private.unused_files enable row level security;
alter table private.storage_cleanup_runs enable row level security;
revoke all on private.unused_files from public, anon, authenticated;
revoke all on private.storage_cleanup_runs from public, anon, authenticated;

insert into private.worker_config (key, value)
values ('unused_files_delete', 'off')
on conflict (key) do nothing;

-- Every stored file the app uses, by bucket. Add a new bucket, or a new column that points to a
-- stored file, here: a file in a listed bucket that is missing below gets deleted.
create view private.used_files as
  select 'pin-photos' as bucket_id, storage_path as path
  from public.photos
  where storage_path is not null
  union all
  select 'avatars', substring(avatar_url from '/avatars/([^?]+)')
  from public.profiles
  where avatar_url is not null
  union all
  select 'map-covers', substring(cover_url from '/map-covers/([^?]+)')
  from public.maps
  where cover_url is not null
  union all
  select 'changelog', substring(image_url from '/changelog/([^?]+)')
  from public.changelog_entries
  where image_url is not null;

revoke all on private.used_files from public, anon, authenticated;

-- Young files are left out, because what uses them may not be saved yet.
create function private.find_unused_files(p_min_age interval default '1 day')
returns table (bucket_id text, path text, size_bytes bigint, stored_at timestamptz)
language sql
stable
set search_path = ''
as $$
  select o.bucket_id, o.name, (o.metadata ->> 'size')::bigint, o.created_at
  from storage.objects o
  where o.bucket_id in ('pin-photos', 'avatars', 'map-covers', 'changelog')
    and greatest(o.created_at, o.updated_at) <= now() - p_min_age
    and not exists (
      select 1
      from private.used_files u
      where u.bucket_id = o.bucket_id and u.path = o.name
    );
$$;

-- Brings the list up to date. A file that is used again comes off it, so its week starts anew
-- if it is ever left behind again.
create function private.refresh_unused_files(p_min_age interval default '1 day')
returns void
language plpgsql
set search_path = ''
as $$
begin
  delete from private.unused_files l
  where l.deleted_at is null
    and not exists (
      select 1
      from private.find_unused_files(p_min_age) f
      where f.bucket_id = l.bucket_id and f.path = l.path
    );

  insert into private.unused_files as l (bucket_id, path, size_bytes, stored_at)
  select f.bucket_id, f.path, f.size_bytes, f.stored_at
  from private.find_unused_files(p_min_age) f
  on conflict (bucket_id, path) do update
    set size_bytes = excluded.size_bytes,
        stored_at = excluded.stored_at,
        found_at = now(),
        deleted_at = null
    where l.deleted_at is not null;
end;
$$;

-- The files to delete now: a week on the list, and still unused at this moment.
create function private.due_unused_files(p_min_age interval default '1 day')
returns table (bucket_id text, path text)
language sql
stable
set search_path = ''
as $$
  select l.bucket_id, l.path
  from private.unused_files l
  join private.find_unused_files(p_min_age) f
    on f.bucket_id = l.bucket_id and f.path = l.path
  where l.deleted_at is null
    and l.found_at <= now() - interval '7 days';
$$;

-- Why nothing may be deleted now, or null. More than a quarter of all files at once (and more
-- than a handful) points to a mistake in private.used_files.
create function private.storage_cleanup_hold(p_min_age interval default '1 day')
returns text
language plpgsql
stable
set search_path = ''
as $$
declare
  v_due integer;
  v_all integer;
begin
  if private.worker_config_value('unused_files_delete') is distinct from 'on' then
    return 'Deleting is switched off';
  end if;
  select count(*) into v_due from private.due_unused_files(p_min_age);
  select count(*) into v_all from storage.objects;
  if v_due > greatest(20, v_all / 4) then
    return format('Too many at once: %s of %s files', v_due, v_all);
  end if;
  return null;
end;
$$;

-- For the storage-cleanup function: the next files to delete, none while deleting is on hold.
create function public.next_unused_files(
  p_limit integer default 100,
  p_min_age interval default '1 day'
)
returns table (bucket_id text, path text)
language sql
stable
security definer
set search_path = ''
as $$
  select d.bucket_id, d.path
  from private.due_unused_files(p_min_age) d
  where private.storage_cleanup_hold(p_min_age) is null
  order by d.bucket_id, d.path
  limit p_limit;
$$;

-- For the storage-cleanup function: records which listed files are gone, and counts them.
create function public.record_deleted_files(p_bucket_id text, p_paths text[])
returns integer
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_count integer;
begin
  update private.unused_files l
  set deleted_at = now()
  where l.bucket_id = p_bucket_id
    and l.path = any (p_paths)
    and l.deleted_at is null
    and not exists (
      select 1
      from storage.objects o
      where o.bucket_id = l.bucket_id and o.name = l.path
    );
  get diagnostics v_count = row_count;
  return v_count;
end;
$$;

revoke all on function private.find_unused_files(interval) from public, anon, authenticated;
revoke all on function private.refresh_unused_files(interval) from public, anon, authenticated;
revoke all on function private.due_unused_files(interval) from public, anon, authenticated;
revoke all on function private.storage_cleanup_hold(interval) from public, anon, authenticated;
revoke all on function public.next_unused_files(integer, interval) from public, anon, authenticated;
revoke all on function public.record_deleted_files(text, text[]) from public, anon, authenticated;
grant execute on function public.next_unused_files(integer, interval) to service_role;
grant execute on function public.record_deleted_files(text, text[]) to service_role;

create function private.run_storage_cleanup()
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_due integer;
  v_hold text;
  v_base text := private.worker_config_value('plugin_sync_functions_base');
  v_secret text := trim(private.worker_config_value('plugin_sync_dispatch_secret'));
begin
  perform private.refresh_unused_files();
  select count(*) into v_due from private.due_unused_files();
  v_hold := private.storage_cleanup_hold();
  if v_hold is null and (v_base is null or coalesce(v_secret, '') = '') then
    v_hold := 'The address or secret for server functions is missing';
  end if;

  insert into private.storage_cleanup_runs (waiting, due, held_because)
  select count(*), v_due, v_hold
  from private.unused_files
  where deleted_at is null;

  if v_hold is null and v_due > 0 then
    perform net.http_post(
      url := rtrim(v_base, '/') || '/storage-cleanup',
      headers := jsonb_build_object(
        'Content-Type', 'application/json',
        'Authorization', 'Bearer ' || v_secret
      ),
      body := '{}'::jsonb,
      timeout_milliseconds := 60000
    );
  end if;
end;
$$;

revoke all on function private.run_storage_cleanup() from public, anon, authenticated;

select cron.schedule(
  'storage-cleanup',
  '23 3 * * *',
  $$ select private.run_storage_cleanup(); $$
);
