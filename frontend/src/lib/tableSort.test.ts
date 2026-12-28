import { describe, expect, it } from "vitest";
import { sortRows, toggleSort } from "@/lib/tableSort";

describe("table sorting", () => {
  it("sorts numeric values numerically in the requested direction", () => {
    const rows = [{ value: 10 }, { value: 2 }];

    expect(
      sortRows(rows, "value:asc", { value: (row) => row.value }, "value"),
    ).toEqual([{ value: 2 }, { value: 10 }]);
    expect(
      sortRows(rows, "value:desc", { value: (row) => row.value }, "value"),
    ).toEqual([{ value: 10 }, { value: 2 }]);
  });

  it("toggles the active column direction and starts a new column ascending", () => {
    let sort = "name:asc";
    const setSort = (value: string | ((current: string) => string)) => {
      sort = typeof value === "function" ? value(sort) : value;
    };

    toggleSort(setSort, "name");
    expect(sort).toBe("name:desc");

    toggleSort(setSort, "status");
    expect(sort).toBe("status:asc");
  });
});
