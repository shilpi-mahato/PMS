export interface CurrentUser {
  username: string;
  authorities: string[];
  mustChangePassword: boolean;
  director: boolean;
}

export interface PageResponse<T> {
  items: T[];
  page: number;
  size: number;
  total: number;
}

export interface Cycle {
  id: number;
  name: string;
  description: string;
  status: "DRAFT" | "LAUNCHED" | "RELEASED" | "CLOSED";
  schedule: {
    periodStart: string;
    periodEnd: string;
    goalSettingEnd: string;
    selfReviewEnd: string;
    l1ReviewEnd: string;
    l2ReviewEnd: string;
    l3ReviewEnd: string;
  };
  version: number;
  progressPercent: number;
  releaseReady: boolean;
}

export interface CycleProgress {
  counts: Record<string, number>;
  percentComplete: number;
  overdue: {
    employeeCycleId: number;
    employeeCode: string;
    employeeName: string;
    stage: Stage;
    dueDate: string;
  }[];
  skipped: { employeeCode: string; reason: string }[];
  reopenable: {
    employeeCycleId: number;
    employeeCode: string;
    employeeName: string;
    stage: Stage;
    status: "SUBMITTED" | "MISSED";
  }[];
}

export type Stage = "SELF" | "L1" | "L2" | "L3";

export interface AppraisalItem {
  id: number;
  cycle: string;
  employeeCode: string;
  employeeName: string;
  progress: string;
  stage: "SELF" | "L1" | "L2" | "L3";
  dueDate: string;
  goalSettingOpen: boolean;
}

export interface AppraisalKpi {
  id: number;
  category: string;
  weightage: number;
  name: string;
  description: string;
  target: string;
  additional: boolean;
}

export interface EvaluationRating {
  kpiId: number;
  rating: number | null;
  comment: string | null;
}

export interface Evaluation {
  stage: Stage;
  status: string;
  score: number | null;
  draftOverallScore: number | null;
  comments: string | null;
  scoringMethod: "KPI_WISE" | "OVERALL" | null;
  version: number;
  ratings: EvaluationRating[];
}

export interface AppraisalView {
  id: number;
  cycle: string;
  employeeCode: string;
  employeeName: string;
  progress: string;
  finalRating: number | null;
  deadlines: Partial<Record<Stage, string>>;
  kpis: AppraisalKpi[];
  evaluations: Evaluation[];
  myStage: Stage | null;
  editable: boolean;
  goalSettingOpen: boolean;
  goalSettingCompleted: boolean | null;
  goalSettingCompletedAt: string | null;
}

export interface DepartmentOption {
  id: number;
  name: string;
}

export interface LibraryItem {
  id: number;
  parentId: number;
  name: string;
  description: string;
  active: boolean;
  version: number;
}

export interface EmployeeOption {
  id: number;
  employeeCode: string;
  firstName: string;
  lastName: string;
  designationCode: string;
}

export interface EmployeeRecord extends EmployeeOption {
  fullName: string;
  email: string;
  phone: string | null;
  departmentId: number;
  departmentName: string;
  designationId: number;
  designationName: string;
  managerId: number | null;
  managerName: string | null;
  techLeadId: number | null;
  techLeadName: string | null;
  dateOfJoining: string;
  employmentStatus: "ACTIVE" | "INACTIVE";
}

export interface NotificationMessage {
  id: number;
  subject: string;
  message: string;
  read: boolean;
}

export interface ReviewerAssignment {
  employeeId: number;
  employeeCode: string;
  employeeName: string;
  l1Code: string | null;
  l2Code: string | null;
  l3Code: string | null;
}

export interface LaunchIssue {
  employeeId: number;
  code: string;
  name: string;
  reason: string;
}

export interface LaunchPerson {
  employeeId: number;
  code: string;
  name: string;
  departmentId: number;
  designationId: number;
  l1: number | null;
  l2: number | null;
  l3: number | null;
}

export interface LaunchPlan {
  included: LaunchPerson[];
  skipped: LaunchIssue[];
  errors: LaunchIssue[];
}

export interface KpiRequest {
  id: number;
  employeeCycleId: number;
  employeeName: string;
  kpiName: string;
  reason: string;
  status: string;
  comment: string | null;
  category: string;
  categoryWeightage: number;
}

export interface KpiOption {
  kpiId: number;
  category: string;
  name: string;
  categoryWeightage: number;
}

export interface CustomKpiCategoryOption {
  id: number;
  name: string;
}

export interface CustomKpiRequest {
  id: number;
  employeeCycleId: number;
  cycleName: string;
  employeeCode: string;
  employeeName: string;
  proposedName: string;
  proposedDescription: string;
  suggestedCategory: string;
  measurementCriteria: string;
  justification: string;
  status: "PENDING" | "APPROVED" | "REJECTED";
  reviewComment: string | null;
  kpiId: number | null;
  resolvedCategory: string | null;
  availableCategories: CustomKpiCategoryOption[];
}

export interface DesignationOption {
  id: number;
  name: string;
}

export interface DesignationMapping {
  designationId: number;
  departmentId: number;
  version: number | null;
  categories: {
    categoryId: number;
    weightage: number;
    kpis: { kpiId: number; targetDescription: string | null }[];
  }[];
}

export interface ScoreReportRow {
  employeeCycleId: number;
  employeeCode: string;
  employeeName: string;
  department: string;
  designation: string;
  progress: string;
  self: number | null;
  l1: number | null;
  l2: number | null;
  l3: number | null;
  finalRating: number | null;
}

export interface AuditEntry {
  id: number;
  entityType: string;
  entityId: number;
  action: string;
  actor: string;
  performedAt: string;
  description: string | null;
}

export interface UserRole {
  code: string;
  name: string;
}

export interface UserAccount {
  id: number;
  username: string;
  employeeId: number;
  employeeCode: string;
  employeeName: string;
  enabled: boolean;
  mustChangePassword: boolean;
  roles: string[];
}
