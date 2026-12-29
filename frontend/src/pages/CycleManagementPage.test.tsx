import { fireEvent, render, screen, within } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { api } from "@/services/api";
import { CycleManagementPage } from "@/pages/cycles/CycleManagementPage";

vi.mock("@/services/api", async (importOriginal) => {
  const original = await importOriginal<typeof import("@/services/api")>();
  return { ...original, api: vi.fn() };
});

const apiMock = vi.mocked(api);
const cycle = {
  id: 5,
  name: "Midyear",
  description: "",
  status: "LAUNCHED" as const,
  schedule: {
    periodStart: "2026-09-01",
    periodEnd: "2026-11-30",
    goalSettingEnd: "2027-01-05",
    selfReviewEnd: "2027-01-10",
    l1ReviewEnd: "2027-01-15",
    l2ReviewEnd: "2027-01-20",
    l3ReviewEnd: "2027-01-25",
  },
  version: 1,
  progressPercent: 0,
  releaseReady: false,
};

beforeEach(() => {
  vi.resetAllMocks();
  apiMock.mockImplementation(async (path) => {
    if (path.startsWith("/cycles?")) {
      return { items: [cycle], page: 0, size: 20, total: 1 } as never;
    }
    if (path === "/cycles/5/progress") {
      return {
        counts: { NOT_STARTED: 1 },
        percentComplete: 0,
        overdue: [],
        skipped: [],
        reopenable: [],
      } as never;
    }
    throw new Error(`Unexpected API request: ${path}`);
  });
});

describe("cycle deadline extensions", () => {
  it("uses the current deadlines as minimum selectable dates and explains cascading", async () => {
    render(
      <MemoryRouter>
        <CycleManagementPage
          authorities={[
            "CYCLES:VIEW",
            "CYCLE_PROGRESS:VIEW",
            "CYCLE_PROGRESS:EXTEND",
          ]}
        />
      </MemoryRouter>,
    );

    const goalDate = await screen.findByLabelText("New goal-setting deadline");
    const stageDate = await screen.findByLabelText("New stage deadline");
    expect(goalDate).toHaveAttribute("max", "9999-12-31");
    expect(goalDate).toHaveAttribute("min", cycle.schedule.goalSettingEnd);
    expect(stageDate).toHaveAttribute("max", "9999-12-31");
    expect(stageDate).toHaveAttribute("min", cycle.schedule.selfReviewEnd);
    expect(
      screen.getByText(
        /moves every later deadline forward by the same number of days/i,
      ),
    ).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText("Review stage"), {
      target: { value: "L1" },
    });

    expect(stageDate).toHaveAttribute("min", cycle.schedule.l1ReviewEnd);
  });

  it("only launches a cycle after the in-app confirmation is accepted", async () => {
    const draftCycle = { ...cycle, status: "DRAFT" as const };
    const launchPlan = { included: [], skipped: [], errors: [] };
    let launchCalls = 0;
    apiMock.mockImplementation(async (path) => {
      if (path.startsWith("/cycles?")) {
        return { items: [draftCycle], page: 0, size: 20, total: 1 } as never;
      }
      if (path === "/cycles/5/progress") {
        return {
          counts: { NOT_STARTED: 1 },
          percentComplete: 0,
          overdue: [],
          skipped: [],
          reopenable: [],
        } as never;
      }
      if (path === "/cycles/5/launch-preview") return launchPlan as never;
      if (path === "/cycles/5/launch") {
        launchCalls += 1;
        return launchPlan as never;
      }
      throw new Error(`Unexpected API request: ${path}`);
    });

    render(
      <MemoryRouter>
        <CycleManagementPage authorities={["CYCLES:VIEW", "CYCLES:LAUNCH"]} />
      </MemoryRouter>,
    );

    fireEvent.click(
      await screen.findByRole("button", { name: "Preview launch" }),
    );
    fireEvent.click(
      await screen.findByRole("button", { name: "Launch cycle" }),
    );
    const confirmation = await screen.findByRole("alertdialog", {
      name: "Launch cycle?",
    });
    expect(launchCalls).toBe(0);
    fireEvent.click(
      within(confirmation).getByRole("button", { name: "Cancel" }),
    );
    expect(launchCalls).toBe(0);

    fireEvent.click(screen.getByRole("button", { name: "Launch cycle" }));
    const acceptedConfirmation = await screen.findByRole("alertdialog", {
      name: "Launch cycle?",
    });
    fireEvent.click(
      within(acceptedConfirmation).getByRole("button", {
        name: "Launch cycle",
      }),
    );
    expect(await screen.findByText("Cycle launched.")).toBeInTheDocument();
    expect(launchCalls).toBe(1);
  });
});

