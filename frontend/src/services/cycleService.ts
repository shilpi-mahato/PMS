import { api, apiBlob, apiForm } from "@/services/api";
import type {
  Cycle,
  CycleProgress,
  LaunchPlan,
  PageResponse,
  ReviewerAssignment,
  Stage,
} from "@/types";
import type {
  CycleExtensionRequest,
  CyclePayload,
  ReopenStageRequest,
  ReviewerAssignmentUpdate,
  ReviewerImportResponse,
} from "@/types/requests";

export function listCycles(params: URLSearchParams | string) {
  const query = typeof params === "string" ? params : params.toString();
  return api<PageResponse<Cycle>>(`/cycles?${query}`);
}

export function saveCycle(id: number | null, request: CyclePayload) {
  return api<Cycle>(id ? `/cycles/${id}` : "/cycles", {
    method: id ? "PUT" : "POST",
    body: JSON.stringify(request),
  });
}

export function deleteCycle(id: number) {
  return api<void>(`/cycles/${id}`, { method: "DELETE" });
}

export function getLaunchPreview(id: number) {
  return api<LaunchPlan>(`/cycles/${id}/launch-preview`);
}

export function launchCycle(id: number) {
  return api<LaunchPlan>(`/cycles/${id}/launch`, { method: "POST" });
}

export function transitionCycle(id: number, action: "release" | "close") {
  return api<void>(`/cycles/${id}/${action}`, { method: "POST" });
}

export function listReviewerAssignments(
  cycleId: number,
  search: string,
  page: number,
) {
  return api<PageResponse<ReviewerAssignment>>(
    `/cycles/${cycleId}/reviewers?q=${encodeURIComponent(search)}&page=${page}&size=20`,
  );
}

export function saveReviewerAssignment(
  cycleId: number,
  employeeId: number,
  request: ReviewerAssignmentUpdate,
) {
  return api<void>(`/cycles/${cycleId}/reviewers/${employeeId}`, {
    method: "PUT",
    body: JSON.stringify(request),
  });
}

export function exportReviewerAssignments(cycleId: number) {
  return apiBlob(`/cycles/${cycleId}/reviewers/export`);
}

export function importReviewerAssignments(cycleId: number, file: File) {
  const body = new FormData();
  body.set("file", file);
  return apiForm<ReviewerImportResponse>(
    `/cycles/${cycleId}/reviewers/import`,
    body,
  );
}

export function getCycleProgress(cycleId: number) {
  return api<CycleProgress>(`/cycles/${cycleId}/progress`);
}

export function extendCycle(cycleId: number, request: CycleExtensionRequest) {
  return api<void>(`/cycles/${cycleId}/extend`, {
    method: "POST",
    body: JSON.stringify(request),
  });
}

export function reopenEmployeeStage(
  employeeCycleId: number,
  request: ReopenStageRequest,
) {
  return api<void>(`/employee-cycles/${employeeCycleId}/reopen`, {
    method: "POST",
    body: JSON.stringify(request),
  });
}

export type { Stage };
