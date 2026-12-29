import {
  act,
  fireEvent,
  render,
  screen,
  waitFor,
} from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { api } from "@/services/api";
import { AppraisalWorkspace } from "@/pages/WorkflowPages";

vi.mock("@/services/api", async (importOriginal) => {
  const original = await importOriginal<typeof import("@/services/api")>();
  return { ...original, api: vi.fn() };
});

const apiMock = vi.mocked(api);
function mockAppraisalApi(
  handler: (path: string, init?: RequestInit) => Promise<unknown>,
) {
  apiMock.mockImplementation(async (path, init) => {
    if (
      path.includes("/custom-kpi-categories") ||
      path.includes("/custom-kpi-requests")
    ) {
      return [] as never;
    }
    return (await handler(path, init)) as never;
  });
}

const appraisal = {
  id: 1,
  cycle: "Technical E2E cycle",
  employeeCode: "EMP005",
  employeeName: "Shilpi Mahato",
  progress: "RELEASED",
  stage: "SELF" as const,
  dueDate: "2027-01-10",
  goalSettingOpen: false,
};
const releasedView = {
  id: 1,
  cycle: appraisal.cycle,
  employeeCode: appraisal.employeeCode,
  employeeName: appraisal.employeeName,
  progress: "RELEASED",
  finalRating: 4.15,
  deadlines: {
    SELF: "2027-01-02",
    L1: "2027-01-04",
    L2: "2027-01-06",
    L3: "2027-01-08",
  },
  kpis: [],
  evaluations: [
    {
      stage: "SELF" as const,
      status: "SUBMITTED",
      score: 3.75,
      draftOverallScore: null,
      comments: "Self review",
      scoringMethod: null,
      version: 1,
      ratings: [],
    },
    ...(["L1", "L2", "L3"] as const).map((stage, index) => ({
      stage,
      status: "SUBMITTED",
      score: [4.5, 4, 4.25][index],
      draftOverallScore: null,
      comments: `${stage} feedback`,
      scoringMethod: stage === "L3" ? ("KPI_WISE" as const) : null,
      version: 1,
      ratings: [],
    })),
  ],
  myStage: "SELF" as const,
  editable: false,
  goalSettingOpen: false,
};
const l3Item = { ...appraisal, stage: "L3" as const, progress: "IN_PROGRESS" };
const editableL3View = {
  ...releasedView,
  progress: "IN_PROGRESS",
  finalRating: null,
  myStage: "L3" as const,
  kpis: [
    {
      id: 21,
      category: "Delivery",
      weightage: 100,
      name: "On-time delivery",
      description: "Deliver agreed work on schedule.",
      target: "95%",
      additional: false,
    },
  ],
  evaluations: [
    {
      stage: "L3" as const,
      status: "DRAFT",
      score: null,
      draftOverallScore: null,
      comments: "",
      scoringMethod: null,
      version: 2,
      ratings: [{ kpiId: 21, rating: 3, comment: "Existing KPI comment" }],
    },
  ],
  editable: true,
};

beforeEach(() => {
  vi.resetAllMocks();
  mockAppraisalApi(async (path) => {
    if (path === "/my/appraisals/1") return releasedView as never;
    if (path.startsWith("/my/appraisals?")) {
      return {
        items: [appraisal],
        page: 0,
        size: 20,
        total: 1,
      } as never;
    }
    throw new Error(`Unexpected API request: ${path}`);
  });
});

afterEach(() => {
  vi.restoreAllMocks();
});

