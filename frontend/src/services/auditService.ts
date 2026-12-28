import { api } from "@/services/api";
import type { AuditEntry, PageResponse } from "@/types";

export function listAuditEntries(params: URLSearchParams) {
  return api<PageResponse<AuditEntry>>(`/audit?${params}`);
}
