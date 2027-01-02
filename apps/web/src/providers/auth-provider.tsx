/* eslint-disable react-refresh/only-export-components -- Provider module also exports storage helpers and useAuth */
import { clearPhotoUrlCache } from "@curolia/storage";
import { enableNativePushIfEligible } from "@/lib/native-push";
import { supabase } from "@/lib/supabase";
import { notePasswordSignIn } from "@/lib/passkey-offer";
import { passkeyErrorMessage } from "@/lib/passkeys";
import type { Session, User } from "@supabase/supabase-js";
import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from "react";

type AuthContextValue = {
  user: User | null;
  session: Session | null;
  loading: boolean;
  signIn: (
    email: string,
    password: string,
    captchaToken: string | undefined,
  ) => Promise<{ error: Error | null }>;
  signInWithPasskey: (
    captchaToken: string | undefined,
  ) => Promise<{ error: Error | null }>;
  signUp: (
    email: string,
    password: string,
    captchaToken: string | undefined,
  ) => Promise<{ error: Error | null }>;
  resetPassword: (
    email: string,
    captchaToken: string | undefined,
  ) => Promise<{ error: Error | null }>;
  /** Signs in with the one-time token of an emailed link. */
  redeemEmailLink: (
    token: string,
    type: "email" | "recovery",
  ) => Promise<"ok" | "invalid" | "failed">;
  updatePassword: (password: string) => Promise<{ error: Error | null }>;
  signOut: () => Promise<void>;
};

function authRedirectUrl(path: string): string {
  return `${window.location.origin}${path}`;
}

const AuthContext = createContext<AuthContextValue | null>(null);

const ACTIVE_JOURNAL_KEY = "map:activeMapId";

/** Cleared after ProtectedLayout reads it — skips `next=` on post-sign-out login redirect. */
let skipLoginNextRedirect = false;

export function consumeSkipLoginNextRedirect(): boolean {
  if (!skipLoginNextRedirect) return false;
  skipLoginNextRedirect = false;
  return true;
}

export function getStoredActiveMapId(): string | null {
  try {
    return localStorage.getItem(ACTIVE_JOURNAL_KEY);
  } catch {
    return null;
  }
}

export function setStoredActiveMapId(id: string | null) {
  try {
    if (id) localStorage.setItem(ACTIVE_JOURNAL_KEY, id);
    else localStorage.removeItem(ACTIVE_JOURNAL_KEY);
  } catch {
    /* ignore */
  }
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [session, setSession] = useState<Session | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let cancelled = false;
    void supabase.auth.getSession().then(({ data }) => {
      if (!cancelled) {
        setSession(data.session);
        void enableNativePushIfEligible(data.session?.user.id ?? null).catch(
          (error: unknown) => {
            console.error("Failed to initialize native push", error);
          },
        );
        setLoading(false);
      }
    });
    const {
      data: { subscription },
    } = supabase.auth.onAuthStateChange((_event, next) => {
      setSession(next);
      void enableNativePushIfEligible(next?.user.id ?? null).catch(
        (error: unknown) => {
          console.error("Failed to initialize native push", error);
        },
      );
    });
    return () => {
      cancelled = true;
      subscription.unsubscribe();
    };
  }, []);

  const signIn = useCallback(
    async (
      email: string,
      password: string,
      captchaToken: string | undefined,
    ) => {
      const { error } = await supabase.auth.signInWithPassword({
        email,
        password,
        options: { captchaToken },
      });
      if (!error) notePasswordSignIn();
      return { error: error as Error | null };
    },
    [],
  );

  const signInWithPasskey = useCallback(
    async (captchaToken: string | undefined) => {
      const { error } = await supabase.auth.signInWithPasskey({
        options: { captchaToken },
      });
      const message = error && passkeyErrorMessage(error, "signIn");
      return { error: message ? new Error(message) : null };
    },
    [],
  );

  const signUp = useCallback(
    async (
      email: string,
      password: string,
      captchaToken: string | undefined,
    ) => {
      const { data, error } = await supabase.auth.signUp({
        email,
        password,
        options: {
          captchaToken,
          // The sign-up form only sends once the terms are agreed to; this keeps when.
          data: { terms_accepted_at: new Date().toISOString() },
        },
      });
      // Without a session the person still has to confirm their email address.
      if (data.session) notePasswordSignIn();
      return { error: error as Error | null };
    },
    [],
  );

  const resetPassword = useCallback(
    async (email: string, captchaToken: string | undefined) => {
      const { error } = await supabase.auth.resetPasswordForEmail(email, {
        redirectTo: authRedirectUrl("/reset-password"),
        captchaToken,
      });
      return { error: error as Error | null };
    },
    [],
  );

  const redeemEmailLink = useCallback(
    async (token: string, type: "email" | "recovery") => {
      const { error } = await supabase.auth.verifyOtp({
        token_hash: token,
        type,
      });
      if (!error) return "ok";
      return error.code === "otp_expired" ? "invalid" : "failed";
    },
    [],
  );

  const updatePassword = useCallback(async (password: string) => {
    const { error } = await supabase.auth.updateUser({ password });
    return { error: error as Error | null };
  }, []);

  const signOut = useCallback(async () => {
    skipLoginNextRedirect = true;
    setStoredActiveMapId(null);
    clearPhotoUrlCache();
    await supabase.auth.signOut();
  }, []);

  const value = useMemo<AuthContextValue>(
    () => ({
      user: session?.user ?? null,
      session,
      loading,
      signIn,
      signInWithPasskey,
      signUp,
      resetPassword,
      redeemEmailLink,
      updatePassword,
      signOut,
    }),
    [
      session,
      loading,
      signIn,
      signInWithPasskey,
      signUp,
      resetPassword,
      redeemEmailLink,
      updatePassword,
      signOut,
    ],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error("useAuth must be used within AuthProvider");
  return ctx;
}