describe("My appraisals", () => {
  it("keeps self-review locked through goal setting while allowing additional KPI requests", async () => {
    const goalSettingAppraisal = {
      ...appraisal,
      progress: "NOT_STARTED",
      goalSettingOpen: true,
    };
    mockAppraisalApi(async (path) => {
      if (path === "/my/appraisals/1") {
        return {
          ...releasedView,
          progress: "NOT_STARTED",
          finalRating: null,
          goalSettingOpen: true,
          editable: false,
          kpis: [
            {
              id: 21,
              category: "Delivery",
              weightage: 60,
              name: "On-time delivery",
              description: "Deliver agreed work on schedule.",
              target: "95%",
              additional: false,
            },
          ],
          evaluations: [],
        } as never;
      }
      if (path.startsWith("/my/appraisals?")) {
        return {
          items: [goalSettingAppraisal],
          page: 0,
          size: 20,
          total: 1,
        } as never;
      }
      if (path === "/my/appraisals/1/kpi-options") {
        return [
          {
            kpiId: 31,
            category: "Learning",
            name: "Coaching",
            categoryWeightage: 0,
          },
        ] as never;
      }
      throw new Error(`Unexpected API request: ${path}`);
    });

    render(
      <MemoryRouter>
        <AppraisalWorkspace
          authorities={[
            "MY_APPRAISAL:VIEW",
            "MY_APPRAISAL:CREATE",
            "MY_APPRAISAL:EDIT",
            "MY_APPRAISAL:SUBMIT",
          ]}
          mode="self"
        />
      </MemoryRouter>,
    );

    await waitFor(() =>
      expect(screen.getAllByText("Goal setting open")).toHaveLength(2),
    );
    expect(
      await screen.findByText(/Self-review opens the following day/),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: "Mark Goals Complete" }),
    ).toBeEnabled();
    expect(
      screen.getByRole("combobox", { name: "Rating (1–5)" }),
    ).toBeDisabled();
    expect(
      screen.queryByRole("button", { name: "Submit review" }),
    ).not.toBeInTheDocument();
    expect(
      await screen.findByRole("combobox", { name: "KPI" }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("option", {
        name: "Learning · Coaching · supplemental, not scored",
      }),
    ).toBeInTheDocument();
  });

  it("marks goal setting complete without making extra KPI requests mandatory", async () => {
    let completed = false;
    mockAppraisalApi(async (path, init) => {
      if (path === "/my/appraisals/1/goals-complete") {
        expect(init?.method).toBe("POST");
        completed = true;
        return undefined;
      }
      if (path === "/my/appraisals/1") {
        return {
          ...releasedView,
          progress: "NOT_STARTED",
          finalRating: null,
          goalSettingOpen: true,
          goalSettingCompleted: completed,
          editable: false,
          kpis: [],
          evaluations: [],
        } as never;
      }
      if (path.startsWith("/my/appraisals?")) {
        return { items: [appraisal], page: 0, size: 20, total: 1 } as never;
      }
      throw new Error(`Unexpected API request: ${path}`);
    });

    render(
      <MemoryRouter>
        <AppraisalWorkspace
          authorities={["MY_APPRAISAL:VIEW", "MY_APPRAISAL:EDIT"]}
          mode="self"
        />
      </MemoryRouter>,
    );

    fireEvent.click(
      await screen.findByRole("button", { name: "Mark Goals Complete" }),
    );

    expect(
      await screen.findByText("Goals marked complete."),
    ).toBeInTheDocument();
    expect(completed).toBe(true);
  });

  it("submits a separate custom KPI request and displays its HR decision history", async () => {
    apiMock.mockImplementation(async (path, init) => {
      if (path === "/my/appraisals/1") {
        return {
          ...releasedView,
          progress: "NOT_STARTED",
          finalRating: null,
          goalSettingOpen: true,
          editable: false,
          evaluations: [],
        } as never;
      }
      if (path.startsWith("/my/appraisals?")) {
        return {
          items: [{ ...appraisal, goalSettingOpen: true }],
          page: 0,
          size: 20,
          total: 1,
        } as never;
      }
      if (path === "/my/appraisals/1/kpi-options") return [] as never;
      if (path === "/my/appraisals/1/custom-kpi-categories") {
        return [{ id: 11, name: "Delivery" }] as never;
      }
      if (path === "/my/appraisals/1/custom-kpi-requests") {
        if (init?.method === "POST") return { id: 62 } as never;
        return [
          {
            id: 62,
            employeeCycleId: 1,
            cycleName: "Technical E2E cycle",
            employeeCode: "EMP005",
            employeeName: "Shilpi Mahato",
            proposedName: "On-Time Delivery",
            proposedDescription: "Deliver agreed work on schedule.",
            suggestedCategory: "Delivery",
            measurementCriteria: "At least 95 percent on time.",
            justification: "The current list does not cover this work.",
            status: "REJECTED",
            reviewComment: "Please clarify how this is measured.",
            kpiId: null,
            resolvedCategory: null,
            availableCategories: [],
          },
        ] as never;
      }
      throw new Error(`Unexpected API request: ${path}`);
    });

    render(
      <MemoryRouter>
        <AppraisalWorkspace
          authorities={["MY_APPRAISAL:VIEW", "MY_APPRAISAL:CREATE"]}
          mode="self"
        />
      </MemoryRouter>,
    );

    expect(await screen.findByText("On-Time Delivery")).toBeInTheDocument();
    expect(
      screen.getByText("Please clarify how this is measured."),
    ).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText("Proposed KPI name"), {
      target: { value: "Improve deployment reliability" },
    });
    fireEvent.change(screen.getByLabelText("Description"), {
      target: { value: "Reduce production deployment failures." },
    });
    fireEvent.change(screen.getByLabelText("Suggested category"), {
      target: { value: "Delivery" },
    });
    fireEvent.change(screen.getByLabelText("Measurement criteria"), {
      target: { value: "Maintain at least 99 percent successful deployments." },
    });
    fireEvent.change(screen.getByLabelText("Justification"), {
      target: { value: "This outcome is not covered by the available KPIs." },
    });
    fireEvent.click(
      screen.getByRole("button", { name: "Submit custom KPI request" }),
    );

    await waitFor(() => {
      const requestCall = apiMock.mock.calls.find(
        ([path, init]) =>
          path === "/my/appraisals/1/custom-kpi-requests" &&
          init?.method === "POST",
      );
      expect(requestCall).toBeDefined();
      expect(JSON.parse(requestCall?.[1]?.body as string)).toMatchObject({
        proposedName: "Improve deployment reliability",
        suggestedCategory: "Delivery",
        measurementCriteria:
          "Maintain at least 99 percent successful deployments.",
      });
    });
    expect(
      await screen.findByText("Custom KPI request submitted to HR."),
    ).toBeInTheDocument();
  });

  it("shows released final and reviewer scores from the appraisal response", async () => {
    const { container } = render(
      <MemoryRouter>
        <AppraisalWorkspace authorities={["MY_APPRAISAL:VIEW"]} mode="self" />
      </MemoryRouter>,
    );

    const result = await screen.findByRole("region", {
      name: "Released appraisal result",
    });

    expect(result).toHaveTextContent("4.15");
    expect(result).toHaveTextContent("First reviewer score");
    expect(result).toHaveTextContent("4.50");
    expect(result).toHaveTextContent("Second reviewer score");
    expect(result).toHaveTextContent("Final reviewer score");
    expect(result).toHaveTextContent("4.25");
    expect(screen.getAllByText(/Employee code EMP005/)).toHaveLength(1);
    expect(
      screen.getByRole("button", { name: /Technical E2E cycle/ }),
    ).not.toHaveTextContent("EMP005");
    expect(
      screen.getByRole("textbox", { name: "Search your appraisals" }),
    ).toHaveAttribute("placeholder", "Search cycles");
    const deadlines = container.querySelector(".deadline-strip");
    expect(deadlines?.children).toHaveLength(4);
    Array.from(deadlines?.children ?? []).forEach((deadline) => {
      expect(deadline.firstElementChild?.tagName).toBe("B");
      expect(deadline.children[1]?.tagName).toBe("TIME");
    });
    expect(deadlines).toHaveTextContent("Self review");
    expect(deadlines).toHaveTextContent("Final reviewer");
    const releasedBadges = screen.getAllByText("Released", {
      selector: ".status-pill",
    });
    expect(releasedBadges).toHaveLength(2);
    expect(releasedBadges[0]).toHaveClass("status-success");
  });

  it("does not show released-result content when no final result is available", async () => {
    mockAppraisalApi(async (path) => {
      if (path === "/my/appraisals/1") {
        return { ...releasedView, finalRating: null } as never;
      }
      if (path.startsWith("/my/appraisals?")) {
        return {
          items: [appraisal],
          page: 0,
          size: 20,
          total: 1,
        } as never;
      }
      throw new Error(`Unexpected API request: ${path}`);
    });

    render(
      <MemoryRouter>
        <AppraisalWorkspace authorities={["MY_APPRAISAL:VIEW"]} mode="self" />
      </MemoryRouter>,
    );

    expect(
      await screen.findByText("No KPI items are assigned to this appraisal."),
    ).toBeInTheDocument();
    expect(
      screen.queryByRole("region", { name: "Released appraisal result" }),
    ).not.toBeInTheDocument();
  });

  it("shows a single full-width empty state when there are no cycles", async () => {
    mockAppraisalApi(async (path) => {
      if (path.startsWith("/my/appraisals?")) {
        return { items: [], page: 0, size: 20, total: 0 } as never;
      }
      throw new Error(`Unexpected API request: ${path}`);
    });

    render(
      <MemoryRouter>
        <AppraisalWorkspace authorities={["MY_APPRAISAL:VIEW"]} mode="self" />
      </MemoryRouter>,
    );

    expect(
      await screen.findByRole("status", { name: "No appraisal cycles" }),
    ).toBeInTheDocument();
    expect(screen.queryByRole("textbox")).not.toBeInTheDocument();
    expect(
      screen.queryByText("Select an item to see its details."),
    ).not.toBeInTheDocument();
  });

  it("keeps search visible and hides the details panel when there are no matches", async () => {
    mockAppraisalApi(async (path) => {
      if (path.startsWith("/my/appraisals?")) {
        return { items: [], page: 0, size: 20, total: 0 } as never;
      }
      throw new Error(`Unexpected API request: ${path}`);
    });

    render(
      <MemoryRouter initialEntries={["/?appraisalQ=missing"]}>
        <AppraisalWorkspace authorities={["MY_APPRAISAL:VIEW"]} mode="self" />
      </MemoryRouter>,
    );

    expect(await screen.findByText("No matching cycles")).toBeInTheDocument();
    expect(
      screen.getByRole("textbox", { name: "Search your appraisals" }),
    ).toHaveValue("missing");
    expect(screen.getByRole("button", { name: "Search" })).toBeInTheDocument();
    expect(
      screen.queryByText("Select an item to see its details."),
    ).not.toBeInTheDocument();
  });

  it("uses reviewer-role labels in the review queue and details", async () => {
    mockAppraisalApi(async (path) => {
      if (path.startsWith("/reviews/pending?")) {
        return {
          items: [{ ...appraisal, stage: "L1" }],
          page: 0,
          size: 20,
          total: 1,
        } as never;
      }
      if (path === "/reviews/1/L1") {
        return {
          ...releasedView,
          progress: "IN_PROGRESS",
          myStage: "L1",
        } as never;
      }
      throw new Error(`Unexpected API request: ${path}`);
    });

    render(
      <MemoryRouter>
        <AppraisalWorkspace authorities={["MY_REVIEWS:VIEW"]} mode="review" />
      </MemoryRouter>,
    );

    expect(
      await screen.findByText("First reviewer", { selector: ".status-pill" }),
    ).toBeInTheDocument();
    expect(
      await screen.findByText(/First reviewer evaluation/),
    ).toBeInTheDocument();
  });

  it("shows grouped, labeled search and stage controls in the review queue", async () => {
    mockAppraisalApi(async (path) => {
      if (path.startsWith("/reviews/pending?")) {
        return { items: [], page: 0, size: 20, total: 0 } as never;
      }
      throw new Error(`Unexpected API request: ${path}`);
    });

    render(
      <MemoryRouter>
        <AppraisalWorkspace authorities={["MY_REVIEWS:VIEW"]} mode="review" />
      </MemoryRouter>,
    );

    const search = await screen.findByRole("search", {
      name: "Search reviews",
    });
    expect(search).toHaveClass("review-queue-search");
    expect(
      screen.getByRole("combobox", { name: "Filter by stage" }),
    ).toBeInTheDocument();
    expect(screen.getByText("Review stage")).toBeInTheDocument();
  });
});

