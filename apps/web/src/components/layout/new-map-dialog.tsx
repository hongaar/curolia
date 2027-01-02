import { FormDialog } from "@/components/unsaved-edits/form-dialog";
import { mapViewHref } from "@/lib/app-paths";
import { defaultMapIcon } from "@/lib/map-display-icon";
import { supabase } from "@/lib/supabase";
import { useAuth } from "@/providers/auth-provider";
import { useMap } from "@/providers/map-context";
import { Button } from "@curolia/ui/button";
import {
  DialogBody,
  DialogClose,
  DialogContent,
  DialogFooter,
  DialogFormStack,
  DialogHeader,
  DialogTitle,
} from "@curolia/ui/dialog";
import { EntityLabelInput } from "@curolia/ui/entity-label-input";
import { useState } from "react";
import { useNavigate } from "react-router-dom";

type NewMapDialogProps = {
  open: boolean;
  onOpenChange: (open: boolean) => void;
};

export function NewMapDialog({ open, onOpenChange }: NewMapDialogProps) {
  const navigate = useNavigate();
  const { user } = useAuth();
  const { createMap } = useMap();
  const [name, setName] = useState("");
  const [icon, setIcon] = useState(() => defaultMapIcon());
  const [creating, setCreating] = useState(false);

  async function handleCreate() {
    if (!name.trim() || !user) return;
    setCreating(true);
    const { map, error } = await createMap(name.trim(), icon);
    setCreating(false);
    if (!error && map?.slug) {
      onOpenChange(false);
      const { data: profile } = await supabase
        .from("profiles")
        .select("slug")
        .eq("id", user.id)
        .maybeSingle();
      if (profile?.slug) {
        navigate(
          mapViewHref("map", {
            profileSlug: profile.slug,
            mapSlug: map.slug,
          }),
        );
      }
    }
  }

  return (
    <FormDialog
      open={open}
      dirty={Boolean(name.trim()) || icon !== defaultMapIcon()}
      onOpenChange={(next) => {
        onOpenChange(next);
        if (!next) {
          setName("");
          setIcon(defaultMapIcon());
        }
      }}
    >
      <DialogContent>
        <DialogHeader>
          <DialogTitle>New map</DialogTitle>
        </DialogHeader>
        <DialogBody>
          <DialogFormStack>
            <EntityLabelInput
              id="jn"
              label="Map"
              name={name}
              onNameChange={setName}
              placeholder="Family trips"
              emoji={icon}
              onEmojiChange={setIcon}
              emojiFallback={defaultMapIcon()}
            />
          </DialogFormStack>
        </DialogBody>
        <DialogFooter>
          <DialogClose render={<Button variant="outline" />}>
            Cancel
          </DialogClose>
          <Button disabled={creating} onClick={() => void handleCreate()}>
            Create
          </Button>
        </DialogFooter>
      </DialogContent>
    </FormDialog>
  );
}
