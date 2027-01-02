-- Push notifications for everything that shows under Notifications in the app, sent at once.
-- A new row in the outbox calls the push-dispatch function; a job every minute sends again what
-- did not work the first time. push_tokens.token holds the app's Firebase installation id.
-- Nothing is sent while `push_dispatch_secret` in private.worker_config is empty.

insert into private.worker_config (key, value)
values ('push_dispatch_secret', '')
on conflict (key) do nothing;

alter table public.push_notification_outbox
  add column next_attempt_at timestamptz not null default now();

drop index if exists public.push_outbox_status_idx;
create index push_outbox_pending_idx
  on public.push_notification_outbox (next_attempt_at)
  where status = 'pending';

drop trigger notifications_enqueue_map_invitation_push on public.notifications;
drop function public.enqueue_map_invitation_push();

create function private.enqueue_push_notification()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  insert into public.push_notification_outbox (
    user_id, notification_id, token, platform, provider, title, body, payload
  )
  select
    new.user_id,
    new.id,
    t.token,
    t.platform,
    t.provider,
    new.title,
    new.body,
    jsonb_build_object(
      'notification_id', new.id::text,
      'action_path', coalesce(new.action_path, '')
    )
  from public.push_tokens t
  join public.profiles p on p.id = t.user_id
  where t.user_id = new.user_id
    and p.notification_push_enabled;
  return new;
end;
$$;

revoke all on function private.enqueue_push_notification() from public, anon, authenticated;

create trigger notifications_enqueue_push
after insert on public.notifications
for each row
execute function private.enqueue_push_notification();

-- For the push-dispatch function: takes the next messages to send. Each try moves the next one
-- further away, so two runs at the same time never send the same message.
create function public.claim_push_notifications(p_limit integer default 50)
returns table (id uuid, token text, title text, body text, payload jsonb)
language sql
security definer
set search_path = ''
as $$
  update public.push_notification_outbox o
  set attempts = o.attempts + 1,
      next_attempt_at = now() + interval '1 minute' * power(2, least(o.attempts, 10)),
      updated_at = now()
  where o.id in (
    select w.id
    from public.push_notification_outbox w
    where w.status = 'pending' and w.next_attempt_at <= now()
    order by w.created_at
    limit p_limit
    for update skip locked
  )
  returning o.id, o.token, o.title, o.body, o.payload;
$$;

revoke all on function public.claim_push_notifications(integer) from public, anon, authenticated;
grant execute on function public.claim_push_notifications(integer) to service_role;

create function private.invoke_push_dispatch()
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_base text := private.worker_config_value('plugin_sync_functions_base');
  v_secret text := trim(private.worker_config_value('push_dispatch_secret'));
begin
  if v_base is null or coalesce(v_secret, '') = '' then
    return;
  end if;
  if not exists (
    select 1
    from public.push_notification_outbox
    where status = 'pending' and next_attempt_at <= now()
  ) then
    return;
  end if;
  perform net.http_post(
    url := rtrim(v_base, '/') || '/push-dispatch',
    headers := jsonb_build_object(
      'Content-Type', 'application/json',
      'Authorization', 'Bearer ' || v_secret
    ),
    body := '{}'::jsonb,
    timeout_milliseconds := 30000
  );
end;
$$;

revoke all on function private.invoke_push_dispatch() from public, anon, authenticated;

create function private.send_new_push_notifications()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  perform private.invoke_push_dispatch();
  return null;
exception
  -- The notification itself must not fail over this; the job below tries again.
  when others then
    raise warning 'push dispatch not started: %', sqlerrm;
    return null;
end;
$$;

revoke all on function private.send_new_push_notifications() from public, anon, authenticated;

create trigger push_outbox_send
after insert on public.push_notification_outbox
for each statement
execute function private.send_new_push_notifications();

-- Gives up on messages that are a day old, which nobody wants any more, and forgets old ones.
create function private.run_push_dispatch()
returns void
language plpgsql
security definer
set search_path = ''
as $$
begin
  update public.push_notification_outbox
  set status = 'failed', updated_at = now()
  where status = 'pending' and created_at < now() - interval '1 day';

  delete from public.push_notification_outbox
  where status <> 'pending' and created_at < now() - interval '30 days';

  perform private.invoke_push_dispatch();
end;
$$;

revoke all on function private.run_push_dispatch() from public, anon, authenticated;

select cron.schedule(
  'push-dispatch',
  '* * * * *',
  $$ select private.run_push_dispatch(); $$
);
