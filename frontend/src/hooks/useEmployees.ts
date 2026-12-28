import { useFetch } from "@/lib/useFetch";
import type { EmployeeRecord, PageResponse } from "@/types";
import { employeeListPath } from "@/services/employeeService";
import type { EmployeeFilters } from "@/types/requests";

const emptyPage: PageResponse<EmployeeRecord> = {
  items: [],
  page: 0,
  size: 20,
  total: 0,
};

export function useEmployees(filters: EmployeeFilters) {
  const url = employeeListPath(filters);
  const result = useFetch<PageResponse<EmployeeRecord>>(url, emptyPage);

  return {
    employees: result.data.items,
    total: result.data.total,
    loading: result.loading,
    error: result.error,
    refresh: result.refresh,
  };
}
