import { fireEvent, render, screen, waitFor } from "@testing-library/react";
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
    expect(screen.getByLabelText("Current password")).toBeRequired();
    expect(
      screen.queryByRole("navigation", { name: "Workspace pages" }),
    ).not.toBeInTheDocument();
  });

  it("blocks an oversized password before sending a change request", async () => {
    const requests: string[] = [];
    vi.stubGlobal(
      "fetch",
      vi.fn().mockImplementation(async (input: RequestInfo | URL) => {
        const url = String(input);
        requests.push(url);
        if (url.endsWith("/auth/me")) {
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

    await screen.findByRole("heading", {
      name: "Change your temporary password",
    });
    fireEvent.change(screen.getByLabelText("Current password"), {
      target: { value: "TemporaryPassword1!" },
    });
    fireEvent.change(
      screen.getByLabelText("New password (at least 12 characters)"),
      { target: { value: "😀".repeat(19) } },
    );
    fireEvent.change(screen.getByLabelText("Confirm new password"), {
      target: { value: "😀".repeat(19) },
    });
    fireEvent.click(screen.getByRole("button", { name: "Update password" }));

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "Password must be at least 12 characters and no more than 72 UTF-8 bytes.",
    );
    expect(requests.some((url) => url.endsWith("/auth/change-password"))).toBe(
      false,
    );
    expect(sessionStorage.getItem("pms.access-token")).toBe("test-token");
  });

  it("clears the temporary token, redirects, and allows a fresh login after password change", async () => {
    const requests: Array<{
      url: string;
      init?: RequestInit;
      authorization: string | null;
    }> = [];
    vi.stubGlobal(
      "fetch",
      vi
        .fn()
        .mockImplementation(
          async (input: RequestInfo | URL, init?: RequestInit) => {
            const url = String(input);
            requests.push({
              url,
              init,
              authorization: new Headers(init?.headers).get("Authorization"),
            });
            if (url.endsWith("/auth/me")) {
              const authorization = new Headers(init?.headers).get(
                "Authorization",
              );
              const user =
                authorization === "Bearer replacement-token"
                  ? currentUser
                  : { ...currentUser, mustChangePassword: true };
              return new Response(JSON.stringify(user), { status: 200 });
            }
            if (url.endsWith("/auth/change-password")) {
              return new Response(null, { status: 204 });
            }
            if (url.endsWith("/auth/login")) {
              const body = JSON.parse(String(init?.body)) as {
                username: string;
                password: string;
              };
              return body.username === "bootstrap-admin" &&
                body.password === "NewPassword123!"
                ? new Response(JSON.stringify({ token: "replacement-token" }), {
                    status: 200,
                  })
                : new Response(
                    JSON.stringify({ message: "Invalid username or password" }),
                    { status: 401 },
                  );
            }
            return new Response(
              JSON.stringify({ items: [], page: 0, size: 8, total: 0 }),
              { status: 200 },
            );
          },
        ),
    );

    render(<App />);

    await screen.findByRole("heading", {
      name: "Change your temporary password",
    });
    fireEvent.change(screen.getByLabelText("Current password"), {
      target: { value: "TemporaryPassword1!" },
    });
    fireEvent.change(
      screen.getByLabelText("New password (at least 12 characters)"),
      { target: { value: "NewPassword123!" } },
    );
    fireEvent.change(screen.getByLabelText("Confirm new password"), {
      target: { value: "NewPassword123!" },
    });
    fireEvent.click(screen.getByRole("button", { name: "Update password" }));

    expect(
      await screen.findByRole("heading", { name: "Welcome back" }),
    ).toBeInTheDocument();
    expect(sessionStorage.getItem("pms.access-token")).toBeNull();
    expect(
      requests.find((request) => request.url.endsWith("/auth/change-password"))
        ?.authorization,
    ).toBe("Bearer test-token");

    fireEvent.change(screen.getByLabelText("Username"), {
      target: { value: "bootstrap-admin" },
    });
    fireEvent.change(screen.getByLabelText("Password"), {
      target: { value: "NewPassword123!" },
    });
    fireEvent.click(screen.getByRole("button", { name: "Sign in" }));

    expect(
      await screen.findByText(
        "Your goals, feedback, and review deadlines—all in one place.",
      ),
    ).toBeInTheDocument();
    await waitFor(() => {
      expect(sessionStorage.getItem("pms.access-token")).toBe(
        "replacement-token",
      );
    });
    expect(
      requests.some(
        (request) =>
          request.url.endsWith("/auth/me") &&
          request.authorization === "Bearer replacement-token",
      ),
    ).toBe(true);
    expect(
      requests.some(
        (request) =>
          request.url.endsWith("/auth/login") &&
          JSON.parse(String(request.init?.body)).password === "NewPassword123!",
      ),
    ).toBe(true);
    expect(
      screen.getByRole("navigation", { name: "Workspace pages" }),
    ).toBeInTheDocument();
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
