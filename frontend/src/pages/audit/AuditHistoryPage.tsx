import { useEffect, useMemo, useState, type FormEvent } from "react";
import { listAuditEntries } from "@/services/auditService";
import {
  useQueryPage,
  useQueryParam,
  useUpdateQueryParams,
} from "@/lib/useQueryParam";
import { EmptyMessage, ErrorMessage } from "@/components/Feedback";
import { PageControls } from "@/components/PageControls";
import { SortHeader } from "@/components/SortHeader";
import { sortRows, toggleSort } from "@/lib/tableSort";
import type { AuditEntry, PageResponse } from "@/types";
import { auditSortFields, messageOf } from "@/pages/shared/workflowShared";

export function AuditHistoryPage() {
  const [query] = useQueryParam("auditQ");
  const [entityType] = useQueryParam("auditEntity");
  const [action] = useQueryParam("auditAction");
  const [from] = useQueryParam("auditFrom");
  const [to] = useQueryParam("auditTo");
  const [draft, setDraft] = useState({ query, entityType, action, from, to });
  const [page, setPage] = useQueryPage("auditPage");
  const [sort, setSort] = useQueryParam("auditSort", "time:desc");
  const updateQueryParams = useUpdateQueryParams();
  const [refreshKey, setRefreshKey] = useState(0);
  const filters = useMemo(
    () => ({ query, entityType, action, from, to }),
    [query, entityType, action, from, to],
  );
  const [result, setResult] = useState<PageResponse<AuditEntry> | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const pageSize = 20;
  const sortedEntries = useMemo(
    () => sortRows(result?.items ?? [], sort, auditSortFields, "time"),
    [result, sort],
  );

  useEffect(() => {
    setDraft(filters);
  }, [filters]);

  useEffect(() => {
    let active = true;
    const params = new URLSearchParams({
      page: String(page),
      size: String(pageSize),
    });
    if (filters.query.trim()) params.set("q", filters.query.trim());
    if (filters.entityType.trim())
      params.set("entityType", filters.entityType.trim());
    if (filters.action.trim()) params.set("action", filters.action.trim());
    if (filters.from) params.set("from", filters.from);
    if (filters.to) params.set("to", filters.to);

    setLoading(true);
    setError("");
    listAuditEntries(params)
      .then((response) => {
        if (active) setResult(response);
      })
      .catch((reason: unknown) => {
        if (active) setError(messageOf(reason));
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [filters, page, refreshKey]);

  function applyFilters(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    updateQueryParams({
      auditQ: draft.query.trim(),
      auditEntity: draft.entityType.trim(),
      auditAction: draft.action.trim(),
      auditFrom: draft.from,
      auditTo: draft.to,
      auditPage: null,
    });
  }

  return (
    <div className="workflow-stack">
      <ErrorMessage>{error}</ErrorMessage>
      <section className="surface workflow-panel">
        <div className="workflow-panel-heading">
          <div>
            <h2>Recorded activity</h2>
            <p>
              Search recorded changes by actor, action, entity, description, or
              date.
            </p>
          </div>
          <button
            type="button"
            className={`secondary-button compact-button${loading ? " is-loading" : ""}`}
            disabled={loading}
            onClick={() => setRefreshKey((current) => current + 1)}
          >
            Refresh
          </button>
        </div>
        <form className="audit-filters" onSubmit={applyFilters}>
          <div className="audit-search">
            <label className="field-label">
              Search
              <input
                maxLength={100}
                value={draft.query}
                onChange={(event) =>
                  setDraft((current) => ({
                    ...current,
                    query: event.target.value,
                  }))
                }
              />
            </label>
            <button
              type="submit"
              className={`primary-button compact-button${loading ? " is-loading" : ""}`}
              disabled={loading}
            >
              Apply filters
            </button>
          </div>
          <label className="field-label">
            Entity type
            <input
              maxLength={50}
              value={draft.entityType}
              onChange={(event) =>
                setDraft((current) => ({
                  ...current,
                  entityType: event.target.value,
                }))
              }
            />
          </label>
          <label className="field-label">
            Action
            <input
              maxLength={50}
              value={draft.action}
              onChange={(event) =>
                setDraft((current) => ({
                  ...current,
                  action: event.target.value,
                }))
              }
            />
          </label>
          <label className="field-label">
            From
            <input
              type="date"
              value={draft.from}
              onChange={(event) =>
                setDraft((current) => ({
                  ...current,
                  from: event.target.value,
                }))
              }
            />
          </label>
          <label className="field-label">
            To
            <input
              type="date"
              value={draft.to}
              onChange={(event) =>
                setDraft((current) => ({ ...current, to: event.target.value }))
              }
            />
          </label>
        </form>
        {loading ? (
          <EmptyMessage>Loading audit entries…</EmptyMessage>
        ) : !result || result.items.length === 0 ? (
          <EmptyMessage>No audit entries match these filters.</EmptyMessage>
        ) : (
          <>
            <div className="table-scroll">
              <table className="workflow-table audit-table">
                <thead>
                  <tr>
                    <SortHeader
                      field="time"
                      label="When"
                      sort={sort}
                      onSort={(field) => toggleSort(setSort, field)}
                    />
                    <SortHeader
                      field="actor"
                      label="Who"
                      sort={sort}
                      onSort={(field) => toggleSort(setSort, field)}
                    />
                    <SortHeader
                      field="action"
                      label="Action"
                      sort={sort}
                      onSort={(field) => toggleSort(setSort, field)}
                    />
                    <SortHeader
                      field="entity"
                      label="Entity"
                      sort={sort}
                      onSort={(field) => toggleSort(setSort, field)}
                    />
                    <SortHeader
                      field="details"
                      label="Details"
                      sort={sort}
                      onSort={(field) => toggleSort(setSort, field)}
                    />
                  </tr>
                </thead>
                <tbody>
                  {sortedEntries.map((entry) => (
                    <tr key={entry.id}>
                      <td>{formatAuditTime(entry.performedAt)}</td>
                      <td>{entry.actor}</td>
                      <td>{entry.action.replaceAll("_", " ")}</td>
                      <td>
                        {entry.entityType} · {entry.entityId}
                      </td>
                      <td>{entry.description || "—"}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <PageControls
              page={page}
              size={pageSize}
              total={result.total}
              onPage={setPage}
              loading={loading}
            />
          </>
        )}
      </section>
    </div>
  );
}

function formatAuditTime(value: string) {
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : date.toLocaleString();
}
