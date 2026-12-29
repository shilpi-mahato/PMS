import { api } from "@/services/api";
import type {
  AppraisalItem,
  AppraisalView,
  KpiOption,
  KpiRequest,
  PageResponse,
  Stage,
} from "@/types";
import type {
  EvaluationSaveRequest,
  KpiRequestCreate,
  KpiRequestDecision,
} from "@/types/requests";

export function listMyAppraisals(
  params: URLSearchParams,
  signal?: AbortSignal,
) {
  return api<PageResponse<AppraisalItem>>(`/my/appraisals?${params}`, {
    signal,
  });
}

export function listPendingReviews(
  params: URLSearchParams,
  signal?: AbortSignal,
) {
  return api<PageResponse<AppraisalItem>>(`/reviews/pending?${params}`, {
    signal,
  });
}

export function getMyAppraisal(id: number) {
  return api<AppraisalView>(`/my/appraisals/${id}`);
}

export function markGoalsComplete(id: number) {
  return api<void>(`/my/appraisals/${id}/goals-complete`, {
    method: "POST",
  });
}

export function getReview(id: number, stage: Stage) {
  return api<AppraisalView>(`/reviews/${id}/${stage}`);
}

export function listKpiRequests() {
  return api<KpiRequest[]>("/reviews/kpi-requests");
}

export function listKpiOptions(appraisalId: number) {
  return api<KpiOption[]>(`/my/appraisals/${appraisalId}/kpi-options`);
}

export function saveEvaluation(
  mode: "self" | "review",
  appraisalId: number,
  stage: Stage,
  submit: boolean,
  request: EvaluationSaveRequest,
) {
  const prefix =
    mode === "self"
      ? `/my/appraisals/${appraisalId}`
      : `/reviews/${appraisalId}/${stage}`;
  return api<AppraisalView>(`${prefix}/${submit ? "submit" : "draft"}`, {
    method: submit ? "POST" : "PUT",
    body: JSON.stringify(request),
  });
}

export function createKpiRequest(
  appraisalId: number,
  request: KpiRequestCreate,
) {
  return api<void>(`/my/appraisals/${appraisalId}/kpi-requests`, {
    method: "POST",
    body: JSON.stringify(request),
  });
}

export function decideKpiRequest(id: number, request: KpiRequestDecision) {
  return api<void>(`/reviews/kpi-requests/${id}/decision`, {
    method: "POST",
    body: JSON.stringify(request),
  });
}
