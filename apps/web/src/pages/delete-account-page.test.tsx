// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { afterEach, describe, expect, it, vi } from "vitest";
import { DeleteAccountForm } from "./delete-account-page";

vi.mock("@/lib/supabase", () => ({ supabase: {} }));
vi.mock("@/providers/auth-provider", () => ({ useAuth: () => ({}) }));
vi.mock("@/components/layout/page-back-button", () => ({
  PageBackButton: () => null,
}));

const summary = {
  maps: [
    { name: "Italy", emoji: "🍝", pins: 12, photos: 30, members: 0 },
    { name: "Family", emoji: null, pins: 3, photos: 1, members: 2 },
  ],
  joined_maps: 1,
  pins_elsewhere: 4,
  comments: 1,
};

function renderForm(onDelete = vi.fn(async () => null as string | null)) {
  render(
    <MemoryRouter>
      <DeleteAccountForm
        summary={summary}
        email="anna@example.com"
        onDelete={onDelete}
      />
    </MemoryRouter>,
  );
  return onDelete;
}

describe("DeleteAccountForm", () => {
  afterEach(cleanup);

  it("says what goes and what stays", () => {
    renderForm();
    expect(screen.getByText("🍝 Italy")).toBeInTheDocument();
    expect(
      screen.getByText("3 pins, 1 photo, shared with 2 people"),
    ).toBeInTheDocument();
    expect(
      screen.getByText("A shared map is deleted for everyone"),
    ).toBeInTheDocument();
    expect(screen.getByText(/The 4 pins you added there/)).toBeInTheDocument();
    expect(
      screen.getByText(/Your 1 comment there is deleted/),
    ).toBeInTheDocument();
  });

  it("deletes only after the person typed their own address", () => {
    const onDelete = renderForm();
    const button = screen.getByRole("button", {
      name: "Delete my account for good",
    });
    const field = screen.getByLabelText("Type your email address to confirm");
    expect(button).toBeDisabled();

    fireEvent.change(field, { target: { value: "ben@example.com" } });
    expect(button).toBeDisabled();

    fireEvent.change(field, { target: { value: "Anna@example.com " } });
    expect(button).toBeEnabled();
    fireEvent.click(button);
    expect(onDelete).toHaveBeenCalledTimes(1);
  });

  it("says so when it did not work, and lets the person try again", async () => {
    renderForm(vi.fn(async () => "We couldn't delete your account."));
    fireEvent.change(
      screen.getByLabelText("Type your email address to confirm"),
      { target: { value: "anna@example.com" } },
    );
    fireEvent.click(
      screen.getByRole("button", { name: "Delete my account for good" }),
    );
    expect(
      await screen.findByText("We couldn't delete your account."),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: "Delete my account for good" }),
    ).toBeEnabled();
  });
});
