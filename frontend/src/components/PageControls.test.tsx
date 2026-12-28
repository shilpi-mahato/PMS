import { render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { PageControls } from "@/components/PageControls";

describe("PageControls", () => {
  it("hides pagination when the result fits on one page", () => {
    render(<PageControls page={0} size={20} total={20} onPage={vi.fn()} />);

    expect(screen.queryByText(/items · Page/)).not.toBeInTheDocument();
  });

  it("disables boundary navigation without marking it as loading", () => {
    render(<PageControls page={0} size={20} total={41} onPage={vi.fn()} />);

    const previous = screen.getByRole("button", { name: "Previous" });
    expect(previous).toBeDisabled();
    expect(previous).not.toHaveClass("is-loading");
    expect(screen.getByText("41 items · Page 1 of 3")).toBeInTheDocument();
  });

  it("marks controls as loading only while a request is running", () => {
    render(
      <PageControls page={1} size={20} total={41} onPage={vi.fn()} loading />,
    );

    expect(screen.getByRole("button", { name: "Previous" })).toHaveClass(
      "is-loading",
    );
    expect(screen.getByRole("button", { name: "Next" })).toHaveClass(
      "is-loading",
    );
  });
});
