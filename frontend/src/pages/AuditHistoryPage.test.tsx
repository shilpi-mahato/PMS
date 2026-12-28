import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { api } from "@/services/api";
import { AuditHistoryPage } from "@/pages/WorkflowPages";

vi.mock("@/services/api", async (importOriginal) => {
  const original = await importOriginal<typeof import("@/services/api")>();
  return { ...original, api: vi.fn() };
});

const apiMock = vi.mocked(api);

beforeEach(() => {
  vi.resetAllMocks();
  apiMock.mockImplementation(
    async () =>
      ({
        items: [
          {
            id: 1,
            performedAt: "2026-12-28T12:00:00Z",
            actor: "Admin",
            action: "CREATE",
            entityType: "Cycle",
            entityId: "1",
            description: "Created a cycle",
          },
        ],
        page: 0,
        size: 20,
        total: 1,
      }) as never,
  );
});

describe("Audit history", () => {
  it("hides pagination when the result fits on one page", async () => {
    render(
      <MemoryRouter>
        <AuditHistoryPage />
      </MemoryRouter>,
    );

    expect(await screen.findByText("Created a cycle")).toBeInTheDocument();
    expect(
      screen.queryByRole("button", { name: "Previous" }),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByRole("button", { name: "Next" }),
    ).not.toBeInTheDocument();
  });
});
