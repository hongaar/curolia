import { changePassword } from "@/lib/password";
import { Button } from "@curolia/ui/button";
import {
  Field,
  FieldControl,
  FieldDescription,
  FieldError,
  FieldLabel,
  FormActions,
  FormSection,
} from "@curolia/ui/form-layout";
import { Input } from "@curolia/ui/input";
import { Label } from "@curolia/ui/label";
import { useState } from "react";
import { toast } from "sonner";

const empty = { currentPassword: "", newPassword: "", confirmPassword: "" };

const fields = [
  ["currentPassword", "Current password", "current-password"],
  ["newPassword", "New password", "new-password"],
  ["confirmPassword", "Confirm new password", "new-password"],
] as const;

/**
 * Changes the password of someone who is signed in and knows their current one. The fields show
 * once they ask for them.
 */
export function PasswordSection({ email }: { email: string | undefined }) {
  const [open, setOpen] = useState(false);
  const [values, setValues] = useState(empty);
  const [problem, setProblem] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  function close() {
    setOpen(false);
    setValues(empty);
    setProblem(null);
  }

  async function onSubmit() {
    setBusy(true);
    const result = await changePassword(values);
    setBusy(false);
    if (result) {
      setProblem(result);
      return;
    }
    close();
    toast.success("Password changed. Your other devices will be signed out.");
  }

  if (!open) {
    return (
      <FormSection>
        <Field>
          <FieldLabel>Password</FieldLabel>
          <FieldDescription>
            You need your current password to choose a new one.
          </FieldDescription>
        </Field>
        <FormActions>
          <Button type="button" onClick={() => setOpen(true)}>
            Change password
          </Button>
        </FormActions>
      </FormSection>
    );
  }

  return (
    <form
      onSubmit={(event) => {
        event.preventDefault();
        void onSubmit();
      }}
    >
      <FormSection>
        <Field>
          <FieldLabel>Password</FieldLabel>
          <FieldDescription>
            Forgot your current password? Sign out and choose "Forgot password?"
            when you sign in.
          </FieldDescription>
        </Field>
        {/* Tells password managers which account the new password is for. */}
        <input
          type="text"
          name="username"
          autoComplete="username"
          value={email ?? ""}
          readOnly
          hidden
        />
        {fields.map(([name, label, autoComplete]) => (
          <Field key={name}>
            <Label htmlFor={name}>{label}</Label>
            <FieldControl>
              <Input
                id={name}
                type="password"
                autoFocus={name === "currentPassword"}
                autoComplete={autoComplete}
                value={values[name]}
                onChange={(e) =>
                  setValues({ ...values, [name]: e.target.value })
                }
              />
            </FieldControl>
          </Field>
        ))}
        {problem ? <FieldError>{problem}</FieldError> : null}
        <FormActions>
          <Button type="submit" disabled={busy}>
            Save new password
          </Button>
          <Button
            type="button"
            variant="outline"
            disabled={busy}
            onClick={close}
          >
            Cancel
          </Button>
        </FormActions>
      </FormSection>
    </form>
  );
}
