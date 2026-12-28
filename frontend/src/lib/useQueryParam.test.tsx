import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { useEffect, useState } from "react";
import { MemoryRouter, useLocation } from "react-router-dom";
import { describe, expect, it } from "vitest";
import { useUpdateQueryParams } from "@/lib/useQueryParam";

function QueryParamTester() {
  const updateQueryParams = useUpdateQueryParams();
  const location = useLocation();
  const [loaderRuns, setLoaderRuns] = useState(0);

  useEffect(() => {
    setLoaderRuns((current) => current + 1);
  }, [updateQueryParams]);

  const params = new URLSearchParams(location.search);

  return (
    <>
      <output data-testid="query">{location.search}</output>
      <output data-testid="loader-runs">{loaderRuns}</output>
      <select
        aria-label="Cycle status"
        value={params.get("cycleStatus") ?? ""}
        onChange={(event) => {
          updateQueryParams({
            cycleStatus: event.currentTarget.value,
            cyclePage: null,
          });
          updateQueryParams({
            cycleStatus: (current) => current ?? "LAUNCHED",
            cycleSort: "name:desc",
          });
        }}
      >
        <option value="">All statuses</option>
        <option value="DRAFT">Draft</option>
        <option value="LAUNCHED">Launched</option>
      </select>
    </>
  );
}

describe("useUpdateQueryParams", () => {
  it("applies a filter and resets pagination without dropping other query state", async () => {
    render(
      <MemoryRouter
        initialEntries={["/cycles?cycleSort=name%3Aasc&cyclePage=2"]}
      >
        <QueryParamTester />
      </MemoryRouter>,
    );

    fireEvent.change(screen.getByRole("combobox", { name: "Cycle status" }), {
      target: { value: "DRAFT" },
    });

    await waitFor(() => {
      const params = new URLSearchParams(
        screen.getByTestId("query").textContent ?? "",
      );
      expect(params.get("cycleStatus")).toBe("DRAFT");
      expect(params.has("cyclePage")).toBe(false);
      expect(params.get("cycleSort")).toBe("name:desc");
      expect(
        screen.getByRole("combobox", { name: "Cycle status" }),
      ).toHaveValue("DRAFT");
      expect(screen.getByTestId("loader-runs")).toHaveTextContent("1");
    });
  });
});
