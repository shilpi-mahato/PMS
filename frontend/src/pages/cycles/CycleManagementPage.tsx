import {
  useCallback,
  useEffect,
  useMemo,
  useState,
  type FormEvent,
} from "react";
import {
  deleteCycle,
  extendCycle as extendCycleApi,
  exportReviewerAssignments,
  getCycleProgress,
  getLaunchPreview,
  importReviewerAssignments,
  launchCycle as launchCycleApi,
  listCycles,
  listReviewerAssignments,
  reopenEmployeeStage,
  saveCycle,
  saveReviewerAssignment,
  transitionCycle,
} from "@/services/cycleService";
import { listEmployeeOptions } from "@/services/employeeService";
import {
  useQueryPage,
  useQueryParam,
  useUpdateQueryParams,
} from "@/lib/useQueryParam";
import {
  EmptyMessage,
  ErrorMessage,
  SuccessMessage,
} from "@/components/Feedback";
import { AppDialog, useAppDialog } from "@/components/AppDialog";
import { PageControls } from "@/components/PageControls";
import { SortHeader } from "@/components/SortHeader";
import { sortRows, toggleSort } from "@/lib/tableSort";
import type {
  Cycle,
  CycleProgress,
  EmployeeOption,
  LaunchPlan,
  ReviewerAssignment,
  Stage,
} from "@/types";
import type {
  CycleExtensionRequest,
  CyclePayload,
  ReopenStageRequest,
  ReviewerAssignmentUpdate,
} from "@/types/requests";
import {
  appraisalStageLabels,
  cycleSortFields,
  dateAfterDays,
  downloadBlob,
  formatDate,
  has,
  messageOf,
  progressLabel,
  reviewerSortFields,
  scheduleFields,
  sentenceCase,
  stages,
  type WorkflowProps,
} from "@/pages/shared/workflowShared";

