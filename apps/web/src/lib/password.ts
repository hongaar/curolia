import { supabase } from "@/lib/supabase";

/** Supabase's own minimum. */
const MIN_LENGTH = 6;

/** What is wrong with a newly chosen password, or `null`. */
export function newPasswordProblem(
  password: string,
  confirmPassword: string,
): string | null {
  if (password.length < MIN_LENGTH) {
    return `Password must be at least ${MIN_LENGTH} characters.`;
  }
  if (password !== confirmPassword) return "Passwords do not match.";
  return null;
}

const messages: Record<string, string> = {
  current_password_invalid: "Your current password is not correct.",
  current_password_required: "Enter your current password.",
  same_password: "Choose a password that differs from your current one.",
  weak_password: "This password is too easy to guess. Choose a longer one.",
  over_request_rate_limit:
    "Too many attempts. Please try again in a few minutes.",
};

export type PasswordChange = {
  currentPassword: string;
  newPassword: string;
  confirmPassword: string;
};

/**
 * Changes the password of the signed-in person. Returns what to tell them when it did not work,
 * or `null`. Supabase checks the current password, but only when the project's setting for that
 * is on, which the deploy workflows take care of; the local stack accepts any.
 */
export async function changePassword({
  currentPassword,
  newPassword,
  confirmPassword,
}: PasswordChange): Promise<string | null> {
  if (!currentPassword) return messages.current_password_required;
  const problem = newPasswordProblem(newPassword, confirmPassword);
  if (problem) return problem;
  const { error } = await supabase.auth.updateUser({
    password: newPassword,
    current_password: currentPassword,
  });
  if (!error) return null;
  return (
    messages[error.code ?? ""] ??
    "We couldn't change your password. Please try again."
  );
}
