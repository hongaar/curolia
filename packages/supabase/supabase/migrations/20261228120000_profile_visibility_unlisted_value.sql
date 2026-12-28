-- A new enum value can't be used in the transaction that adds it, so the
-- functions that use it live in the next migration.
alter type public.profile_visibility add value if not exists 'unlisted' before 'restricted';
