// @vitest-environment jsdom
import {
  cleanup,
  fireEvent,
  render,
  screen,
  waitFor,
} from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { ReportDialog } from "./report-dialog";

const { rpc, block } = vi.hoisted(() => ({ rpc: vi.fn(), block: vi.fn() }));

vi.mock("@/lib/supabase", () => ({ supabase: { rpc } }));
vi.mock("@/hooks/use-block-profile", () => ({
  useBlockProfile: () => ({ block }),
}));

const person = { id: "user-2", name: "Sam" };

function renderDialog(withPerson = true) {
  const onOpenChange = vi.fn();
  render(
    <ReportDialog
      target={{
        type: "comment",
        id: "comment-1",
        person: withPerson ? person : null,
      }}
      open
      onOpenChange={onOpenChange}
    />,
  );
  return onOpenChange;
}

describe("ReportDialog", () => {
  afterEach(() => {
    cleanup();
    vi.resetAllMocks();
  });

  it("sends the reason and the note once a reason is chosen", async () => {
    rpc.mockResolvedValue({ error: null });
    const onOpenChange = renderDialog();
    const send = screen.getByRole("button", { name: "Send report" });
    expect(send).toBeDisabled();

    fireEvent.click(
      screen.getByRole("radio", { name: "Harassment or threats" }),
    );
    fireEvent.change(screen.getByRole("textbox"), {
      target: { value: "About me" },
    });
    fireEvent.click(send);

    await waitFor(() => expect(onOpenChange).toHaveBeenCalledWith(false));
    expect(rpc).toHaveBeenCalledWith("report_content", {
      p_target_type: "comment",
      p_target_id: "comment-1",
      p_reason: "harassment",
      p_details: "About me",
    });
    expect(block).not.toHaveBeenCalled();
  });

  it("blocks the person too when asked", async () => {
    rpc.mockResolvedValue({ error: null });
    renderDialog();
    fireEvent.click(screen.getByRole("radio", { name: "Something else" }));
    fireEvent.click(screen.getByRole("switch"));
    fireEvent.click(screen.getByRole("button", { name: "Send report" }));
    await waitFor(() => expect(block).toHaveBeenCalledWith(person));
  });

  it("stays open and blocks nobody when the report is refused", async () => {
    rpc.mockResolvedValue({ error: { message: "Try again tomorrow." } });
    const onOpenChange = renderDialog();
    fireEvent.click(screen.getByRole("radio", { name: "Spam or misleading" }));
    fireEvent.click(screen.getByRole("switch"));
    const send = screen.getByRole("button", { name: "Send report" });
    fireEvent.click(send);
    await waitFor(() => expect(send).toBeEnabled());
    expect(onOpenChange).not.toHaveBeenCalled();
    expect(block).not.toHaveBeenCalled();
  });

  it("has nobody to block for a visitor's comment", () => {
    renderDialog(false);
    expect(screen.queryByRole("switch")).toBeNull();
  });
});
