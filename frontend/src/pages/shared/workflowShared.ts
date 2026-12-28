import { formatApiError } from "@/services/api";
import type { SortField } from "@/lib/tableSort";
import type {
  AuditEntry,
  Cycle,
  EmployeeRecord,
  ReviewerAssignment,
  ScoreReportRow,
  Stage,
  UserAccount,
} from "@/types";

export type WorkflowProps = { authorities: string[] };

export const stages: Stage[] = ["SELF", "L1", "L2", "L3"];
export const appraisalStageLabels: Record<Stage, string> = {
  SELF: "Self review",
  L1: "First reviewer",
  L2: "Second reviewer",
  L3: "Final reviewer",
};
export const scheduleFields = [
  ["periodStart", "Review period starts"],
  ["periodEnd", "Review period ends"],
  ["goalSettingEnd", "Goal setting ends"],
  ["selfReviewEnd", "Self-review ends"],
  ["l1ReviewEnd", "First reviewer deadline"],
  ["l2ReviewEnd", "Second reviewer deadline"],
  ["l3ReviewEnd", "Final reviewer deadline"],
] as const;

export function has(authorities: string[], permission: string) {
  return authorities.includes(permission);
}

export function messageOf(error: unknown) {
  return formatApiError(error);
}

export function sentenceCase(value: string) {
  const text = value.replaceAll("_", " ").trim().toLowerCase();
  return text ? text[0].toUpperCase() + text.slice(1) : "";
}

export function progressLabel(value: string) {
  return sentenceCase(value)
    .replace(/\bL1\b/gi, "first reviewer")
    .replace(/\bL2\b/gi, "second reviewer")
    .replace(/\bL3\b/gi, "final reviewer");
}

export function statusTone(value: string) {
  const status = value.toUpperCase().replaceAll(" ", "_");
  if (/OVERDUE|REJECT|FAIL|CANCEL|INACTIVE|DISABLED/.test(status)) {
    return "status-danger";
  }
  if (
    /RELEASED|CLOSED|COMPLETE|SUBMITTED|APPROVED|(^|_)ACTIVE($|_)/.test(status)
  ) {
    return "status-success";
  }
  if (/DRAFT|PENDING|NOT_STARTED/.test(status)) return "status-neutral";
  return "status-progress";
}

export const employeeSortFields: SortField<EmployeeRecord> = {
  employee: (item) => item.fullName,
  department: (item) => item.departmentName,
  designation: (item) => item.designationName,
  manager: (item) => item.managerName,
  joined: (item) => item.dateOfJoining,
  status: (item) => item.employmentStatus,
};

export const reportSortFields: SortField<ScoreReportRow> = {
  employee: (item) => item.employeeName,
  department: (item) => item.department,
  designation: (item) => item.designation,
  status: (item) => item.progress,
  self: (item) => item.self,
  l1: (item) => item.l1,
  l2: (item) => item.l2,
  l3: (item) => item.l3,
  final: (item) => item.finalRating,
};

export const accountSortFields: SortField<UserAccount> = {
  employee: (item) => item.employeeName,
  code: (item) => item.employeeCode,
  username: (item) => item.username,
  enabled: (item) => Number(item.enabled),
  roles: (item) => item.roles.join(", "),
};

export const cycleSortFields: SortField<Cycle> = {
  name: (item) => item.name,
  period: (item) => item.schedule.periodEnd,
  status: (item) => item.status,
  progress: (item) => item.progressPercent,
};

export const reviewerSortFields: SortField<ReviewerAssignment> = {
  employee: (item) => item.employeeName,
  l1: (item) => item.l1Code,
  l2: (item) => item.l2Code,
  l3: (item) => item.l3Code,
};

export const auditSortFields: SortField<AuditEntry> = {
  time: (item) => item.performedAt,
  actor: (item) => item.actor,
  action: (item) => item.action,
  entity: (item) => item.entityType,
  details: (item) => item.description,
};

export function formatScore(value: number | null) {
  return value == null ? "—" : value.toFixed(2);
}

export function downloadBlob(blob: Blob, filename: string) {
  const url = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = url;
  link.download = filename;
  link.click();
  window.setTimeout(() => URL.revokeObjectURL(url), 1000);
}

export function dateAfterDays(days: number) {
  const date = new Date();
  date.setDate(date.getDate() + days);
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");
  return `${date.getFullYear()}-${month}-${day}`;
}

export function formatDate(value: string | undefined) {
  if (!value) return "—";
  const date = new Date(`${value}T00:00:00`);
  return Number.isNaN(date.getTime())
    ? value
    : new Intl.DateTimeFormat("en", {
        month: "short",
        day: "numeric",
        year: "numeric",
      }).format(date);
}
