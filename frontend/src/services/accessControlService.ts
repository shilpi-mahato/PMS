import { api } from "@/services/api";
import type { PageResponse } from "@/types";

export interface AccessRole {
  id: number;
  code: string;
  name: string;
  description: string | null;
  systemRole: boolean;
  active: boolean;
  employeeCount: number;
}

export interface AccessResource {
  id: number;
  code: string;
  name: string;
  description: string | null;
  routePath: string;
  displayOrder: number;
  showInMenu: boolean;
  active: boolean;
  systemResource: boolean;
  permissions: string[];
}

export interface PermissionOption {
  id: number;
  code: string;
  name: string;
  active: boolean;
  granted: boolean;
}

export interface ResourcePermission {
  resourceId: number;
  resourceCode: string;
  resourceName: string;
  description: string | null;
  active: boolean;
  permissions: PermissionOption[];
}

export interface RolePermissionMatrix {
  roleId: number;
  roleCode: string;
  roleName: string;
  roleActive: boolean;
  systemRole: boolean;
  resources: ResourcePermission[];
}

export interface EmployeeRoleOption {
  id: number;
  code: string;
  name: string;
  active: boolean;
  assigned: boolean;
}

export interface EmployeeRoleAssignments {
  employeeId: number;
  employeeCode: string;
  employeeName: string;
  employmentStatus: string;
  roles: EmployeeRoleOption[];
}

export interface RolePayload {
  roleCode: string;
  roleName: string;
  description: string;
}

export interface ResourcePayload {
  resourceCode: string;
  resourceName: string;
  description: string;
  routePath: string;
  displayOrder: number;
  showInMenu: boolean;
}

const root = "/access-control";

export function listAccessRoles(query: string) {
  const params = new URLSearchParams({ q: query, page: "0", size: "100" });
  return api<PageResponse<AccessRole>>(`${root}/roles?${params}`);
}

export function createAccessRole(payload: RolePayload) {
  return api<AccessRole>(`${root}/roles`, {
    method: "POST",
    body: JSON.stringify(payload),
  });
}

export function updateAccessRole(
  id: number,
  payload: Omit<RolePayload, "roleCode">,
) {
  return api<AccessRole>(`${root}/roles/${id}`, {
    method: "PUT",
    body: JSON.stringify(payload),
  });
}

export function setAccessRoleActive(id: number, active: boolean) {
  return api<AccessRole>(`${root}/roles/${id}/active`, {
    method: "PUT",
    body: JSON.stringify({ active }),
  });
}

export function listAccessResources(query = "") {
  const params = new URLSearchParams({ q: query, page: "0", size: "100" });
  return api<PageResponse<AccessResource>>(`${root}/resources?${params}`);
}

export function createAccessResource(payload: ResourcePayload) {
  return api<AccessResource>(`${root}/resources`, {
    method: "POST",
    body: JSON.stringify(payload),
  });
}

export function updateAccessResource(id: number, payload: ResourcePayload) {
  return api<AccessResource>(`${root}/resources/${id}`, {
    method: "PUT",
    body: JSON.stringify(payload),
  });
}

export function setAccessResourceActive(id: number, active: boolean) {
  return api<AccessResource>(`${root}/resources/${id}/active`, {
    method: "PUT",
    body: JSON.stringify({ active }),
  });
}

export function getRolePermissionMatrix(roleId: number) {
  return api<RolePermissionMatrix>(`${root}/roles/${roleId}/permissions`);
}

export function saveRolePermissions(
  roleId: number,
  mappings: { resourceId: number; permissionId: number }[],
) {
  return api<RolePermissionMatrix>(`${root}/roles/${roleId}/permissions`, {
    method: "PUT",
    body: JSON.stringify({ mappings }),
  });
}

export function getEmployeeRoleAssignments(employeeId: number) {
  return api<EmployeeRoleAssignments>(`${root}/employees/${employeeId}/roles`);
}

export function saveEmployeeRoleAssignments(
  employeeId: number,
  roleCodes: string[],
) {
  return api<EmployeeRoleAssignments>(`${root}/employees/${employeeId}/roles`, {
    method: "PUT",
    body: JSON.stringify({ roleCodes }),
  });
}
