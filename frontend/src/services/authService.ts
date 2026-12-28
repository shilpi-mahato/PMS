import { api } from "@/services/api";
import type { CurrentUser } from "@/types";
import type {
  ChangePasswordRequest,
  LoginRequest,
  LoginResponse,
} from "@/types/requests";

export function login(request: LoginRequest) {
  return api<LoginResponse>("/auth/login", {
    method: "POST",
    body: JSON.stringify(request),
  });
}

export function getCurrentUser() {
  return api<CurrentUser>("/auth/me");
}

export function logout() {
  return api<void>("/auth/logout", { method: "POST" });
}

export function changePassword(request: ChangePasswordRequest) {
  return api<void>("/auth/change-password", {
    method: "POST",
    body: JSON.stringify(request),
  });
}
