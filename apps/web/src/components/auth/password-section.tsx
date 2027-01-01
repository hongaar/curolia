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

/** Changes the password of someone who is signed in and knows their current one. */
export function PasswordSection({ email }: { email: string | undefined }) {
  const [values, setValues] = useState(empty);
  const [problem, setProblem] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  async function onSubmit() {
    setBusy(true);
    const result = await changePassword(values);
    setBusy(false);
    setProblem(result);
    if (result) return;
    setValues(empty);
    toast.success("Password changed. Your other devices will be signed out.");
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
            Change password
          </Button>
        </FormActions>
      </FormSection>
    </form>
  );
}
