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

export async function listEmployeeOptions(signal?: AbortSignal) {
  const employees: EmployeeOption[] = [];
  let page = 0;
  let total = 0;
  do {
    const params = new URLSearchParams({
      page: String(page),
      size: "100",
      status: "ACTIVE",
    });
    const response = await api<PageResponse<EmployeeOption>>(
      `/employees?${params}`,
      { signal },
    );
    employees.push(...response.items);
    total = response.total;
    if (response.items.length === 0 && employees.length < total) {
      throw new Error("Could not retrieve all active employee options.");
    }
    page += 1;
  } while (employees.length < total);
  return employees;
}

export function saveEmployee(id: number | null, payload: EmployeePayload) {
  return api<EmployeeRecord>(id ? `/employees/${id}` : "/employees", {
    method: id ? "PUT" : "POST",
    body: JSON.stringify(payload),
  });
}
