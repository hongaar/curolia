-- Pin cover: at most one chosen photo per pin. Without one, the first photo is the cover.
--
-- The flag is on the photo rather than a pins.cover_photo_id: every view already
-- loads a pin's photos, and deleting the photo clears the choice by itself.

alter table public.photos
  add column is_cover boolean not null default false;

comment on column public.photos.is_cover is
  'Chosen as the cover of its pin. When no photo of the pin is chosen, the first by sort_order is the cover.';

create unique index photos_pin_cover_idx
  on public.photos (pin_id)
  where is_cover;

-- Choosing a photo replaces the pin's previous choice in the same statement.
create or replace function public.photos_replace_pin_cover()
returns trigger
language plpgsql
security invoker
set search_path = public
as $$
begin
  update public.photos
    set is_cover = false
    where pin_id = new.pin_id
      and id <> new.id
      and is_cover;
  return new;
end;
$$;

create trigger photos_replace_pin_cover_before_write
  before insert or update of is_cover, pin_id on public.photos
  for each row
  when (new.is_cover)
  execute function public.photos_replace_pin_cover();
