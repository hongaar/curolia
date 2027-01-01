import { useEmailLinkToken } from "@/hooks/use-email-link-token";
import { useAuth } from "@/providers/auth-provider";
import { Button } from "@curolia/ui/button";
import { Input } from "@curolia/ui/input";
import { Label } from "@curolia/ui/label";
import { SignInShell } from "@curolia/site/pages";
import {
  LoginActions,
  LoginError,
  LoginField,
  LoginFooterLink,
  LoginForm,
  LoginHeader,
  LoginLayout,
} from "@curolia/ui/login-layout";
import { Stack } from "@curolia/ui/stack";
import { Text } from "@curolia/ui/text";
import { useRef, useState } from "react";
import { Navigate } from "react-router-dom";

export function ResetPasswordPage() {
  const { user, loading, redeemEmailLink, updatePassword, signOut } = useAuth();
  const token = useEmailLinkToken();
  /** The link works once, so a second try with another password must not use it again. */
  const redeemed = useRef(false);
  const [expired, setExpired] = useState(false);
  const [password, setPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [done, setDone] = useState(false);

  if (!loading && done) {
    return <Navigate to="/login" replace />;
  }

  async function onSubmit() {
    if (password.length < 6) {
      setError("Password must be at least 6 characters.");
      return;
    }
    if (password !== confirmPassword) {
      setError("Passwords do not match.");
      return;
    }
    setBusy(true);
    setError(null);
    if (token && !redeemed.current) {
      const result = await redeemEmailLink(token, "recovery");
      if (result !== "ok") {
        setBusy(false);
        if (result === "invalid") setExpired(true);
        else setError("Something went wrong. Try again.");
        return;
      }
      redeemed.current = true;
    }
    const { error: err } = await updatePassword(password);
    setBusy(false);
    if (err) {
      setError(err.message);
      return;
    }
    await signOut();
    setDone(true);
  }

  const invalidLink = expired || (!loading && !token && !user);

  return (
    <SignInShell>
      <LoginLayout embedded>
        <LoginHeader
          title="New password"
          subtitle="Choose a new password for your account."
        />
        <Stack gap="md">
          {loading ? (
            <Text variant="muted">Loading…</Text>
          ) : invalidLink ? (
            <>
              <Text variant="muted">
                This reset link is invalid or has expired. Request a new link to
                try again.
              </Text>
              <LoginFooterLink to="/forgot-password">
                Request a new link
              </LoginFooterLink>
            </>
          ) : (
            <LoginForm
              onSubmit={(event) => {
                event.preventDefault();
                void onSubmit();
              }}
            >
              <LoginField>
                <Label htmlFor="new-password">New password</Label>
                <Input
                  id="new-password"
                  type="password"
                  autoComplete="new-password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                />
              </LoginField>
              <LoginField>
                <Label htmlFor="confirm-password">Confirm password</Label>
                <Input
                  id="confirm-password"
                  type="password"
                  autoComplete="new-password"
                  value={confirmPassword}
                  onChange={(e) => setConfirmPassword(e.target.value)}
                />
              </LoginField>
              {error ? <LoginError>{error}</LoginError> : null}
              <LoginActions>
                <Button type="submit" disabled={busy}>
                  Update password
                </Button>
              </LoginActions>
            </LoginForm>
          )}
        </Stack>
        {!invalidLink && !loading ? (
          <LoginFooterLink to="/login">Back to sign in</LoginFooterLink>
        ) : null}
      </LoginLayout>
    </SignInShell>
  );
}
