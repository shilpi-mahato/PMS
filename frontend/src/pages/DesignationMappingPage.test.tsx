import { fireEvent, render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { api } from "@/services/api";
import { DesignationMappingPage } from "@/pages/WorkflowPages";

vi.mock("@/services/api", async (importOriginal) => {
  const original = await importOriginal<typeof import("@/services/api")>();
  return { ...original, api: vi.fn() };
});

const apiMock = vi.mocked(api);
let deferKpiResponse = false;
let resolveKpiResponse: ((value: unknown) => void) | null = null;

const category = {
  id: 10,
  name: "Delivery",
  description: "Delivery goals",
  active: true,
};

const kpi = {
  id: 20,
  name: "On-time completion",
  description: "Tasks completed on time",
  active: true,
};

beforeEach(() => {
  vi.resetAllMocks();
  deferKpiResponse = false;
  resolveKpiResponse = null;

  apiMock.mockImplementation(async (path, options) => {
    let result: unknown;

    if (path === "/departments") {
      result = [{ id: 1, name: "Technical" }];
    } else if (path.startsWith("/designations?")) {
      result = [{ id: 2, name: "Software Engineer" }];
    } else if (
      path === "/categories/10/kpis?page=0&size=20" &&
      deferKpiResponse
    ) {
      return (await new Promise<unknown>((resolve) => {
        resolveKpiResponse = resolve;
      })) as never;
    } else if (path.startsWith("/departments/1/categories?")) {
      result = { items: [category], page: 0, size: 20, total: 1 };
    } else if (path.startsWith("/categories/10/kpis?")) {
      result = { items: [kpi], page: 0, size: 20, total: 1 };
    } else if (path === "/designations/2/kpi-mapping") {
      result =
        options?.method === "PUT"
          ? { version: 2 }
          : { version: 1, categories: [] };
    } else {
      throw new Error(`Unexpected API call: ${path}`);
    }

    return result as never;
  });
});

function renderMapping(authorities = ["DESIGNATION_MAPPING:EDIT"]) {
  return render(
    <MemoryRouter
      initialEntries={["/?mappingDepartment=1&mappingDesignation=2"]}
    >
      <DesignationMappingPage authorities={authorities} />
    </MemoryRouter>,
  );
}

async function selectCategory() {
  fireEvent.click(await screen.findByRole("checkbox", { name: /Delivery/i }));
  return screen.findByRole("checkbox", { name: /On-time completion/i });
}

describe("Designation mapping", () => {
  it("blocks saving when the weight is below 100%", async () => {
    renderMapping();
    fireEvent.click(await selectCategory());
    fireEvent.change(screen.getByLabelText("Category weightage (%)"), {
      target: { value: "90" },
    });

    expect(screen.getByText("90.00%")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Save mapping" })).toBeDisabled();
  });

  it("requires at least one KPI even when the weight is 100%", async () => {
    renderMapping();
    await selectCategory();
    fireEvent.change(screen.getByLabelText("Category weightage (%)"), {
      target: { value: "100" },
    });

    expect(screen.getByRole("button", { name: "Save mapping" })).toBeDisabled();
  });

  it("shows loading while fetching KPIs for a newly selected category", async () => {
    deferKpiResponse = true;
    renderMapping();
    fireEvent.click(await screen.findByRole("checkbox", { name: /Delivery/i }));

    expect(await screen.findByText("Loading KPIs…")).toBeInTheDocument();
    expect(
      screen.queryByText("No active KPIs are available in this category."),
    ).not.toBeInTheDocument();

    resolveKpiResponse?.({ items: [kpi], page: 0, size: 20, total: 1 });
    expect(
      await screen.findByRole("checkbox", { name: /On-time completion/i }),
    ).toBeInTheDocument();
  });

  it("sends the selected category, KPI and version on save", async () => {
    renderMapping();
    fireEvent.click(await selectCategory());
    fireEvent.change(screen.getByLabelText("Category weightage (%)"), {
      target: { value: "100" },
    });
    fireEvent.change(screen.getByLabelText("Target description"), {
      target: { value: "95% on time" },
    });

    const save = screen.getByRole("button", { name: "Save mapping" });
    expect(save).toBeEnabled();
    fireEvent.click(save);

    expect(
      await screen.findByRole("dialog", { name: "Mapping saved" }),
    ).toBeInTheDocument();
    expect(
      screen.getByText("Designation KPI mapping saved successfully."),
    ).toBeInTheDocument();
    expect(apiMock).toHaveBeenCalledWith(
      "/designations/2/kpi-mapping",
      expect.objectContaining({
        method: "PUT",
        body: JSON.stringify({
          version: 1,
          categories: [
            {
              categoryId: 10,
              weightage: 100,
              kpis: [{ kpiId: 20, targetDescription: "95% on time" }],
            },
          ],
        }),
      }),
    );
    fireEvent.click(screen.getByRole("button", { name: "OK" }));
  });

  it("does not offer editing to a view-only user", async () => {
    renderMapping([]);
    expect(
      await screen.findByText("You have view-only access to mappings."),
    ).toBeInTheDocument();
    expect(
      screen.queryByRole("button", { name: "Save mapping" }),
    ).not.toBeInTheDocument();
  });
});
