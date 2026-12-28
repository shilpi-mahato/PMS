import { render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import App from "./App";

const currentUser = {
  username: "employee",
  authorities: ["MY_APPRAISAL:VIEW"],
  mustChangePassword: false,
  director: false,
};

beforeEach(() => {
  Element.prototype.scrollIntoView = vi.fn();
  localStorage.removeItem("pms.theme");
  sessionStorage.setItem("pms.access-token", "test-token");
  window.history.replaceState({}, "", "/");
  window.location.hash = "#/overview";
  vi.stubGlobal(
    "fetch",
    vi.fn().mockImplementation(async (input: RequestInfo | URL) => {
      const url = String(input);
      if (url.endsWith("/auth/me")) {
        return new Response(JSON.stringify(currentUser), { status: 200 });
      }
      return new Response(
        JSON.stringify({ message: "Unexpected test request" }),
        { status: 500 },
      );
    }),
  );
});

describe("application routes", () => {
  it("uses the dark theme when no theme preference is saved", async () => {
    render(<App />);

    expect(
      await screen.findByText(
        "Your goals, feedback, and review deadlines—all in one place.",
      ),
    ).toBeInTheDocument();
    expect(document.documentElement).toHaveAttribute("data-theme", "dark");
  });

  it("shows a no-access page for a route outside the signed-in user permissions", async () => {
    window.location.hash = "#/accounts";

    render(<App />);

    expect(
      await screen.findByRole("heading", { name: "Access denied" }),
    ).toBeInTheDocument();
  });

  it("shows a not-found page for unknown signed-in routes", async () => {
    window.location.hash = "#/not-a-real-page";

    render(<App />);

    expect(
      await screen.findByRole("heading", { name: "Page not found" }),
    ).toBeInTheDocument();
  });

  it("requires a temporary password change before opening the workspace", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockImplementation(async (input: RequestInfo | URL) => {
        if (String(input).endsWith("/auth/me")) {
          return new Response(
            JSON.stringify({ ...currentUser, mustChangePassword: true }),
            { status: 200 },
          );
        }
        return new Response(
          JSON.stringify({ message: "Unexpected test request" }),
          { status: 500 },
        );
      }),
    );

    render(<App />);

    expect(
      await screen.findByRole("heading", {
        name: "Change your temporary password",
      }),
    ).toBeInTheDocument();
    expect(
      screen.getByLabelText("Current password"),
    ).toBeRequired();
    expect(
      screen.queryByRole("navigation", { name: "Workspace pages" }),
    ).not.toBeInTheDocument();
  });

  it("hides My appraisals for a Director", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockImplementation(async (input: RequestInfo | URL) => {
        if (String(input).endsWith("/auth/me")) {
          return new Response(
            JSON.stringify({ ...currentUser, director: true }),
            { status: 200 },
          );
        }
        return new Response(
          JSON.stringify({ items: [], page: 0, size: 8, total: 0 }),
          { status: 200 },
        );
      }),
    );

    render(<App />);

    expect(
      await screen.findByText(
        "Your goals, feedback, and review deadlines—all in one place.",
      ),
    ).toBeInTheDocument();
    expect(
      screen.queryByRole("link", { name: "My appraisals" }),
    ).not.toBeInTheDocument();
    expect(screen.queryByText("My appraisals")).not.toBeInTheDocument();
  });

  it("denies the My appraisals route for a Director", async () => {
    window.location.hash = "#/appraisals";
    vi.stubGlobal(
      "fetch",
      vi.fn().mockImplementation(async (input: RequestInfo | URL) => {
        if (String(input).endsWith("/auth/me")) {
          return new Response(
            JSON.stringify({ ...currentUser, director: true }),
            { status: 200 },
          );
        }
        return new Response(
          JSON.stringify({ items: [], page: 0, size: 8, total: 0 }),
          { status: 200 },
        );
      }),
    );

    render(<App />);

    expect(
      await screen.findByRole("heading", { name: "Access denied" }),
    ).toBeInTheDocument();
  });

  it("uses reviewer-role labels for dashboard review tasks", async () => {
    const reviewUser = {
      ...currentUser,
      authorities: ["MY_REVIEWS:VIEW"],
    };
    vi.stubGlobal(
      "fetch",
      vi.fn().mockImplementation(async (input: RequestInfo | URL) => {
        const url = String(input);
        if (url.endsWith("/auth/me")) {
          return new Response(JSON.stringify(reviewUser), { status: 200 });
        }
        if (url.includes("/reviews/pending?")) {
          return new Response(
            JSON.stringify({
              items: [
                {
                  id: 1,
                  cycle: "Annual review",
                  employeeCode: "EMP001",
                  employeeName: "Team member",
                  progress: "IN_PROGRESS",
                  stage: "L1",
                  dueDate: "2027-01-10",
                },
              ],
              page: 0,
              size: 8,
              total: 1,
            }),
            { status: 200 },
          );
        }
        return new Response(
          JSON.stringify({ message: "Unexpected test request" }),
          { status: 500 },
        );
      }),
    );

    render(<App />);

    expect(
      await screen.findByText(/First reviewer/, {
        selector: ".task-details span",
      }),
    ).toBeInTheDocument();
    expect(screen.queryByText("Current")).not.toBeInTheDocument();
  });
});
