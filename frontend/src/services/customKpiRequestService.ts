import { api } from "@/services/api";
import type { CustomKpiCategoryOption, CustomKpiRequest } from "@/types";
import type {
  CustomKpiRequestCreate,
  CustomKpiRequestDecision,
} from "@/types/requests";

export function listCustomKpiCategories(employeeCycleId: number) {
  return api<CustomKpiCategoryOption[]>(
    `/my/appraisals/${employeeCycleId}/custom-kpi-categories`,
  );
}

export function listEmployeeCustomKpiRequests(employeeCycleId: number) {
  return api<CustomKpiRequest[]>(
    `/my/appraisals/${employeeCycleId}/custom-kpi-requests`,
  );
}

export function submitCustomKpiRequest(
  employeeCycleId: number,
  request: CustomKpiRequestCreate,
) {
  return api<{ id: number }>(
    `/my/appraisals/${employeeCycleId}/custom-kpi-requests`,
    {
      method: "POST",
      body: JSON.stringify(request),
    },
  );
}

export function listPendingCustomKpiRequests() {
  return api<CustomKpiRequest[]>("/kpi-requests/custom");
}

export function decideCustomKpiRequest(
  requestId: number,
  request: CustomKpiRequestDecision,
) {
  return api<void>(`/kpi-requests/custom/${requestId}/decision`, {
    method: "POST",
    body: JSON.stringify(request),
  });
}
