import { useNativeScreen } from "@/hooks/use-native-screen";
import { usePageTitle } from "@/hooks/use-page-title";
import { featureFlags } from "@/lib/feature-flags";
import { hasNativeScreens } from "@/lib/native-screen";
import { formatPageTitle } from "@/lib/page-title";
import { passkeysAvailable } from "@/lib/passkeys";
import { preloadAppAreaWhenIdle } from "@/lib/preload-app-area";
import { useCaptcha } from "@/components/auth/use-captcha";
import { useAuth } from "@/providers/auth-provider";
import { Button } from "@curolia/ui/button";
import { Input } from "@curolia/ui/input";
import { Label } from "@curolia/ui/label";
import { SignInShell } from "@curolia/site/pages";
import {
  LoginActions,
  LoginActionsSecondaryLink,
  LoginError,
  LoginField,
  LoginFooterLink,
  LoginHeader,
  LoginLayout,
  LoginTabPanel,
} from "@curolia/ui/login-layout";
import { Tabs, TabsList, TabsTrigger } from "@curolia/ui/tabs";
import { KeyRound } from "lucide-react";
import { useEffect, useState } from "react";
import { Navigate, useSearchParams } from "react-router-dom";

function safeInternalPath(raw: string | null): string | null {
  if (!raw || !raw.startsWith("/") || raw.startsWith("//")) return null;
  return raw;
}

export function LoginPage() {
  const { user, loading, signIn, signInWithPasskey, signUp } = useAuth();
  const [params] = useSearchParams();
  const nextPath = safeInternalPath(params.get("next"));
  const defaultTab = params.get("tab") === "signup" ? "signup" : "signin";
  usePageTitle(defaultTab === "signup" ? formatPageTitle("Sign up") : null);
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const { captcha, needsClick, withCaptcha } = useCaptcha();

  useEffect(() => preloadAppAreaWhenIdle(), []);

  // The Android app draws this form itself and leaves the request to this page, which stays
  // underneath. Once signed in, the redirect below closes the route and with it the screen.
  useNativeScreen("signIn", {
    // The captcha's widget is on this page, so the native form steps aside while it wants a click.
    enabled:
      featureFlags.nativeSignIn && hasNativeScreens() && !user && !needsClick,
    params: { tab: defaultTab },
    onAsk: async (what, data) => {
      const { email, password } = data as { email: string; password: string };
      if (what !== "signIn" && what !== "signUp") {
        throw new Error(`Nothing answers "${what}"`);
      }
      const request = what === "signUp" ? signUp : signIn;
      const { error } = await withCaptcha((token) =>
        request(email, password, token),
      );
      if (error) throw error;
    },
  });

  if (!loading && user) {
    return <Navigate to={nextPath ?? "/"} replace />;
  }

  async function onSignIn() {
    setBusy(true);
    setError(null);
    const { error: err } = await withCaptcha((token) =>
      signIn(email, password, token),
    );
    setBusy(false);
    if (err) setError(err.message);
  }

  async function onPasskey() {
    setBusy(true);
    setError(null);
    const { error: err } = await withCaptcha(signInWithPasskey);
    setBusy(false);
    if (err) setError(err.message);
  }

  async function onSignUp() {
    setBusy(true);
    setError(null);
    const { error: err } = await withCaptcha((token) =>
      signUp(email, password, token),
    );
    setBusy(false);
    if (err) setError(err.message);
    else setError("Check your email to confirm your account.");
  }

  return (
    <SignInShell>
      <LoginLayout embedded>
        <LoginHeader title="Welcome" />
        <Tabs defaultValue={defaultTab}>
          <TabsList variant="filled">
            <TabsTrigger value="signin">Sign in</TabsTrigger>
            <TabsTrigger value="signup">Sign up</TabsTrigger>
          </TabsList>
          <LoginTabPanel
            value="signin"
            onSubmit={(event) => {
              event.preventDefault();
              void onSignIn();
            }}
          >
            <LoginField>
              <Label htmlFor="email">Email</Label>
              <Input
                id="email"
                type="email"
                autoComplete="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
              />
            </LoginField>
            <LoginField>
              <Label htmlFor="password">Password</Label>
              <Input
                id="password"
                type="password"
                autoComplete="current-password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
              />
            </LoginField>
            {error ? <LoginError>{error}</LoginError> : null}
            <LoginActions>
              <Button type="submit" disabled={busy}>
                Sign in
              </Button>
              {passkeysAvailable() ? (
                <Button
                  type="button"
                  variant="outline"
                  disabled={busy}
                  onClick={() => void onPasskey()}
                >
                  <KeyRound aria-hidden /> Use a passkey
                </Button>
              ) : null}
              <LoginActionsSecondaryLink to="/forgot-password">
                Forgot password?
              </LoginActionsSecondaryLink>
            </LoginActions>
          </LoginTabPanel>
          <LoginTabPanel
            value="signup"
            onSubmit={(event) => {
              event.preventDefault();
              void onSignUp();
            }}
          >
            <LoginField>
              <Label htmlFor="email2">Email</Label>
              <Input
                id="email2"
                type="email"
                autoComplete="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
              />
            </LoginField>
            <LoginField>
              <Label htmlFor="password2">Password</Label>
              <Input
                id="password2"
                type="password"
                autoComplete="new-password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
              />
            </LoginField>
            {error ? <LoginError>{error}</LoginError> : null}
            <LoginActions>
              <Button type="submit" disabled={busy}>
                Create account
              </Button>
            </LoginActions>
          </LoginTabPanel>
        </Tabs>
        {captcha}
        <LoginFooterLink />
      </LoginLayout>
    </SignInShell>
  );
}
