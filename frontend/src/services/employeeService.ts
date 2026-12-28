import { api } from "@/services/api";
import type { EmployeeOption, EmployeeRecord, PageResponse } from "@/types";
import type { EmployeeFilters, EmployeePayload } from "@/types/requests";

export function employeeListPath(filters: EmployeeFilters) {
  const params = new URLSearchParams({
    page: String(filters.page),
    size: "20",
  });
  if (filters.search.trim()) params.set("query", filters.search.trim());
  if (filters.status) params.set("status", filters.status);
  if (filters.departmentId) params.set("departmentId", filters.departmentId);
  if (filters.designationId) params.set("designationId", filters.designationId);
  return `/employees?${params}`;
}

export function listEmployees(params: URLSearchParams, signal?: AbortSignal) {
  return api<PageResponse<EmployeeRecord>>(`/employees?${params}`, {
    signal,
  });
}

export function searchEmployees(query: string, signal?: AbortSignal) {
  const params = new URLSearchParams({ page: "0", size: "100" });
  if (query) params.set("query", query);
  return listEmployees(params, signal);
}

export function listEmployeeOptions() {
  return api<PageResponse<EmployeeOption>>("/employees?page=0&size=100");
}

export function saveEmployee(id: number | null, payload: EmployeePayload) {
  return api<EmployeeRecord>(id ? `/employees/${id}` : "/employees", {
    method: id ? "PUT" : "POST",
    body: JSON.stringify(payload),
  });
}
