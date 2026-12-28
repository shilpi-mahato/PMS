import { api, apiBlob } from "@/services/api";
import type { PageResponse, ScoreReportRow } from "@/types";

export function listScores(query: string, page: number, size: number) {
  return api<PageResponse<ScoreReportRow>>(
    `/reports/scores?${query}&page=${page}&size=${size}`,
  );
}

export function getRatingDistribution(query: string) {
  return api<Record<string, number>>(`/reports/distribution?${query}`);
}

export function exportScores(params: URLSearchParams) {
  return apiBlob(`/reports/scores/export?${params}`);
}