export function CycleManagementPage({ authorities }: WorkflowProps) {
  const { dialog, confirm, resolveDialog } = useAppDialog();
  const [cycles, setCycles] = useState<Cycle[]>([]);
  const [total, setTotal] = useState(0);
  const [page, setPage] = useQueryPage("cyclePage");
  const [query, setQuery] = useState("");
  const [search] = useQueryParam("cycleQ");
  const [statusFilter] = useQueryParam("cycleStatus");
  const updateQueryParams = useUpdateQueryParams();
  const [sort, setSort] = useQueryParam("cycleSort", "name:asc");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [editing, setEditing] = useState<Cycle | null | undefined>(undefined);
  const [selectedCycleId, setSelectedCycleId] = useState<number | null>(null);
  const [preview, setPreview] = useState<LaunchPlan | null>(null);
  const [busy, setBusy] = useState(false);
  const canCreate = has(authorities, "CYCLES:CREATE");
  const canEdit = has(authorities, "CYCLES:EDIT");
  const sortedCycles = useMemo(
    () => sortRows(cycles, sort, cycleSortFields, "name"),
    [cycles, sort],
  );
  const selectedCycle = cycles.find((cycle) => cycle.id === selectedCycleId);

  useEffect(() => {
    setQuery(search);
  }, [search]);

  const load = useCallback(
    async (term: string, requestedPage: number, status: string) => {
      setLoading(true);
      setError("");
      try {
        const params = new URLSearchParams({
          page: String(requestedPage),
          size: "20",
        });
        if (term) params.set("q", term);
        if (status) params.set("status", status);
        const response = await listCycles(params);
        setCycles(response.items);
        setTotal(response.total);
        setSelectedCycleId((current) =>
          current && response.items.some((cycle) => cycle.id === current)
            ? current
            : (response.items[0]?.id ?? null),
        );
      } catch (reason) {
        setError(messageOf(reason));
      } finally {
        setLoading(false);
      }
    },
    [],
  );
  const reloadCycles = useCallback(
    () => load(search, page, statusFilter),
    [load, page, search, statusFilter],
  );
  useEffect(() => {
    void load(search, page, statusFilter);
  }, [load, search, page, statusFilter]);

  async function saveCycleChanges(payload: CyclePayload) {
    if (editing === undefined) return;
    setBusy(true);
    setError("");
    try {
      await saveCycle(editing ? editing.id : null, payload);
      setEditing(undefined);
      setNotice(editing ? "Cycle updated." : "Cycle created.");
      await load(search, page, statusFilter);
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setBusy(false);
    }
  }

  async function removeCycle(cycle: Cycle) {
    if (
      !(await confirm({
        title: "Delete draft cycle?",
        message: `Delete the draft cycle "${cycle.name}"?`,
        tone: "error",
        confirmText: "Delete cycle",
      }))
    )
      return;
    setBusy(true);
    setError("");
    try {
      await deleteCycle(cycle.id);
      setNotice("Draft cycle deleted.");
      await load(search, page, statusFilter);
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setBusy(false);
    }
  }

  async function previewLaunch(cycle: Cycle) {
    setSelectedCycleId(cycle.id);
    setError("");
    setPreview(null);
    try {
      setPreview(await getLaunchPreview(cycle.id));
    } catch (reason) {
      setError(messageOf(reason));
    }
  }

  async function launchCycle(cycle: Cycle) {
    if (
      !(await confirm({
        title: "Launch cycle?",
        message: `Launch "${cycle.name}" using the current preview?`,
        tone: "warning",
        confirmText: "Launch cycle",
      }))
    )
      return;
    setBusy(true);
    setError("");
    try {
      const result = await launchCycleApi(cycle.id);
      setPreview(result);
      setNotice("Cycle launched.");
      await load(search, page, statusFilter);
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setBusy(false);
    }
  }

  async function transition(cycle: Cycle, action: "release" | "close") {
    if (
      !(await confirm({
        title: `${action === "release" ? "Release" : "Close"} cycle?`,
        message: `${action === "release" ? "Release" : "Close"} "${cycle.name}"?`,
        tone: "warning",
        confirmText: action === "release" ? "Release cycle" : "Close cycle",
      }))
    )
      return;
    setBusy(true);
    setError("");
    try {
      await transitionCycle(cycle.id, action);
      setNotice(`Cycle ${action === "release" ? "released" : "closed"}.`);
      await load(search, page, statusFilter);
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setBusy(false);
    }
  }

  return (
    <>
      <div className="workflow-stack">
        <ErrorMessage>{error}</ErrorMessage>
        <SuccessMessage>{notice}</SuccessMessage>
        {editing !== undefined && (
          <CycleEditor
            cycle={editing}
            busy={busy}
            onCancel={() => setEditing(undefined)}
            onSave={(payload) => void saveCycleChanges(payload)}
          />
        )}
        <section className="surface workflow-panel">
          <div className="workflow-panel-heading">
            <div>
              <h2>Cycle list</h2>
              <p>
                Create schedules, review launch readiness, and manage cycle
                status.
              </p>
            </div>
            <div className="inline-actions">
              <input
                className="search-input"
                aria-label="Search cycles"
                placeholder="Search cycles"
                value={query}
                onChange={(event) => setQuery(event.target.value)}
                onKeyDown={(event) => {
                  if (event.key === "Enter") {
                    event.preventDefault();
                    updateQueryParams({
                      cycleQ: query.trim(),
                      cyclePage: null,
                    });
                  }
                }}
              />
              <button
                className={`secondary-button compact-button${loading ? " is-loading" : ""}`}
                type="button"
                disabled={loading}
                onClick={() =>
                  updateQueryParams({
                    cycleQ: query.trim(),
                    cyclePage: null,
                  })
                }
              >
                Search
              </button>
              <select
                aria-label="Filter cycles by status"
                value={statusFilter}
                onChange={(event) =>
                  updateQueryParams({
                    cycleStatus: event.target.value,
                    cyclePage: null,
                  })
                }
              >
                <option value="">All statuses</option>
                <option value="DRAFT">Draft</option>
                <option value="LAUNCHED">Launched</option>
                <option value="RELEASED">Released</option>
                <option value="CLOSED">Closed</option>
              </select>
              <button
                className={`secondary-button compact-button${loading ? " is-loading" : ""}`}
                type="button"
                disabled={loading}
                onClick={() => void load(search, page, statusFilter)}
              >
                Refresh
              </button>
              {canCreate && (
                <button
                  className="primary-button compact-button"
                  type="button"
                  onClick={() => {
                    setPreview(null);
                    setEditing(null);
                  }}
                >
                  New cycle
                </button>
              )}
            </div>
          </div>
          {loading ? (
            <EmptyMessage>Loading cycles…</EmptyMessage>
          ) : cycles.length === 0 ? (
            <EmptyMessage>No cycles found.</EmptyMessage>
          ) : (
            <div className="table-scroll">
              <table className="workflow-table">
                <thead>
                  <tr>
                    <SortHeader
                      field="name"
                      label="Cycle"
                      sort={sort}
                      onSort={(field) => toggleSort(setSort, field)}
                    />
                    <SortHeader
                      field="period"
                      label="Review period"
                      sort={sort}
                      onSort={(field) => toggleSort(setSort, field)}
                    />
                    <SortHeader
                      field="status"
                      label="Status"
                      sort={sort}
                      onSort={(field) => toggleSort(setSort, field)}
                    />
                    <SortHeader
                      field="progress"
                      label="Progress"
                      sort={sort}
                      onSort={(field) => toggleSort(setSort, field)}
                    />
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {sortedCycles.map((cycle) => (
                    <tr
                      key={cycle.id}
                      className={
                        selectedCycleId === cycle.id ? "row-selected" : ""
                      }
                    >
                      <td>
                        <strong>{cycle.name}</strong>
                        <small>{cycle.description}</small>
                      </td>
                      <td>
                        {formatDate(cycle.schedule.periodStart)} –{" "}
                        {formatDate(cycle.schedule.periodEnd)}
                      </td>
                      <td>
                        <span
                          className={`status-pill status-${cycle.status.toLowerCase()}`}
                        >
                          {sentenceCase(cycle.status)}
                        </span>
                      </td>
                      <td>
                        <div className="cycle-progress-cell">
                          <span className="cycle-progress-track">
                            <span
                              style={{
                                width: `${Math.min(100, Math.max(0, cycle.progressPercent))}%`,
                              }}
                            />
                          </span>
                          <strong>{cycle.progressPercent}%</strong>
                        </div>
                      </td>
                      <td>
                        <div className="table-actions">
                          {cycle.status === "DRAFT" && canEdit && (
                            <button
                              type="button"
                              className="text-button"
                              onClick={() => {
                                setPreview(null);
                                setSelectedCycleId(cycle.id);
                                setEditing(cycle);
                              }}
                            >
                              Edit
                            </button>
                          )}
                          {cycle.status === "DRAFT" &&
                            has(authorities, "CYCLES:LAUNCH") && (
                              <button
                                type="button"
                                className="text-button"
                                onClick={() => void previewLaunch(cycle)}
                              >
                                Preview launch
                              </button>
                            )}
                          {cycle.status === "DRAFT" &&
                            has(authorities, "CYCLES:DELETE") && (
                              <button
                                type="button"
                                className={`danger-text${busy ? " is-loading" : ""}`}
                                disabled={busy}
                                onClick={() => void removeCycle(cycle)}
                              >
                                Delete
                              </button>
                            )}
                          {cycle.status === "LAUNCHED" &&
                            has(authorities, "CYCLES:RELEASE") && (
                              <button
                                type="button"
                                className={`text-button${busy ? " is-loading" : ""}`}
                                disabled={busy || !cycle.releaseReady}
                                title={
                                  cycle.releaseReady
                                    ? undefined
                                    : "All eligible employees must submit valid Self, L1, L2, and L3 reviews before release."
                                }
                                onClick={() =>
                                  void transition(cycle, "release")
                                }
                              >
                                Release
                              </button>
                            )}
                          {cycle.status === "RELEASED" &&
                            has(authorities, "CYCLES:CLOSE") && (
                              <button
                                type="button"
                                className={`text-button${busy ? " is-loading" : ""}`}
                                disabled={busy}
                                onClick={() => void transition(cycle, "close")}
                              >
                                Close
                              </button>
                            )}
                          {selectedCycleId !== cycle.id &&
                            has(authorities, "REVIEWER_ASSIGNMENT:VIEW") && (
                              <button
                                type="button"
                                className="text-button"
                                onClick={() => {
                                  setSelectedCycleId(cycle.id);
                                  setPreview(null);
                                }}
                              >
                                Reviewers
                              </button>
                            )}
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
          {!loading && cycles.length > 0 && (
            <PageControls
              page={page}
              size={20}
              total={total}
              onPage={setPage}
              loading={loading}
            />
          )}
        </section>
        {preview && selectedCycleId != null && (
          <section className="surface workflow-panel">
            <div className="workflow-panel-heading">
              <div>
                <h2>Launch preview</h2>
                <p>Included employees and launch validation results.</p>
              </div>
              {cycles.find((cycle) => cycle.id === selectedCycleId)?.status ===
                "DRAFT" &&
                has(authorities, "CYCLES:LAUNCH") && (
                  <button
                    className={`primary-button compact-button${busy ? " is-loading" : ""}`}
                    disabled={busy || preview.errors.length > 0}
                    onClick={() => {
                      const cycle = cycles.find(
                        (entry) => entry.id === selectedCycleId,
                      );
                      if (cycle) void launchCycle(cycle);
                    }}
                    type="button"
                  >
                    Launch cycle
                  </button>
                )}
            </div>
            <div className="plan-summary">
              <span>
                <strong>{preview.included.length}</strong> included
              </span>
              <span>
                <strong>{preview.skipped.length}</strong> skipped
              </span>
              <span>
                <strong>{preview.errors.length}</strong> blocking errors
              </span>
            </div>
            {preview.errors.length > 0 && (
              <IssueList title="Launch blockers" issues={preview.errors} />
            )}
            {preview.skipped.length > 0 && (
              <IssueList title="Skipped employees" issues={preview.skipped} />
            )}
          </section>
        )}
        {selectedCycleId != null &&
          has(authorities, "REVIEWER_ASSIGNMENT:VIEW") && (
            <ReviewerAssignmentPanel
              cycleId={selectedCycleId}
              authorities={authorities}
            />
          )}
        {selectedCycle && has(authorities, "CYCLE_PROGRESS:VIEW") && (
          <CycleProgressPanel
            key={selectedCycle.id}
            cycle={selectedCycle}
            authorities={authorities}
            onCycleUpdated={reloadCycles}
          />
        )}
      </div>
      <AppDialog dialog={dialog} onResolve={resolveDialog} />
    </>
  );
}

function CycleEditor({
  cycle,
  busy,
  onCancel,
  onSave,
}: {
  cycle: Cycle | null;
  busy: boolean;
  onCancel: () => void;
  onSave: (payload: {
    name: string;
    description: string;
    schedule: Cycle["schedule"];
    version?: number;
  }) => void;
}) {
  const [name, setName] = useState(cycle?.name ?? "");
  const [description, setDescription] = useState(cycle?.description ?? "");
  const [dates, setDates] = useState<Record<keyof Cycle["schedule"], string>>({
    periodStart: cycle?.schedule.periodStart ?? "",
    periodEnd: cycle?.schedule.periodEnd ?? "",
    goalSettingEnd: cycle?.schedule.goalSettingEnd ?? "",
    selfReviewEnd: cycle?.schedule.selfReviewEnd ?? "",
    l1ReviewEnd: cycle?.schedule.l1ReviewEnd ?? "",
    l2ReviewEnd: cycle?.schedule.l2ReviewEnd ?? "",
    l3ReviewEnd: cycle?.schedule.l3ReviewEnd ?? "",
  });
  const [localError, setLocalError] = useState("");
  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (Object.values(dates).some((value) => !value)) {
      setLocalError("Enter all required dates.");
      return;
    }
    if (!(
      dates.periodStart < dates.periodEnd &&
      dates.goalSettingEnd < dates.selfReviewEnd &&
      dates.selfReviewEnd < dates.l1ReviewEnd &&
      dates.l1ReviewEnd < dates.l2ReviewEnd &&
      dates.l2ReviewEnd < dates.l3ReviewEnd
    )) {
      setLocalError(
        "Review period and deadline order are invalid. Deadlines must follow goal setting, self review, first reviewer, second reviewer, and final reviewer.",
      );
      return;
    }
    setLocalError("");
    onSave({
      name: name.trim(),
      description: description.trim(),
      schedule: dates,
      ...(cycle ? { version: cycle.version } : {}),
    });
  }
  return (
    <section className="surface workflow-panel">
      <div className="workflow-panel-heading">
        <div>
          <h2>{cycle ? "Edit draft cycle" : "Create a cycle"}</h2>
          <p>All deadlines must follow the configured stage order.</p>
        </div>
      </div>
      <ErrorMessage>{localError}</ErrorMessage>
      <form className="cycle-form" onSubmit={submit}>
        <div className="form-grid">
          <label className="field-label">
            Cycle name
            <input
              required
              maxLength={150}
              value={name}
              onChange={(event) => setName(event.target.value)}
            />
          </label>
          <label className="field-label span-two">
            Description
            <textarea
              rows={2}
              maxLength={1000}
              value={description}
              onChange={(event) => setDescription(event.target.value)}
            />
          </label>
          {scheduleFields.map(([key, label]) => (
            <label className="field-label" key={key}>
              {label}
              <input
                required
                type="date"
                value={dates[key]}
                onChange={(event) =>
                  setDates((current) => ({
                    ...current,
                    [key]: event.target.value,
                  }))
                }
              />
            </label>
          ))}
        </div>
        <div className="inline-actions form-actions">
          <button
            className={`secondary-button${busy ? " is-loading" : ""}`}
            type="button"
            disabled={busy}
            onClick={onCancel}
          >
            Cancel
          </button>
          <button
            className={`primary-button${busy ? " is-loading" : ""}`}
            type="submit"
            disabled={busy}
          >
            {busy ? "Saving…" : cycle ? "Save changes" : "Create cycle"}
          </button>
        </div>
      </form>
    </section>
  );
}

function IssueList({
  title,
  issues,
}: {
  title: string;
  issues: { code: string; name: string; reason: string }[];
}) {
  return (
    <div className="issue-list">
      <h3>{title}</h3>
      {issues.map((issue, index) => (
        <div key={`${issue.code}-${index}`}>
          <strong>
            {issue.code} · {issue.name}
          </strong>
          <span>{issue.reason}</span>
        </div>
      ))}
    </div>
  );
}

function ReviewerAssignmentPanel({
  cycleId,
  authorities,
}: {
  cycleId: number;
  authorities: string[];
}) {
  const [assignments, setAssignments] = useState<ReviewerAssignment[]>([]);
  const [employees, setEmployees] = useState<EmployeeOption[]>([]);
  const [query, setQuery] = useState("");
  const [search] = useQueryParam("reviewerQ");
  const [page, setPage] = useQueryPage("reviewerPage");
  const updateQueryParams = useUpdateQueryParams();
  const [sort, setSort] = useQueryParam("reviewerSort", "employee:asc");
  const [total, setTotal] = useState(0);
  const [reviewerValues, setReviewerValues] = useState<
    Record<number, { l1: string; l2: string; l3: string }>
  >({});
  const [loading, setLoading] = useState(false);
  const [busyId, setBusyId] = useState<number | null>(null);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const canEdit = has(authorities, "REVIEWER_ASSIGNMENT:EDIT");
  const canImport = has(authorities, "REVIEWER_ASSIGNMENT:IMPORT");
  const canExport = has(authorities, "REVIEWER_ASSIGNMENT:EXPORT");
  const sortedAssignments = useMemo(
    () => sortRows(assignments, sort, reviewerSortFields, "employee"),
    [assignments, sort],
  );
  useEffect(() => {
    setQuery(search);
  }, [search]);

  const load = useCallback(
    async (searchTerm: string, requestedPage: number) => {
      setLoading(true);
      setError("");
      try {
        const [rows, employeePage] = await Promise.all([
          listReviewerAssignments(cycleId, searchTerm, requestedPage),
          listEmployeeOptions(),
        ]);
        setAssignments(rows.items);
        setTotal(rows.total);
        setEmployees(employeePage);
        setReviewerValues(
          Object.fromEntries(
            rows.items.map((row) => [
              row.employeeId,
              {
                l1: String(
                  employeePage.find(
                    (employee) => employee.employeeCode === row.l1Code,
                  )?.id ?? "",
                ),
                l2: String(
                  employeePage.find(
                    (employee) => employee.employeeCode === row.l2Code,
                  )?.id ?? "",
                ),
                l3: String(
                  employeePage.find(
                    (employee) => employee.employeeCode === row.l3Code,
                  )?.id ?? "",
                ),
              },
            ]),
          ),
        );
      } catch (reason) {
        setError(messageOf(reason));
      } finally {
        setLoading(false);
      }
    },
    [cycleId],
  );
  useEffect(() => {
    void load(search, page);
  }, [load, search, page]);

  async function saveAssignment(
    event: FormEvent<HTMLFormElement>,
    assignment: ReviewerAssignment,
  ) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    const l1 = Number(form.get("l1"));
    const l2 = Number(form.get("l2"));
    const l3 = Number(form.get("l3"));
    if (![l1, l2, l3].every((id) => Number.isInteger(id) && id > 0)) {
      setError("Select all three reviewers before saving.");
      return;
    }
    setBusyId(assignment.employeeId);
    setError("");
    try {
      const request: ReviewerAssignmentUpdate = {
        l1,
        l2,
        l3,
        reason: String(form.get("reason") ?? ""),
      };
      await saveReviewerAssignment(cycleId, assignment.employeeId, request);
      setNotice(`Reviewer assignments saved for ${assignment.employeeCode}.`);
      await load(search, page);
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setBusyId(null);
    }
  }

  async function exportAssignments() {
    setError("");
    try {
      const blob = await exportReviewerAssignments(cycleId);
      downloadBlob(blob, "reviewers.xlsx");
      setNotice("Reviewer assignments downloaded.");
    } catch (reason) {
      setError(messageOf(reason));
    }
  }

  async function importAssignments(file: File | undefined) {
    if (!file) return;
    setError("");
    setNotice("");
    setBusyId(-1);
    try {
      const result = await importReviewerAssignments(cycleId, file);
      setNotice(
        `${result.updated} reviewer assignment${result.updated === 1 ? "" : "s"} imported.`,
      );
      await load(search, page);
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setBusyId(null);
    }
  }

  return (
    <section className="surface workflow-panel">
      <div className="workflow-panel-heading">
        <div>
          <h2>Reviewer assignments</h2>
          <p>
            Assign first, second, and final reviewers for each cycle employee.
          </p>
        </div>
        <div className="inline-actions">
          <input
            className="search-input"
            aria-label="Search cycle employees"
            placeholder="Filter cycle employees"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            onKeyDown={(event) => {
              if (event.key === "Enter") {
                event.preventDefault();
                updateQueryParams({
                  reviewerQ: query.trim(),
                  reviewerPage: null,
                });
                if (page === 0) void load(query.trim(), 0);
              }
            }}
          />
          <button
            className={`secondary-button compact-button${loading ? " is-loading" : ""}`}
            type="button"
            disabled={loading}
            onClick={() => {
              updateQueryParams({
                reviewerQ: query.trim(),
                reviewerPage: null,
              });
              if (page === 0) void load(query.trim(), 0);
            }}
          >
            Search
          </button>
          {canExport && (
            <button
              className="secondary-button compact-button"
              type="button"
              onClick={() => void exportAssignments()}
            >
              Export XLSX
            </button>
          )}
          {canImport && (
            <label
              className={`secondary-button compact-button file-button${busyId === -1 ? " is-loading" : ""}`}
            >
              Import XLSX
              <input
                type="file"
                accept=".xlsx"
                disabled={busyId === -1}
                onChange={(event) => {
                  void importAssignments(event.target.files?.[0]);
                  event.currentTarget.value = "";
                }}
              />
            </label>
          )}
        </div>
      </div>
      <ErrorMessage>{error}</ErrorMessage>
      <SuccessMessage>{notice}</SuccessMessage>
      {!canEdit && (
        <p className="inline-note">You have view-only access to assignments.</p>
      )}
      {loading ? (
        <EmptyMessage>Loading assignments…</EmptyMessage>
      ) : assignments.length === 0 ? (
        <EmptyMessage>
          No employees are available for assignment in this cycle.
        </EmptyMessage>
      ) : (
        <div className="table-scroll">
          <table className="workflow-table reviewer-table">
            <thead>
              <tr>
                <SortHeader
                  field="employee"
                  label="Employee"
                  sort={sort}
                  onSort={(field) => toggleSort(setSort, field)}
                />
                <SortHeader
                  field="l1"
                  label="First reviewer"
                  sort={sort}
                  onSort={(field) => toggleSort(setSort, field)}
                />
                <SortHeader
                  field="l2"
                  label="Second reviewer"
                  sort={sort}
                  onSort={(field) => toggleSort(setSort, field)}
                />
                <SortHeader
                  field="l3"
                  label="Final reviewer (CEO)"
                  sort={sort}
                  onSort={(field) => toggleSort(setSort, field)}
                />
                {canEdit && <th>Action</th>}
              </tr>
            </thead>
            <tbody>
              {sortedAssignments.map((assignment) => (
                <tr key={assignment.employeeId}>
                  <td>
                    <strong>{assignment.employeeName}</strong>
                    <small>{assignment.employeeCode}</small>
                  </td>
                  {(["l1Code", "l2Code", "l3Code"] as const).map(
                    (field, index) => {
                      const name = `l${index + 1}` as "l1" | "l2" | "l3";
                      const currentId =
                        reviewerValues[assignment.employeeId]?.[name] ?? "";
                      const eligibleEmployees = employees
                        .filter((employee) =>
                          name === "l3"
                            ? employee.designationCode === "DIRECTOR"
                            : employee.designationCode !== "DIRECTOR",
                        )
                        .filter(
                          (employee) => employee.id !== assignment.employeeId,
                        );
                      const selectedEmployee = employees.find(
                        (employee) => String(employee.id) === currentId,
                      );
                      return (
                        <td key={field}>
                          {canEdit ? (
                            <select
                              aria-label={`${name.toUpperCase()} reviewer for ${assignment.employeeCode}`}
                              name={name}
                              form={`assign-${assignment.employeeId}`}
                              value={currentId}
                              onChange={(event) =>
                                setReviewerValues((current) => ({
                                  ...current,
                                  [assignment.employeeId]: {
                                    ...(current[assignment.employeeId] ?? {
                                      l1: "",
                                      l2: "",
                                      l3: "",
                                    }),
                                    [name]: event.target.value,
                                  },
                                }))
                              }
                            >
                              <option value="">Select reviewer</option>
                              {currentId &&
                                !eligibleEmployees.some(
                                  (employee) =>
                                    String(employee.id) === currentId,
                                ) && (
                                  <option value={currentId} disabled>
                                    {selectedEmployee
                                      ? `${selectedEmployee.employeeCode} · ${selectedEmployee.firstName} ${selectedEmployee.lastName}`
                                      : `Employee ${currentId}`}{" "}
                                    — choose an eligible active reviewer
                                  </option>
                                )}
                              {eligibleEmployees.map((employee) => (
                                <option value={employee.id} key={employee.id}>
                                  {employee.employeeCode} · {employee.firstName}{" "}
                                  {employee.lastName}
                                </option>
                              ))}
                            </select>
                          ) : (
                            assignment[field] || "—"
                          )}
                        </td>
                      );
                    },
                  )}
                  {canEdit && (
                    <td>
                      <form
                        id={`assign-${assignment.employeeId}`}
                        onSubmit={(event) =>
                          void saveAssignment(event, assignment)
                        }
                      >
                        <input type="hidden" name="reason" value="" />
                        <button
                          className={`primary-button compact-button${busyId === assignment.employeeId ? " is-loading" : ""}`}
                          disabled={busyId === assignment.employeeId}
                          type="submit"
                        >
                          {busyId === assignment.employeeId
                            ? "Saving…"
                            : "Save"}
                        </button>
                      </form>
                    </td>
                  )}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {!loading && assignments.length > 0 && (
        <PageControls
          page={page}
          size={20}
          total={total}
          onPage={setPage}
          loading={loading}
        />
      )}
    </section>
  );
}

function companyDateToday() {
  const parts = new Intl.DateTimeFormat("en-CA", {
    timeZone: "Asia/Kolkata",
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  }).formatToParts(new Date());
  const part = (type: string) =>
    parts.find((value) => value.type === type)?.value ?? "";
  return `${part("year")}-${part("month")}-${part("day")}`;
}

function laterDate(left: string, right: string) {
  return left > right ? left : right;
}

function CycleProgressPanel({
  cycle,
  authorities,
  onCycleUpdated,
}: {
  cycle: Cycle;
  authorities: string[];
  onCycleUpdated: () => Promise<void>;
}) {
  const [progress, setProgress] = useState<CycleProgress | null>(null);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [goalSettingEnd, setGoalSettingEnd] = useState("");
  const [stage, setStage] = useState<Stage>("SELF");
  const [deadline, setDeadline] = useState("");
  const [reopenForm, setReopenForm] = useState<{
    employeeCycleId: number;
    stage: Stage;
  } | null>(null);
  const [reopenReason, setReopenReason] = useState("");
  const [reopenDate, setReopenDate] = useState("");
  const cycleId = cycle.id;
  const today = companyDateToday();
  const goalSettingMin = laterDate(cycle.schedule.goalSettingEnd, today);
  const stageDeadlineByStage: Record<Stage, string> = {
    SELF: cycle.schedule.selfReviewEnd,
    L1: cycle.schedule.l1ReviewEnd,
    L2: cycle.schedule.l2ReviewEnd,
    L3: cycle.schedule.l3ReviewEnd,
  };
  const stageDeadlineMin = laterDate(stageDeadlineByStage[stage], today);

  const load = useCallback(async () => {
    setLoading(true);
    setError("");
    try {
      setProgress(await getCycleProgress(cycleId));
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setLoading(false);
    }
  }, [cycleId]);
  useEffect(() => {
    void load();
  }, [load]);

  async function extendCycle(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!goalSettingEnd && !deadline) {
      setError(
        "Choose a new goal-setting deadline or a review-stage deadline.",
      );
      return;
    }
    setBusy(true);
    setError("");
    setNotice("");
    try {
      const request: CycleExtensionRequest = {
        goalSettingEnd: goalSettingEnd || null,
        deadlines: deadline ? { [stage]: deadline } : {},
      };
      await extendCycleApi(cycleId, request);
      setNotice(
        "Deadline extension saved; later deadlines were moved forward to preserve the schedule.",
      );
      setGoalSettingEnd("");
      setDeadline("");
      await onCycleUpdated();
      await load();
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setBusy(false);
    }
  }

  async function reopen(employeeCycleId: number, stageToReopen: Stage) {
    if (!reopenReason.trim() || !reopenDate) {
      setError("A reason and new due date are required to reopen a stage.");
      return;
    }
    setBusy(true);
    setError("");
    setNotice("");
    try {
      const request: ReopenStageRequest = {
        stage: stageToReopen,
        reason: reopenReason.trim(),
        dueDate: reopenDate,
      };
      await reopenEmployeeStage(employeeCycleId, request);
      setNotice("Employee stage reopened.");
      setReopenForm(null);
      setReopenReason("");
      setReopenDate("");
      await load();
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="surface workflow-panel">
      <div className="workflow-panel-heading">
        <div>
          <h2>Cycle progress</h2>
          <p>Completion, overdue items, and available deadline actions.</p>
        </div>
        <button
          className={`secondary-button compact-button${loading ? " is-loading" : ""}`}
          type="button"
          disabled={loading}
          onClick={() => void load()}
        >
          Refresh
        </button>
      </div>
      <ErrorMessage>{error}</ErrorMessage>
      <SuccessMessage>{notice}</SuccessMessage>
      {loading ? (
        <EmptyMessage>Loading progress…</EmptyMessage>
      ) : !progress ? (
        <EmptyMessage>Progress is unavailable.</EmptyMessage>
      ) : (
        <>
          <div className="progress-overview">
            <div className="progress-meter">
              <span
                style={{
                  width: `${Math.min(100, Math.max(0, progress.percentComplete))}%`,
                }}
              />
            </div>
            <strong>{progress.percentComplete}% complete</strong>
            <div className="progress-counts">
              {Object.entries(progress.counts).map(([label, count]) => (
                <span key={label}>
                  {progressLabel(label)} <b>{count}</b>
                </span>
              ))}
            </div>
          </div>
          {has(authorities, "CYCLE_PROGRESS:EXTEND") && (
            <form
              className="extend-form"
              onSubmit={(event) => void extendCycle(event)}
            >
              <h3>Extend deadlines</h3>
              <div className="form-grid">
                <label className="field-label">
                  New goal-setting deadline
                  <input
                    type="date"
                    max="9999-12-31"
                    min={goalSettingMin}
                    value={goalSettingEnd}
                    onChange={(event) => setGoalSettingEnd(event.target.value)}
                  />
                </label>
                <label className="field-label">
                  Review stage
                  <select
                    value={stage}
                    onChange={(event) => setStage(event.target.value as Stage)}
                  >
                    {stages.map((option) => (
                      <option key={option} value={option}>
                        {appraisalStageLabels[option]}
                      </option>
                    ))}
                  </select>
                </label>
                <label className="field-label">
                  New stage deadline
                  <input
                    type="date"
                    max="9999-12-31"
                    min={stageDeadlineMin}
                    value={deadline}
                    onChange={(event) => setDeadline(event.target.value)}
                  />
                </label>
              </div>
              <p className="inline-note">
                Extending a deadline also moves every later deadline forward by
                the same number of days.
              </p>
              <button
                className={`secondary-button compact-button${busy ? " is-loading" : ""}`}
                disabled={busy}
                type="submit"
              >
                Extend selected deadlines
              </button>
            </form>
          )}
          {progress.overdue.length > 0 && (
            <div className="issue-list">
              <h3>Overdue stages</h3>
              {progress.overdue.map((item) => (
                <div className="overdue-row" key={item.employeeCycleId}>
                  <div>
                    <strong>
                      {item.employeeName} · {item.employeeCode}
                    </strong>
                    <span>
                      {appraisalStageLabels[item.stage]} · due{" "}
                      {formatDate(item.dueDate)}
                    </span>
                  </div>
                </div>
              ))}
            </div>
          )}
          {progress.reopenable.length > 0 && (
            <div className="issue-list">
              <h3>Submitted or missed stages</h3>
              {progress.reopenable.map((item) => {
                const isEditing =
                  reopenForm?.employeeCycleId === item.employeeCycleId &&
                  reopenForm.stage === item.stage;
                return (
                  <div
                    className="overdue-row"
                    key={`${item.employeeCycleId}-${item.stage}`}
                  >
                    <div>
                      <strong>
                        {item.employeeName} · {item.employeeCode}
                      </strong>
                      <span>
                        {appraisalStageLabels[item.stage]} ·{" "}
                        {sentenceCase(item.status)}
                      </span>
                    </div>
                    {has(authorities, "CYCLE_PROGRESS:REOPEN") &&
                      (isEditing ? (
                        <div className="reopen-controls">
                          <input
                            aria-label="New due date"
                            type="date"
                            value={reopenDate}
                            onChange={(event) =>
                              setReopenDate(event.target.value)
                            }
                          />
                          <input
                            aria-label="Reason for reopening"
                            placeholder="Reason"
                            maxLength={500}
                            value={reopenReason}
                            onChange={(event) =>
                              setReopenReason(event.target.value)
                            }
                          />
                          <button
                            type="button"
                            className={`primary-button compact-button${busy ? " is-loading" : ""}`}
                            disabled={busy}
                            onClick={() =>
                              void reopen(item.employeeCycleId, item.stage)
                            }
                          >
                            Reopen
                          </button>
                          <button
                            type="button"
                            className="text-button"
                            onClick={() => setReopenForm(null)}
                          >
                            Cancel
                          </button>
                        </div>
                      ) : (
                        <button
                          type="button"
                          className="text-button"
                          onClick={() => {
                            setReopenForm({
                              employeeCycleId: item.employeeCycleId,
                              stage: item.stage,
                            });
                            setReopenDate(dateAfterDays(7));
                          }}
                        >
                          Reopen stage
                        </button>
                      ))}
                  </div>
                );
              })}
            </div>
          )}
          {progress.skipped.length > 0 && (
            <IssueList
              title="Skipped employees"
              issues={progress.skipped.map((item) => ({
                code: item.employeeCode,
                name: item.employeeCode,
                reason: item.reason,
              }))}
            />
          )}
        </>
      )}
    </section>
  );
}
