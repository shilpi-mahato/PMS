import { describe, expect, it, vi } from "vitest";
import { api } from "@/services/api";
import { listEmployeeOptions } from "@/services/employeeService";

vi.mock("@/services/api", async (importOriginal) => {
  const original = await importOriginal<typeof import("@/services/api")>();
  return { ...original, api: vi.fn() };
});

const apiMock = vi.mocked(api);

describe("listEmployeeOptions", () => {
  it("retrieves every page of active employees for reviewer assignment", async () => {
    apiMock.mockImplementation(async (path) => {
      const params = new URLSearchParams(path.split("?")[1]);
      const page = Number(params.get("page"));
      const items =
        page === 0
          ? Array.from({ length: 100 }, (_, index) => ({
              id: index + 1,
              employeeCode: `E${index + 1}`,
              firstName: "Active",
              lastName: "Employee",
              designationCode: "ANALYST",
            }))
          : [
              {
                id: 101,
                employeeCode: "E101",
                firstName: "Active",
                lastName: "Employee",
                designationCode: "ANALYST",
              },
            ];
      return { items, page, size: 100, total: 101 } as never;
    });

    const employees = await listEmployeeOptions();

    expect(employees).toHaveLength(101);
    expect(apiMock).toHaveBeenCalledTimes(2);
    for (const [path] of apiMock.mock.calls) {
      const params = new URLSearchParams(path.split("?")[1]);
      expect(params.get("status")).toBe("ACTIVE");
    }
  });
});
