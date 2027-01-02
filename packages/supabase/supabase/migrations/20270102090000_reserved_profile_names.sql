-- Names that nobody can take as their profile URL: the site's own pages, and words that make a
-- profile look official. Accounts that already have such a name keep it until they change it.

create table private.reserved_profile_names (
  name text primary key check (name ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
  kind text not null check (kind in ('page', 'name', 'word', 'anywhere'))
);

comment on table private.reserved_profile_names is
  'Names nobody can take as their profile URL. Add one with an insert in a migration.';
comment on column private.reserved_profile_names.kind is
  'page: exactly this name, so help-1 is free. '
  'name: this name, also with numbers or hyphens (staff-1), but not inside another (peter-staff). '
  'word: also as one of the words between hyphens (anna-admin-2), but not inside a word (badminton). '
  'anywhere: also inside a word (mycurolia).';

alter table private.reserved_profile_names enable row level security;
revoke all on private.reserved_profile_names from public, anon, authenticated;

-- Pages of today. A test in apps/web fails when a page is missing here.
insert into private.reserved_profile_names (name, kind)
select name, 'page' from unnest(array[
  'cms-preview', 'confirm-email', 'contact', 'developers', 'email', 'for',
  'forgot-password', 'invitations', 'licenses', 'login', 'map', 'map-style-previews',
  'notifications', 'open-source', 'pins', 'plugins', 'plugins-overview', 'privacy', 'profile',
  'reset-password', 'settings', 'signup', 'stories', 'terms', 'whats-new'
]) as name;

-- Pages that may come, and addresses that sites commonly use.
insert into private.reserved_profile_names (name, kind)
select name, 'page' from unnest(array[
  'about', 'account', 'accounts', 'activity', 'ads', 'affiliate', 'affiliates', 'ai', 'android',
  'api', 'app', 'apps', 'archive', 'assets', 'auth', 'authorize', 'beta', 'billing', 'blog',
  'blogs', 'brand', 'business', 'callback', 'careers', 'categories', 'category', 'cdn',
  'changelog', 'checkout', 'collections', 'comments', 'community', 'compare', 'connect',
  'connectors', 'cookies', 'copyright', 'create', 'customers', 'dashboard', 'delete', 'demo',
  'developer', 'discover', 'dmca', 'docs', 'documentation', 'donate', 'download', 'downloads',
  'edit', 'embed', 'enterprise', 'error', 'events', 'examples', 'explore', 'export', 'faq',
  'favicon', 'favorites', 'features', 'feed', 'feedback', 'followers', 'following', 'forum',
  'friends', 'gallery', 'gdpr', 'get-started', 'gift', 'groups', 'guide', 'guides', 'help',
  'home', 'images', 'import', 'imprint', 'index', 'install', 'integrations', 'invitation',
  'invite', 'ios', 'jobs', 'join', 'legal', 'library', 'links', 'live', 'log-in', 'log-out',
  'logout', 'mail', 'manifest', 'maps', 'media', 'members', 'messages', 'mobile', 'new', 'news',
  'newsletter', 'null', 'oauth', 'offers', 'onboarding', 'open', 'page', 'pages', 'partners',
  'password', 'payment', 'payments', 'people', 'photos', 'pin', 'places', 'plans', 'plugin',
  'popular', 'premium', 'press', 'preview', 'pricing', 'print', 'privacy-policy', 'pro',
  'product', 'products', 'profiles', 'public', 'redirect', 'register', 'releases', 'report',
  'roadmap', 'robots', 'routes', 'rss', 'search', 'share', 'shared', 'shop', 'sign-in',
  'sign-out', 'sign-up', 'signin', 'signout', 'site', 'sitemap', 'static', 'statistics', 'stats',
  'status', 'store', 'story', 'subscribe', 'subscription', 'tag', 'tags', 'templates',
  'terms-of-service', 'terms-of-use', 'test', 'timeline', 'tour', 'translate', 'trending',
  'trips', 'undefined', 'unsubscribe', 'upgrade', 'upload', 'uploads', 'user', 'users',
  'verify', 'welcome', 'widget', 'widgets', 'wiki', 'www'
]) as name;

-- Official looking as a whole name. People can be called Root or Staff, so these are free
-- beside another name.
insert into private.reserved_profile_names (name, kind)
select name, 'name' from unnest(array[
  'abuse', 'bot', 'ceo', 'employee', 'founder', 'info', 'mod', 'mods', 'operator', 'owner',
  'root', 'sales', 'security', 'staff', 'superuser', 'system', 'team', 'trust', 'verified'
]) as name;

insert into private.reserved_profile_names (name, kind)
select name, 'word' from unnest(array[
  'admin', 'administration', 'administrator', 'administrators', 'admins', 'customerservice',
  'helpdesk', 'hostmaster', 'moderation', 'moderator', 'moderators', 'noreply', 'official',
  'postmaster', 'support', 'superadmin', 'sysadmin', 'webmaster'
]) as name;

insert into private.reserved_profile_names (name, kind) values ('curolia', 'anywhere');

-- Takes a name that is already in the form of a profile URL (slugify_text).
create function private.profile_slug_is_reserved(p_slug text)
returns boolean
language sql
stable
set search_path = ''
as $$
  select exists (
    select 1
    from private.reserved_profile_names r
    where r.name = p_slug
      or (r.kind in ('name', 'word') and r.name = regexp_replace(p_slug, '[0-9-]', '', 'g'))
      or (
        r.kind = 'word'
        and r.name = any (string_to_array(regexp_replace(p_slug, '[0-9]', '', 'g'), '-'))
      )
      or (r.kind = 'anywhere' and strpos(replace(p_slug, '-', ''), r.name) > 0)
  );
$$;

revoke all on function private.profile_slug_is_reserved(text)
  from public, anon, authenticated;

-- Runs as its owner, because people cannot read the private schema.
create or replace function public.profile_claim_slug(
  p_profile_id uuid,
  p_desired text
)
returns text
language plpgsql
security definer
set search_path = public
as $$
declare
  base text;
  candidate text;
  suffix int := 0;
begin
  base := public.slugify_text(p_desired);
  if base is null or length(base) = 0 then
    base := 'user';
  end if;
  base := substring(base from 1 for 120);

  -- A name that a number does not make free, such as admin-1, gives a neutral name instead.
  if private.profile_slug_is_reserved(substring(base from 1 for 118) || '-1') then
    base := 'user-' || substring(coalesce(p_profile_id, gen_random_uuid())::text from 1 for 8);
  end if;

  candidate := base;
  loop
    exit when not private.profile_slug_is_reserved(candidate)
    and not exists (
      select 1
      from public.profiles p
      where p.slug = candidate
        and (
          p_profile_id is null
          or p.id is distinct from p_profile_id
        )
    )
    and not exists (
      select 1
      from public.profile_slug_redirects r
      where r.slug = candidate
        and (
          p_profile_id is null
          or r.profile_id is distinct from p_profile_id
        )
    );

    suffix := suffix + 1;
    candidate := substring(base from 1 for 118) || '-' || suffix::text;
  end loop;

  return candidate;
end;
$$;

-- People can write their own old addresses, so a reserved one is left out here too. That also
-- frees a reserved name as soon as an account that had it takes another.
create function private.skip_reserved_profile_redirect()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  if private.profile_slug_is_reserved(new.slug) then
    return null;
  end if;
  return new;
end;
$$;

revoke all on function private.skip_reserved_profile_redirect()
  from public, anon, authenticated;

create trigger profile_slug_redirects_skip_reserved
  before insert or update of slug on public.profile_slug_redirects
  for each row execute function private.skip_reserved_profile_redirect();
