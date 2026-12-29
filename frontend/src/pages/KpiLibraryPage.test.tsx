import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { KpiLibraryPage } from "@/pages/kpis/KpiLibraryPage";
import {
  decideCustomKpiRequest,
  listPendingCustomKpiRequests,
} from "@/services/customKpiRequestService";
import { listCategories, listCategoryKpis } from "@/services/kpiService";
import { listDepartments } from "@/services/organizationService";

vi.mock("@/services/customKpiRequestService", () => ({
  decideCustomKpiRequest: vi.fn(),
  listPendingCustomKpiRequests: vi.fn(),
}));
vi.mock("@/services/kpiService", () => ({
  listCategories: vi.fn(),
  listCategoryKpis: vi.fn(),
  saveCategory: vi.fn(),
  saveKpi: vi.fn(),
  setLibraryItemActive: vi.fn(),
}));
vi.mock("@/services/organizationService", () => ({
  listDepartments: vi.fn(),
}));

const customRequest = {
  id: 64,
  employeeCycleId: 21,
  cycleName: "FY 2027",
  employeeCode: "E021",
  employeeName: "Alex Employee",
  proposedName: "On-Time Delivery",
  proposedDescription: "Deliver agreed work on schedule.",
  suggestedCategory: "Delivery",
  measurementCriteria: "At least 95 percent on time.",
  justification: "The current KPI list does not cover this work.",
  status: "PENDING" as const,
  reviewComment: null,
  kpiId: null,
  resolvedCategory: null,
  availableCategories: [{ id: 11, name: "Delivery" }],
};

beforeEach(() => {
  vi.resetAllMocks();
  vi.mocked(listDepartments).mockResolvedValue([
    { id: 7, name: "Engineering" },
  ]);
  vi.mocked(listCategories).mockResolvedValue({
    items: [],
    page: 0,
    size: 20,
    total: 0,
  });
  vi.mocked(listCategoryKpis).mockResolvedValue({
    items: [],
    page: 0,
    size: 20,
    total: 0,
  });
  vi.mocked(listPendingCustomKpiRequests).mockResolvedValue([customRequest]);
});

describe("KPI library custom request queue", () => {
  it("allows HR to choose a category, comment, and approve a custom KPI request", async () => {
    render(
      <MemoryRouter>
        <KpiLibraryPage
          authorities={[
            "KPI_LIBRARY:VIEW",
            "KPI_REQUESTS:VIEW",
            "KPI_REQUESTS:APPROVE",
          ]}
        />
      </MemoryRouter>,
    );

    expect(
      await screen.findByText("On-Time Delivery · Alex Employee"),
    ).toBeTruthy();
    fireEvent.change(screen.getByLabelText("Category for On-Time Delivery"), {
      target: { value: "11" },
    });
    fireEvent.change(screen.getByLabelText("Review comment"), {
      target: { value: "Approved for this cycle" },
    });
    fireEvent.click(screen.getByRole("button", { name: "Approve" }));

    await waitFor(() =>
      expect(decideCustomKpiRequest).toHaveBeenCalledWith(64, {
        approve: true,
        categoryId: 11,
        comment: "Approved for this cycle",
      }),
    );
    expect(
      await screen.findByText("Custom KPI request approved."),
    ).toBeTruthy();
  });

  it("does not expose the HR request queue without its view authority", () => {
    render(
      <MemoryRouter>
        <KpiLibraryPage authorities={["KPI_LIBRARY:VIEW"]} />
      </MemoryRouter>,
    );

    expect(screen.queryByText("Custom KPI requests")).toBeNull();
    expect(listPendingCustomKpiRequests).not.toHaveBeenCalled();
  });
});