describe("reviewer assignment options", () => {
  it("offers active non-CEO L1/L2 choices and CEO-only L3 choices", async () => {
    const draftCycle = { ...cycle, status: "DRAFT" as const };
    apiMock.mockImplementation(async (path) => {
      if (path.startsWith("/cycles?")) {
        return { items: [draftCycle], page: 0, size: 20, total: 1 } as never;
      }
      if (path.startsWith("/cycles/5/reviewers?")) {
        return {
          items: [
            {
              employeeId: 20,
              employeeCode: "E020",
              employeeName: "Employee",
              l1Code: "E021",
              l2Code: "E022",
              l3Code: "E023",
            },
          ],
          page: 0,
          size: 20,
          total: 1,
        } as never;
      }
      if (path.startsWith("/employees?")) {
        return {
          items: [
            {
              id: 20,
              employeeCode: "E020",
              firstName: "Employee",
              lastName: "Subject",
              designationCode: "ANALYST",
            },
            {
              id: 21,
              employeeCode: "E021",
              firstName: "Active",
              lastName: "Manager",
              designationCode: "MANAGER",
            },
            {
              id: 22,
              employeeCode: "E022",
              firstName: "Active",
              lastName: "Director",
              designationCode: "MANAGER",
            },
            {
              id: 23,
              employeeCode: "E023",
              firstName: "Chief",
              lastName: "Executive",
              designationCode: "DIRECTOR",
            },
          ],
          page: 0,
          size: 100,
          total: 4,
        } as never;
      }
      throw new Error(`Unexpected API request: ${path}`);
    });

    render(
      <MemoryRouter>
        <CycleManagementPage
          authorities={[
            "CYCLES:VIEW",
            "REVIEWER_ASSIGNMENT:VIEW",
            "REVIEWER_ASSIGNMENT:EDIT",
          ]}
        />
      </MemoryRouter>,
    );

    const l1 = await screen.findByRole("combobox", {
      name: "L1 reviewer for E020",
    });
    const l2 = screen.getByRole("combobox", {
      name: "L2 reviewer for E020",
    });
    const l3 = screen.getByRole("combobox", {
      name: "L3 reviewer for E020",
    });

    expect(
      within(l1).getByRole("option", { name: /E021/ }),
    ).toBeInTheDocument();
    expect(within(l1).queryByRole("option", { name: /E023/ })).toBeNull();
    expect(within(l2).queryByRole("option", { name: /E023/ })).toBeNull();
    expect(
      within(l3).getByRole("option", { name: /E023/ }),
    ).toBeInTheDocument();
    expect(within(l3).queryByRole("option", { name: /E021/ })).toBeNull();
    expect(
      apiMock.mock.calls.some(([path]) => path.includes("status=ACTIVE")),
    ).toBe(true);
  });
});

describe("cycle result release", () => {
  it("keeps Release disabled until the backend reports every review is complete", async () => {
    render(
      <MemoryRouter>
        <CycleManagementPage authorities={["CYCLES:VIEW", "CYCLES:RELEASE"]} />
      </MemoryRouter>,
    );

    expect(
      await screen.findByRole("button", { name: "Release" }),
    ).toBeDisabled();
    expect(
      apiMock.mock.calls.some(([path]) => path === "/cycles/5/release"),
    ).toBe(false);
  });

  it("releases a ready cycle without any partial-release option", async () => {
    const readyCycle = { ...cycle, releaseReady: true };
    apiMock.mockImplementation(async (path) => {
      if (path.startsWith("/cycles?")) {
        return { items: [readyCycle], page: 0, size: 20, total: 1 } as never;
      }
      if (path === "/cycles/5/progress") {
        return {
          counts: { L3_SUBMITTED: 1 },
          percentComplete: 100,
          overdue: [],
          skipped: [],
          reopenable: [],
        } as never;
      }
      if (path === "/cycles/5/release") return undefined as never;
      throw new Error(`Unexpected API request: ${path}`);
    });

    render(
      <MemoryRouter>
        <CycleManagementPage authorities={["CYCLES:VIEW", "CYCLES:RELEASE"]} />
      </MemoryRouter>,
    );

    fireEvent.click(await screen.findByRole("button", { name: "Release" }));
    const confirmation = await screen.findByRole("alertdialog", {
      name: "Release cycle?",
    });
    fireEvent.click(
      within(confirmation).getByRole("button", { name: "Release cycle" }),
    );

    expect(await screen.findByText("Cycle released.")).toBeInTheDocument();
    expect(apiMock).toHaveBeenCalledWith("/cycles/5/release", {
      method: "POST",
    });
  });
});
