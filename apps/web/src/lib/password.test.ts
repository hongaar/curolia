import { afterEach, describe, expect, it, vi } from "vitest";

const { updateUser } = vi.hoisted(() => ({ updateUser: vi.fn() }));
vi.mock("@/lib/supabase", () => ({ supabase: { auth: { updateUser } } }));

import { changePassword } from "./password";

const change = {
  currentPassword: "old-password",
  newPassword: "new-password",
  confirmPassword: "new-password",
};

describe("changePassword", () => {
  afterEach(() => vi.resetAllMocks());

  it("sends the current password along, for the server to check", async () => {
    updateUser.mockResolvedValue({ error: null });
    expect(await changePassword(change)).toBeNull();
    expect(updateUser).toHaveBeenCalledExactlyOnceWith({
      password: "new-password",
      current_password: "old-password",
    });
  });

  it.each([
    [{ currentPassword: "" }, "Enter your current password."],
    [
      { newPassword: "short", confirmPassword: "short" },
      "Password must be at least 6 characters.",
    ],
    [{ confirmPassword: "other-password" }, "Passwords do not match."],
  ])("asks the server nothing for %j", async (input, message) => {
    expect(await changePassword({ ...change, ...input })).toBe(message);
    expect(updateUser).not.toHaveBeenCalled();
  });

  it.each([
    ["current_password_invalid", "Your current password is not correct."],
    ["same_password", "Choose a password that differs from your current one."],
    [undefined, "We couldn't change your password. Please try again."],
  ])(
    "explains the server's refusal %s in our own words",
    async (code, text) => {
      updateUser.mockResolvedValue({
        error: Object.assign(new Error("technical"), { code }),
      });
      expect(await changePassword(change)).toBe(text);
    },
  );
});
