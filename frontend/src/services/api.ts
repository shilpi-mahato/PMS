export interface ApiErrorResponse {
  message?: string;
  code?: string;
  fieldErrors?: Record<string, string>;
}

export class ApiError extends Error {
  readonly status: number;
  readonly code?: string;
  readonly fieldErrors: Record<string, string>;

  constructor(
    message: string,
    status: number,
    code?: string,
    fieldErrors: Record<string, string> = {},
  ) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.code = code;
    this.fieldErrors = fieldErrors;
  }
}

export function formatApiError(
  error: unknown,
  fallback = "The request could not be completed.",
) {
  if (!(error instanceof ApiError)) {
    return error instanceof Error ? error.message : fallback;
  }
  const fieldDetails = Object.entries(error.fieldErrors)
    .map(([field, message]) => `${field}: ${message}`)
    .join("; ");
  return fieldDetails ? `${error.message} ${fieldDetails}` : error.message;
}

const apiBase = (
  import.meta.env.VITE_API_URL ||
  import.meta.env.VITE_API_BASE_URL ||
  "/api/v1"
).replace(/\/$/, "");
const tokenKey = "pms.access-token";

export function saveToken(token: string) {
  sessionStorage.setItem(tokenKey, token);
}

export function clearToken() {
  sessionStorage.removeItem(tokenKey);
}

export function hasToken() {
  return sessionStorage.getItem(tokenKey) !== null;
}

async function request(
  path: string,
  init: RequestInit = {},
): Promise<Response> {
  const headers = new Headers(init.headers);
  const token = sessionStorage.getItem(tokenKey);

  if (typeof init.body === "string" && !headers.has("Content-Type")) {
    headers.set("Content-Type", "application/json");
  }
  if (token) {
    headers.set("Authorization", `Bearer ${token}`);
  }

  let response: Response;
  try {
    response = await fetch(`${apiBase}${path}`, { ...init, headers });
  } catch (error) {
    if (error instanceof TypeError) {
      throw new ApiError(
        "Unable to connect to the server. Check your connection and try again.",
        0,
        "NETWORK_ERROR",
      );
    }
    throw error;
  }
  if (response.status === 401 && path.split("?")[0] !== "/auth/login") {
    clearToken();
    window.dispatchEvent(new Event("pms:unauthorized"));
  } else if (response.status === 403) {
    window.dispatchEvent(new Event("pms:forbidden"));
  }
  return response;
}

async function readPayload(response: Response): Promise<unknown> {
  const text = await response.text();
  if (text) {
    try {
      return JSON.parse(text);
    } catch {
      return text;
    }
  }
  return null;
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return value !== null && typeof value === "object" && !Array.isArray(value);
}

function errorFrom(
  response: Response,
  payload: unknown,
  fallback: string,
): ApiError {
  const body = isRecord(payload) ? payload : undefined;
  const fieldErrors = isRecord(body?.fieldErrors)
    ? Object.fromEntries(
        Object.entries(body.fieldErrors).filter(
          (entry): entry is [string, string] => typeof entry[1] === "string",
        ),
      )
    : {};
  const message =
    response.status >= 500
      ? "The server could not complete the request. Please try again later."
      : (typeof body?.message === "string" ? body.message : "") ||
        (typeof payload === "string" ? payload : "") ||
        response.statusText ||
        fallback;
  return new ApiError(
    message,
    response.status,
    typeof body?.code === "string" ? body.code : undefined,
    response.status >= 500 ? {} : fieldErrors,
  );
}

export async function api<T>(path: string, init: RequestInit = {}): Promise<T> {
  const response = await request(path, init);
  const payload = await readPayload(response);
  if (!response.ok) {
    throw errorFrom(response, payload, "The request could not be completed.");
  }
  return payload as T;
}

export async function apiBlob(path: string): Promise<Blob> {
  const response = await request(path);
  if (!response.ok) {
    throw errorFrom(
      response,
      await readPayload(response),
      "The download could not be completed.",
    );
  }
  return response.blob();
}

export async function apiForm<T>(path: string, body: FormData): Promise<T> {
  const response = await request(path, { method: "POST", body });
  const payload = await readPayload(response);
  if (!response.ok) {
    throw errorFrom(response, payload, "The upload could not be completed.");
  }
  return payload as T;
}
