-- Google Play tests uploaded Android builds with a robot that signs up with made-up
-- addresses. Their emails bounce, and mail providers block senders with many bounces.
-- Auth calls this before it creates a user (`auth.hook.before_user_created`).
create function private.refuse_test_robot_sign_up(event jsonb)
returns jsonb
language sql
stable
set search_path = ''
as $$
  select case
    when nullif(event -> 'metadata' ->> 'ip_address', '')::inet <<= any (array[
      -- https://firebase.google.com/docs/test-lab/android/get-started (May 2026),
      -- or `gcloud beta firebase test ip-blocks list`. Changes about once a year.
      -- Physical devices and Arm virtual devices:
      '70.32.128.0/19',
      '108.177.6.0/23',
      '108.177.18.192/26',
      '108.177.24.160/27',
      '108.177.25.128/27',
      '108.177.26.128/26',
      '108.177.29.0/27',
      '108.177.29.64/27',
      '108.177.29.192/26',
      '108.177.31.160/27',
      '172.217.120.64/26',
      '172.217.120.128/26',
      '199.36.156.8/29',
      '199.36.156.16/28',
      '209.85.131.0/27',
      '2001:4860:1008::/48',
      '2001:4860:1018::/48',
      '2001:4860:1019::/48',
      '2001:4860:101d::/48',
      '2001:4860:101e::/48',
      '2001:4860:1020::/48',
      '2001:4860:1022::/48',
      '2001:4860:1031::/48',
      '2001:4860:1037::/48',
      '2001:4860:1038::/48',
      '2001:4860:103a::/48',
      -- Other virtual devices:
      '34.68.194.64/29',
      '34.69.234.64/29',
      '34.73.34.72/29',
      '34.73.178.72/29',
      '34.74.10.72/29',
      '34.136.2.136/29',
      '34.136.50.136/29',
      '34.145.234.144/29',
      '35.192.160.56/29',
      '35.196.166.80/29',
      '35.196.169.240/29',
      '35.203.128.0/28',
      '35.234.176.160/28',
      '35.243.2.0/27',
      '35.245.243.240/29',
      '199.192.115.0/30',
      '199.192.115.8/30',
      '199.192.115.16/29'
    ]::inet[])
    then jsonb_build_object('error', jsonb_build_object(
      'http_code', 403,
      'message', 'Sign-up is turned off on test devices.'
    ))
    else '{}'::jsonb
  end;
$$;

revoke execute on function private.refuse_test_robot_sign_up(jsonb) from public, anon, authenticated;
grant usage on schema private to supabase_auth_admin;
grant execute on function private.refuse_test_robot_sign_up(jsonb) to supabase_auth_admin;
