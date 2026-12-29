import type { Cycle, Stage, UserAccount } from "@/types";

export interface LoginRequest {
  username: string;
  password: string;
}

export interface LoginResponse {
  token: string;
}

export interface ChangePasswordRequest {
  currentPassword: string;
  newPassword: string;
}

export interface EmployeeFilters {
  search: string;
  page: number;
  status: string;
  departmentId: string;
  designationId: string;
}

export interface EmployeePayload {
  employeeCode: string;
  firstName: string;
  lastName: string;
  email: string;
  phone: string | null;
  departmentId: number;
  designationId: number;
  managerId: number | null;
  techLeadId: number | null;
  dateOfJoining: string;
  employmentStatus: "ACTIVE" | "INACTIVE";
}

export interface CyclePayload {
  name: string;
  description: string;
  schedule: Cycle["schedule"];
  version?: number;
}

export interface LibraryItemPayload {
  name: string;
  description: string;
  version?: number;
}

export interface DesignationMappingSaveRequest {
  version: number | null;
  categories: {
    categoryId: number;
    weightage: number;
    kpis: { kpiId: number; targetDescription: string }[];
  }[];
}

export interface EvaluationSaveRequest {
  version: number;
  comments: string;
  scoringMethod: "KPI_WISE" | "OVERALL" | null;
  overallScore: number | null;
  ratings: {
    kpiId: number;
    rating: number | null;
    comment: string;
  }[];
}

export interface KpiRequestCreate {
  kpiId: number;
  reason: string;
}

export interface KpiRequestDecision {
  approve: boolean;
  comment: string;
}

export interface CustomKpiRequestCreate {
  proposedName: string;
  description: string;
  suggestedCategory: string;
  measurementCriteria: string;
  justification: string;
}

export interface CustomKpiRequestDecision {
  approve: boolean;
  categoryId: number | null;
  comment: string;
}

export interface ReviewerAssignmentUpdate {
  l1: number;
  l2: number;
  l3: number;
  reason: string;
}

export interface ReviewerImportResponse {
  updated: number;
}

export interface CycleExtensionRequest {
  goalSettingEnd: string | null;
  deadlines: Partial<Record<Stage, string>>;
}

export interface ReopenStageRequest {
  stage: Stage;
  reason: string;
  dueDate: string;
}

export interface UserAccountCreateRequest {
  employeeId: number;
  username: string;
  roles: string[];
}

export interface UserAccountCreateResponse {
  account: UserAccount;
  temporaryPassword: string;
}

export interface UserAccountUpdateRequest {
  enabled: boolean;
  roles: string[];
}

export interface TemporaryPasswordResponse {
  temporaryPassword: string;
}
