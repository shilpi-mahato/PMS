import {
  lazy,
  Suspense,
  useCallback,
  useEffect,
  useMemo,
  useState,
} from "react";
import { listCycles } from "@/services/cycleService";
import {
  exportScores as exportScoresApi,
  getRatingDistribution,
  listScores,
} from "@/services/reportService";
import {
  listDepartments,
  listDesignations,
} from "@/services/organizationService";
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
import { PageControls } from "@/components/PageControls";
import { SortHeader } from "@/components/SortHeader";
import { sortRows, toggleSort } from "@/lib/tableSort";
import type {
  Cycle,
  DepartmentOption,
  DesignationOption,
  ScoreReportRow,
} from "@/types";
import {
  formatScore,
  has,
  messageOf,
  reportSortFields,
  sentenceCase,
  statusTone,
  downloadBlob,
  type WorkflowProps,
} from "@/pages/shared/workflowShared";
const RatingDistributionChart = lazy(() =>
  import("@/components/RatingDistributionChart").then((module) => ({
    default: module.RatingDistributionChart,
  })),
);

export function ReportsPage({ authorities }: WorkflowProps) {
  const [cycles, setCycles] = useState<Cycle[]>([]);
  const [cycleId] = useQueryParam("reportCycle");
  const [departmentId] = useQueryParam("reportDepartment");
  const [designationId] = useQueryParam("reportDesignation");
  const [query, setQuery] = useState("");
  const [reportSearch] = useQueryParam("reportQ");
  const [sort, setSort] = useQueryParam("reportSort", "employee:asc");
  const [departments, setDepartments] = useState<DepartmentOption[]>([]);
  const [designations, setDesignations] = useState<DesignationOption[]>([]);
  const [scores, setScores] = useState<ScoreReportRow[]>([]);
  const [reportPage, setReportPage] = useQueryPage("reportPage");
  const [reportTotal, setReportTotal] = useState(0);
  const reportPageSize = 20;
  const [distribution, setDistribution] = useState<Record<string, number>>({});
  const [loading, setLoading] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const updateQueryParams = useUpdateQueryParams();
  const canExport = has(authorities, "REPORTS:EXPORT");
  const sortedScores = useMemo(
    () => sortRows(scores, sort, reportSortFields, "employee"),
    [scores, sort],
  );

  useEffect(() => {
    setQuery(reportSearch);
  }, [reportSearch]);

  useEffect(() => {
    listCycles("page=0&size=100")
      .then((result) => {
        setCycles(result.items);
        updateQueryParams({
          reportCycle: (current) =>
            current || String(result.items[0]?.id ?? ""),
        });
      })
      .catch((reason: unknown) => setError(messageOf(reason)));
    listDepartments()
      .then(setDepartments)
      .catch((reason: unknown) => setError(messageOf(reason)));
  }, [updateQueryParams]);
  useEffect(() => {
    if (!departmentId) {
      setDesignations([]);
      updateQueryParams({ reportDesignation: null });
      return;
    }
    listDesignations(departmentId)
      .then(setDesignations)
      .catch((reason: unknown) => setError(messageOf(reason)));
  }, [departmentId, updateQueryParams]);

  const reportQuery = useMemo(() => {
    const params = new URLSearchParams({ cycleId });
    if (departmentId) params.set("departmentId", departmentId);
    if (designationId) params.set("designationId", designationId);
    if (reportSearch) params.set("q", reportSearch);
    return params.toString();
  }, [cycleId, departmentId, designationId, reportSearch]);

  const loadReport = useCallback(
    async (requestedPage = reportPage) => {
      if (!cycleId) return;
      setLoading(true);
      setError("");
      try {
        const [rows, chart] = await Promise.all([
          listScores(reportQuery, requestedPage, reportPageSize),
          getRatingDistribution(reportQuery),
        ]);
        setScores(rows.items);
        setReportTotal(rows.total);
        setDistribution(chart);
      } catch (reason) {
        setError(messageOf(reason));
      } finally {
        setLoading(false);
      }
    },
    [cycleId, reportPage, reportQuery],
  );
  useEffect(() => {
    void loadReport();
  }, [loadReport]);
  async function exportScores() {
    setBusy(true);
    setError("");
    try {
      const query = new URLSearchParams({ cycleId });
      if (departmentId) query.set("departmentId", departmentId);
      if (designationId) query.set("designationId", designationId);
      if (reportSearch) query.set("q", reportSearch);
      const blob = await exportScoresApi(query);
      downloadBlob(blob, "scores.xlsx");
      setNotice("Report downloaded.");
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setBusy(false);
    }
  }

  const distributionEntries = Object.entries(distribution).sort(
    ([a], [b]) => Number(a) - Number(b),
  );
  return (
    <div className="workflow-stack">
      <ErrorMessage>{error}</ErrorMessage>
      <SuccessMessage>{notice}</SuccessMessage>
      <section className="surface workflow-panel">
        <div className="workflow-panel-heading">
          <div>
            <h2>Performance reports</h2>
            <p>Review cycle scores and rating distribution.</p>
          </div>
          {canExport && (
            <button
              type="button"
              className={`secondary-button compact-button${busy ? " is-loading" : ""}`}
              disabled={!cycleId || busy}
              onClick={() => void exportScores()}
            >
              {busy ? "Preparing…" : "Export XLSX"}
            </button>
          )}
        </div>
        <div className="report-filters">
          <label className="field-label">
            Cycle
            <select
              value={cycleId}
              onChange={(event) =>
                updateQueryParams({
                  reportCycle: event.target.value,
                  reportPage: null,
                })
              }
            >
              <option value="">Select cycle</option>
              {cycles.map((cycle) => (
                <option key={cycle.id} value={cycle.id}>
                  {cycle.name} · {cycle.status}
                </option>
              ))}
            </select>
          </label>
          <label className="field-label">
            Department
            <select
              value={departmentId}
              onChange={(event) =>
                updateQueryParams({
                  reportDepartment: event.target.value,
                  reportDesignation: null,
                  reportPage: null,
                })
              }
            >
              <option value="">All departments</option>
              {departments.map((department) => (
                <option key={department.id} value={department.id}>
                  {department.name}
                </option>
              ))}
            </select>
          </label>
          <label className="field-label">
            Designation
            <select
              value={designationId}
              onChange={(event) =>
                updateQueryParams({
                  reportDesignation: event.target.value,
                  reportPage: null,
                })
              }
              disabled={!departmentId}
            >
              <option value="">All designations</option>
              {designations.map((designation) => (
                <option key={designation.id} value={designation.id}>
                  {designation.name}
                </option>
              ))}
            </select>
          </label>
          <div className="report-search">
            <label className="field-label">
              Search employee
              <input
                value={query}
                onChange={(event) => setQuery(event.target.value)}
                onKeyDown={(event) => {
                  if (event.key === "Enter") {
                    event.preventDefault();
                    updateQueryParams({
                      reportQ: query.trim(),
                      reportPage: null,
                    });
                  }
                }}
              />
            </label>
            <button
              type="button"
              className={`primary-button compact-button filter-button${loading ? " is-loading" : ""}`}
              disabled={!cycleId || loading}
              onClick={() => {
                updateQueryParams({
                  reportQ: query.trim(),
                  reportPage: null,
                });
                if (reportPage === 0) void loadReport(0);
              }}
            >
              Apply filters
            </button>
          </div>
        </div>
        <div className="distribution-chart">
          {loading ? (
            <EmptyMessage>Loading rating distribution…</EmptyMessage>
          ) : distributionEntries.length === 0 ? (
            <EmptyMessage>
              {cycleId
                ? "No rating distribution is available yet."
                : "Select a cycle to view rating distribution."}
            </EmptyMessage>
          ) : (
            <div
              role="img"
              aria-label="Rating distribution chart"
              className="distribution-chart-content"
            >
              <Suspense
                fallback={<div className="workflow-empty">Loading chart…</div>}
              >
                <RatingDistributionChart entries={distributionEntries} />
              </Suspense>
            </div>
          )}
        </div>
      </section>
      <section className="surface workflow-panel">
        <div className="workflow-panel-heading">
          <div>
            <h2>Score summary</h2>
            <p>
              {scores.length} result{scores.length === 1 ? "" : "s"} in the
              current selection.
            </p>
          </div>
          <button
            type="button"
            className={`secondary-button compact-button${loading ? " is-loading" : ""}`}
            onClick={() => void loadReport()}
            disabled={loading}
          >
            {loading ? "Loading…" : "Refresh"}
          </button>
        </div>
        {loading ? (
          <EmptyMessage>Loading scores…</EmptyMessage>
        ) : scores.length === 0 ? (
          <EmptyMessage>No score rows match this selection.</EmptyMessage>
        ) : (
          <>
            <div className="table-scroll">
              <table className="workflow-table report-table">
                <thead>
                  <tr>
                    <SortHeader
                      field="employee"
                      label="Employee"
                      sort={sort}
                      onSort={(field) => toggleSort(setSort, field)}
                    />
                    <SortHeader
                      field="department"
                      label="Department"
                      sort={sort}
                      onSort={(field) => toggleSort(setSort, field)}
                    />
                    <SortHeader
                      field="designation"
                      label="Designation"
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
                      field="self"
                      label="Self review"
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
                      label="Final reviewer"
                      sort={sort}
                      onSort={(field) => toggleSort(setSort, field)}
                    />
                    <SortHeader
                      field="final"
                      label="Final"
                      sort={sort}
                      onSort={(field) => toggleSort(setSort, field)}
                    />
                  </tr>
                </thead>
                <tbody>
                  {sortedScores.map((score) => (
                    <tr key={score.employeeCycleId}>
                      <td>
                        <strong>{score.employeeName}</strong>
                        <small>{score.employeeCode}</small>
                      </td>
                      <td>{score.department}</td>
                      <td>{score.designation}</td>
                      <td>
                        <span
                          className={`status-pill ${statusTone(score.progress)}`}
                        >
                          {sentenceCase(score.progress)}
                        </span>
                      </td>
                      <td>{formatScore(score.self)}</td>
                      <td>{formatScore(score.l1)}</td>
                      <td>{formatScore(score.l2)}</td>
                      <td>{formatScore(score.l3)}</td>
                      <td>
                        <strong>{formatScore(score.finalRating)}</strong>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <PageControls
              page={reportPage}
              size={reportPageSize}
              total={reportTotal}
              onPage={setReportPage}
              loading={loading}
            />
          </>
        )}
      </section>
    </div>
  );
}
