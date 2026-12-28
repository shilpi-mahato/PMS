import { api } from "@/services/api";
import type { DepartmentOption, DesignationOption } from "@/types";

export function listDepartments() {
  return api<DepartmentOption[]>("/departments");
}

export function listDesignations(departmentId: string | number) {
  return api<DesignationOption[]>(`/designations?departmentId=${departmentId}`);
}
