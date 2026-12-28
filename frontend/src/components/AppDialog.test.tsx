import { useState } from "react";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { AppDialog, useAppDialog } from "@/components/AppDialog";

function DialogFixture() {
  const [result, setResult] = useState("");
  const { dialog, confirm, showMessage, resolveDialog } = useAppDialog();

  return (
    <>
      <button
        type="button"
        onClick={async () =>
          setResult(
            (await confirm({
              title: "Archive cycle?",
              message: "This action cannot be undone.",
              tone: "warning",
              confirmText: "Archive",
            }))
              ? "confirmed"
              : "cancelled",
          )
        }
      >
        Open confirmation
      </button>
      <button
        type="button"
        onClick={() =>
          void showMessage({
            title: "Saved",
            message: "Your changes were saved.",
            tone: "success",
          }).then(() => setResult("acknowledged"))
        }
      >
        Open message
      </button>
      <output>{result}</output>
      <AppDialog dialog={dialog} onResolve={resolveDialog} />
    </>
  );
}

describe("AppDialog", () => {
  it("supports accessible confirmation, focus trapping, and cancellation", async () => {
    render(<DialogFixture />);
    const trigger = screen.getByRole("button", { name: "Open confirmation" });
    trigger.focus();
    fireEvent.click(trigger);

    expect(
      await screen.findByRole("alertdialog", { name: "Archive cycle?" }),
    ).toBeInTheDocument();
    const archive = screen.getByRole("button", { name: "Archive" });
    expect(archive).toHaveFocus();
    fireEvent.keyDown(archive, { key: "Tab" });
    expect(screen.getByRole("button", { name: "Cancel" })).toHaveFocus();

    fireEvent.click(screen.getByRole("button", { name: "Cancel" }));
    await waitFor(() =>
      expect(screen.getByText("cancelled")).toBeInTheDocument(),
    );
    expect(trigger).toHaveFocus();
  });

  it("shows a themed success message with an OK action", async () => {
    render(<DialogFixture />);
    fireEvent.click(screen.getByRole("button", { name: "Open message" }));

    expect(await screen.findByRole("dialog", { name: "Saved" })).toHaveClass(
      "app-dialog-success",
    );
    fireEvent.click(screen.getByRole("button", { name: "OK" }));
    await waitFor(() =>
      expect(screen.getByText("acknowledged")).toBeInTheDocument(),
    );
  });
});
