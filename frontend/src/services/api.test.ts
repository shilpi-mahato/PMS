import { afterEach, describe, expect, it, vi } from "vitest";
import { api, ApiError, saveToken } from "./api";

afterEach(() => {
  vi.unstubAllGlobals();
  sessionStorage.clear();
});

describe("api error handling", () => {
  it("clears the token and emits an unauthorized event for 401 responses", async () => {
    const fetchMock = vi.fn().mockResolvedValue(
      new Response(JSON.stringify({ message: "Expired token" }), {
        status: 401,
      }),
    );
    vi.stubGlobal("fetch", fetchMock);
    saveToken("test-token");
    const unauthorized = vi.fn();
    window.addEventListener("pms:unauthorized", unauthorized);

    await expect(api("/private")).rejects.toMatchObject({ status: 401 });

    expect(sessionStorage.getItem("pms.access-token")).toBeNull();
    expect(unauthorized).toHaveBeenCalledOnce();
    window.removeEventListener("pms:unauthorized", unauthorized);
  });

  it("emits a forbidden event for 403 responses", async () => {
    const fetchMock = vi.fn().mockResolvedValue(
      new Response(JSON.stringify({ message: "Access denied" }), {
        status: 403,
      }),
    );
    vi.stubGlobal("fetch", fetchMock);
    const forbidden = vi.fn();
    window.addEventListener("pms:forbidden", forbidden);

    await expect(api("/private")).rejects.toMatchObject({ status: 403 });

    expect(forbidden).toHaveBeenCalledOnce();
    window.removeEventListener("pms:forbidden", forbidden);
  });

  it("preserves backend field errors on validation responses", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue(
        new Response(
          JSON.stringify({
            message: "Validation failed",
            fieldErrors: { name: "must not be blank" },
          }),
          { status: 400 },
        ),
      ),
    );

    await expect(api("/private")).rejects.toMatchObject({
      status: 400,
      fieldErrors: { name: "must not be blank" },
    } satisfies Partial<ApiError>);
  });

  it("does not treat invalid login credentials as an expired session", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue(
        new Response(JSON.stringify({ message: "Invalid credentials" }), {
          status: 401,
        }),
      ),
    );
    const unauthorized = vi.fn();
    window.addEventListener("pms:unauthorized", unauthorized);

    await expect(api("/auth/login", { method: "POST" })).rejects.toMatchObject({
      status: 401,
    });

    expect(unauthorized).not.toHaveBeenCalled();
    window.removeEventListener("pms:unauthorized", unauthorized);
  });

  it("does not expose server error details in API messages", async () => {
    vi.stubGlobal(
      "fetch",
      vi
        .fn()
        .mockResolvedValue(
          new Response(
            JSON.stringify({ message: "Internal database connection details" }),
            { status: 500 },
          ),
        ),
    );

    await expect(api("/private")).rejects.toMatchObject({
      status: 500,
      message:
        "The server could not complete the request. Please try again later.",
    });
  });

  it("returns a user-friendly error for a network failure", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockRejectedValue(new TypeError("fetch failed")),
    );

    await expect(api("/private")).rejects.toMatchObject({
      status: 0,
      code: "NETWORK_ERROR",
      message:
        "Unable to connect to the server. Check your connection and try again.",
    });
  });
});
