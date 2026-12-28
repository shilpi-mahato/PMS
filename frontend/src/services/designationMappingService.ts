import { api } from "@/services/api";
import type { DesignationMapping } from "@/types";
import type { DesignationMappingSaveRequest } from "@/types/requests";

export function getDesignationMapping(designationId: string | number) {
  return api<DesignationMapping>(`/designations/${designationId}/kpi-mapping`);
}

export function saveDesignationMapping(
  designationId: string | number,
  request: DesignationMappingSaveRequest,
) {
  return api<DesignationMapping>(`/designations/${designationId}/kpi-mapping`, {
    method: "PUT",
    body: JSON.stringify(request),
  });
}
