import { api } from "@/services/api";
import type { PageResponse, UserAccount, UserRole } from "@/types";
import type {
  TemporaryPasswordResponse,
  UserAccountCreateRequest,
  UserAccountCreateResponse,
  UserAccountUpdateRequest,
} from "@/types/requests";

export function listUserAccounts(params: URLSearchParams) {
  return api<PageResponse<UserAccount>>(`/users?${params}`);
}

export function listUserRoles() {
  return api<UserRole[]>("/users/roles");
}

export function createUserAccount(request: UserAccountCreateRequest) {
  return api<UserAccountCreateResponse>("/users", {
    method: "POST",
    body: JSON.stringify(request),
  });
}

export function updateUserAccount(
  id: number,
  request: UserAccountUpdateRequest,
) {
  return api<UserAccount>(`/users/${id}`, {
    method: "PUT",
    body: JSON.stringify(request),
  });
}

export function resetUserPassword(id: number) {
  return api<TemporaryPasswordResponse>(`/users/${id}/reset-password`, {
    method: "POST",
  });
}
