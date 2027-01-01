-- Whoever may remove a photo from a map may also delete its file. The rule asked for the file's
-- uploader, but files stored by an import (Google Photos, Polarsteps) have none, and on a shared
-- map the uploader can be someone else: storage then kept the file without reporting an error.
drop policy if exists "pin_photos_delete" on storage.objects;
create policy "pin_photos_delete"
  on storage.objects for delete
  to authenticated
  using (
    bucket_id = 'pin-photos'
    and public.map_member_can_edit((storage.foldername(name))[1]::uuid)
  );