describe("L3 review scoring", () => {
  function configureL3ReviewApi() {
    mockAppraisalApi(async (path) => {
      if (path.startsWith("/reviews/pending?")) {
        return {
          items: [l3Item],
          page: 0,
          size: 20,
          total: 1,
        } as never;
      }
      if (path === "/reviews/1/L3" || path === "/reviews/1/L3/draft") {
        return editableL3View as never;
      }
      throw new Error(`Unexpected API request: ${path}`);
    });
  }

  function renderL3Review() {
    render(
      <MemoryRouter>
        <AppraisalWorkspace
          authorities={["MY_REVIEWS:VIEW", "REVIEW_FORM:EDIT"]}
          mode="review"
        />
      </MemoryRouter>,
    );
  }

  it("defaults to KPI-wise and includes every KPI rating in a draft", async () => {
    configureL3ReviewApi();
    renderL3Review();

    const method = await screen.findByRole("combobox", {
      name: "Final reviewer scoring method",
    });
    expect(method).toHaveValue("KPI_WISE");

    fireEvent.change(screen.getByRole("combobox", { name: "Rating (1–5)" }), {
      target: { value: "5" },
    });
    fireEvent.change(screen.getByRole("textbox", { name: "KPI comment" }), {
      target: { value: "Delivered ahead of schedule." },
    });
    fireEvent.click(screen.getByRole("button", { name: "Save draft" }));

    await waitFor(() => {
      expect(
        apiMock.mock.calls.some(([path]) => path === "/reviews/1/L3/draft"),
      ).toBe(true);
    });
    const [, request] = apiMock.mock.calls.find(
      ([path]) => path === "/reviews/1/L3/draft",
    )!;
    expect(JSON.parse(request?.body as string)).toMatchObject({
      version: 2,
      scoringMethod: "KPI_WISE",
      overallScore: null,
      ratings: [
        {
          kpiId: 21,
          rating: 5,
          comment: "Delivered ahead of schedule.",
        },
      ],
    });
  });

  it("confirms before clearing KPI ratings and submits an overall-only draft", async () => {
    configureL3ReviewApi();
    renderL3Review();

    const method = await screen.findByRole("combobox", {
      name: "Final reviewer scoring method",
    });
    const rating = await screen.findByRole("combobox", {
      name: "Rating (1–5)",
    });
    await waitFor(() => expect(rating).toHaveValue("3"));
    fireEvent.change(method, { target: { value: "OVERALL" } });
    expect(
      await screen.findByRole("alertdialog", {
        name: "Change scoring method?",
      }),
    ).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Cancel" }));
    expect(method).toHaveValue("KPI_WISE");
    expect(rating).toHaveValue("3");

    fireEvent.change(method, { target: { value: "OVERALL" } });
    fireEvent.click(
      await screen.findByRole("button", { name: "Switch to overall" }),
    );
    expect(await screen.findByLabelText("Overall score (1–5)")).toHaveValue(
      null,
    );
    expect(
      screen.getByRole("textbox", { name: "Overall comments" }),
    ).toHaveValue("");

    fireEvent.change(screen.getByLabelText("Overall score (1–5)"), {
      target: { value: "4" },
    });
    fireEvent.change(
      screen.getByRole("textbox", { name: "Overall comments" }),
      {
        target: { value: "Strong overall performance." },
      },
    );
    fireEvent.click(screen.getByRole("button", { name: "Save draft" }));

    await waitFor(() => {
      expect(
        apiMock.mock.calls.some(([path]) => path === "/reviews/1/L3/draft"),
      ).toBe(true);
    });
    const [, request] = apiMock.mock.calls.find(
      ([path]) => path === "/reviews/1/L3/draft",
    )!;
    expect(JSON.parse(request?.body as string)).toMatchObject({
      scoringMethod: "OVERALL",
      overallScore: 4,
      comments: "Strong overall performance.",
      ratings: [],
    });
  });

  it("ignores an older appraisal-list response after a newer search", async () => {
    let resolveOlder!: (value: unknown) => void;
    const olderResponse = new Promise<unknown>((resolve) => {
      resolveOlder = resolve;
    });
    const olderItem = { ...appraisal, cycle: "Older result" };
    const newerItem = { ...appraisal, id: 2, cycle: "Current result" };
    mockAppraisalApi((path) => {
      if (path.startsWith("/my/appraisals?")) {
        return path.includes("q=current")
          ? (Promise.resolve({
              items: [newerItem],
              page: 0,
              size: 20,
              total: 1,
            }) as never)
          : (olderResponse as never);
      }
      if (path === "/my/appraisals/2") {
        return Promise.resolve({
          ...releasedView,
          id: 2,
          cycle: "Current result",
        }) as never;
      }
      throw new Error(`Unexpected API request: ${path}`);
    });

    render(
      <MemoryRouter>
        <AppraisalWorkspace authorities={["MY_APPRAISAL:VIEW"]} mode="self" />
      </MemoryRouter>,
    );
    const search = await screen.findByRole("textbox", {
      name: "Search your appraisals",
    });
    fireEvent.change(search, { target: { value: "current" } });
    fireEvent.keyDown(search, { key: "Enter" });

    expect(
      await screen.findByRole("button", { name: /Current result/ }),
    ).toBeInTheDocument();
    await act(async () => {
      resolveOlder({
        items: [olderItem],
        page: 0,
        size: 20,
        total: 1,
      });
      await olderResponse;
    });

    expect(
      screen.getByRole("button", { name: /Current result/ }),
    ).toBeInTheDocument();
    expect(
      screen.queryByRole("button", { name: /Older result/ }),
    ).not.toBeInTheDocument();
  });
});
