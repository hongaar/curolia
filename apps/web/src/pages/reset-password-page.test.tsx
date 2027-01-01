// @vitest-environment jsdom
import {
  cleanup,
  fireEvent,
  render,
  screen,
  waitFor,
} from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { afterEach, describe, expect, it, vi } from "vitest";
import { ResetPasswordPage } from "./reset-password-page";

const auth = vi.hoisted(() => ({
  user: null as { id: string } | null,
  loading: false,
  redeemEmailLink: vi.fn(),
  updatePassword: vi.fn(),
  signOut: vi.fn(),
}));

vi.mock("@/lib/supabase", () => ({ supabase: {} }));
vi.mock("@/providers/auth-provider", () => ({ useAuth: () => auth }));

vi.mock("@curolia/site/pages", () => ({
  SignInShell: ({ children }: { children: React.ReactNode }) => children,
}));

function renderPage(path: string) {
  render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route path="/reset-password" element={<ResetPasswordPage />} />
        <Route path="/settings" element="Settings" />
      </Routes>
    </MemoryRouter>,
  );
}

function submit(password: string) {
  for (const label of ["New password", "Confirm password"]) {
    fireEvent.change(screen.getByLabelText(label), {
      target: { value: password },
    });
  }
  fireEvent.click(screen.getByRole("button", { name: "Update password" }));
}

describe("ResetPasswordPage", () => {
  afterEach(() => {
    cleanup();
    vi.resetAllMocks();
    auth.user = null;
  });

  it("uses the emailed link only once, even when the first password is refused", async () => {
    auth.redeemEmailLink.mockResolvedValue("ok");
    auth.updatePassword.mockResolvedValue({ error: new Error("Too weak") });
    renderPage("/reset-password#token=abc");
    expect(auth.redeemEmailLink).not.toHaveBeenCalled();

    submit("password-1");
    await screen.findByText("Too weak");
    submit("password-2");
    await waitFor(() => expect(auth.updatePassword).toHaveBeenCalledTimes(2));
    expect(auth.redeemEmailLink).toHaveBeenCalledExactlyOnceWith(
      "abc",
      "recovery",
    );
  });

  it("offers a new link when this one has expired", async () => {
    auth.redeemEmailLink.mockResolvedValue("invalid");
    renderPage("/reset-password#token=abc");
    submit("password-1");
    await screen.findByText("Request a new link");
    expect(auth.updatePassword).not.toHaveBeenCalled();
  });

  it("sends a signed-in person without a link to the settings", () => {
    auth.user = { id: "user-1" };
    renderPage("/reset-password");
    expect(screen.getByText("Settings")).toBeInTheDocument();
  });
});
