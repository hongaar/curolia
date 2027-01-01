import { useCaptcha } from "@/components/auth/use-captcha";
import { useNativeScreen } from "@/hooks/use-native-screen";
import { featureFlags } from "@/lib/feature-flags";
import { hasNativeScreens } from "@/lib/native-screen";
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
import { useState } from "react";
import { Navigate } from "react-router-dom";

export function ForgotPasswordPage() {
  const { user, loading, resetPassword } = useAuth();
  const [email, setEmail] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [sent, setSent] = useState(false);
  const [busy, setBusy] = useState(false);
  const { captcha, needsClick, withCaptcha } = useCaptcha();

  // The Android app draws this form itself and leaves the request to this page.
  useNativeScreen("forgotPassword", {
    // The captcha's widget is on this page, so the native form steps aside while it wants a click.
    enabled:
      featureFlags.nativeSignIn && hasNativeScreens() && !user && !needsClick,
    onAsk: async (what, data) => {
      if (what !== "resetPassword") {
        throw new Error(`Nothing answers "${what}"`);
      }
      const { email } = data as { email: string };
      const { error } = await withCaptcha((token) =>
        resetPassword(email, token),
      );
      if (error) throw error;
    },
  });

  if (!loading && user) {
    return <Navigate to="/" replace />;
  }

  async function onSubmit() {
    setBusy(true);
    setError(null);
    const { error: err } = await withCaptcha((token) =>
      resetPassword(email.trim(), token),
    );
    setBusy(false);
    if (err) {
      setError(err.message);
      return;
    }
    setSent(true);
  }

  return (
    <SignInShell>
      <LoginLayout embedded>
        <LoginHeader
          title={sent ? "Check your inbox" : "Forgot your password?"}
          subtitle={
            sent
              ? "If an account exists for that email, we sent a password reset link. Follow the link to choose a new password."
              : "Enter your email and we will send you a link to reset your password."
          }
        />
        {sent ? null : (
          <LoginForm
            onSubmit={(event) => {
              event.preventDefault();
              void onSubmit();
            }}
          >
            <LoginField>
              <Label htmlFor="forgot-email">Email</Label>
              <Input
                id="forgot-email"
                type="email"
                autoComplete="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
              />
            </LoginField>
            {captcha}
            {error ? <LoginError>{error}</LoginError> : null}
            <LoginActions>
              <Button type="submit" disabled={busy}>
                Send reset link
              </Button>
            </LoginActions>
          </LoginForm>
        )}
        <LoginFooterLink to="/login">Back to sign in</LoginFooterLink>
      </LoginLayout>
    </SignInShell>
  );
}
