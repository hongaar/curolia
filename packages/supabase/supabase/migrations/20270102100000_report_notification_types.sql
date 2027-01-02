-- A new enum value can't be used in the transaction that adds it, so the
-- functions that use these live in the next migration.
alter type public.notification_type add value if not exists 'content_report';
alter type public.notification_type add value if not exists 'moderation_notice';
