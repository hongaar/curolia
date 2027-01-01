import { useEmailLinkToken } from "@/hooks/use-email-link-token";
import { useAuth } from "@/providers/auth-provider";
import { SignInShell } from "@curolia/site/pages";
import { Button } from "@curolia/ui/button";
import {
  LoginActions,
  LoginError,
  LoginFooterLink,
  LoginForm,
  LoginHeader,
  LoginLayout,
} from "@curolia/ui/login-layout";
import { Stack } from "@curolia/ui/stack";
import { Text } from "@curolia/ui/text";
import { useState } from "react";
import { useNavigate } from "react-router-dom";

/** Where the link in the sign-up email leads. */
export function ConfirmEmailPage() {
  const token = useEmailLinkToken();
  const { redeemEmailLink } = useAuth();
  const navigate = useNavigate();
  const [invalid, setInvalid] = useState(!token);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  async function onSubmit() {
    if (!token) return;
    setBusy(true);
    setError(null);
    const result = await redeemEmailLink(token, "email");
    setBusy(false);
    if (result === "ok") void navigate("/", { replace: true });
    else if (result === "invalid") setInvalid(true);
    else setError("Something went wrong. Try again.");
  }

  return (
    <SignInShell>
      <LoginLayout embedded>
        <LoginHeader
          title="Confirm your email address"
          subtitle="Then you can put your first pin on the map."
        />
        {invalid ? (
          <Stack gap="md">
            <Text variant="muted">
              This link was used before or has expired. Try to sign in, or sign
              up again to get a new link.
            </Text>
            <LoginFooterLink to="/login">Sign in</LoginFooterLink>
            <LoginFooterLink to="/login?tab=signup">Sign up</LoginFooterLink>
          </Stack>
        ) : (
          <LoginForm
            onSubmit={(event) => {
              event.preventDefault();
              void onSubmit();
            }}
          >
            {error ? <LoginError>{error}</LoginError> : null}
            <LoginActions>
              <Button type="submit" disabled={busy}>
                Confirm email address
              </Button>
            </LoginActions>
          </LoginForm>
        )}
      </LoginLayout>
    </SignInShell>
  );
}
