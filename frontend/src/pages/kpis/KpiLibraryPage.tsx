import { useCallback, useEffect, useState, type FormEvent } from "react";
import {
  listCategories,
  listCategoryKpis,
  saveCategory,
  saveKpi,
  setLibraryItemActive,
} from "@/services/kpiService";
import {
  decideCustomKpiRequest,
  listPendingCustomKpiRequests,
} from "@/services/customKpiRequestService";
import { listDepartments } from "@/services/organizationService";
import {
  useQueryNumber,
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
import type { DepartmentOption, LibraryItem } from "@/types";
import {
  has,
  messageOf,
  type WorkflowProps,
} from "@/pages/shared/workflowShared";

export function KpiLibraryPage({ authorities }: WorkflowProps) {
  const { dialog, confirm, resolveDialog } = useAppDialog();
  const [departments, setDepartments] = useState<DepartmentOption[]>([]);
  const [departmentId] = useQueryParam("kpiDepartment");
  const [categories, setCategories] = useState<LibraryItem[]>([]);
  const [categoryTotal, setCategoryTotal] = useState(0);
  const [categoryPage, setCategoryPage] = useQueryPage("kpiCategoryPage");
  const [categoryQuery, setCategoryQuery] = useState("");
  const [categorySearch] = useQueryParam("kpiCategoryQ");
  const [categoryActiveFilter] = useQueryParam("kpiCategoryActive");
  const [categoryId, setCategoryId] = useQueryNumber("kpiCategory");
  const [kpis, setKpis] = useState<LibraryItem[]>([]);
  const [kpiTotal, setKpiTotal] = useState(0);
  const [kpiPage, setKpiPage] = useQueryPage("kpiPage");
  const [kpiQuery, setKpiQuery] = useState("");
  const [kpiSearch] = useQueryParam("kpiQ");
  const [kpiActiveFilter] = useQueryParam("kpiActive");
  const updateQueryParams = useUpdateQueryParams();
  const [kpiLoading, setKpiLoading] = useState(false);
  const [editor, setEditor] = useState<{
    kind: "category" | "kpi";
    item?: LibraryItem;
  } | null>(null);
  const [name, setName] = useState("");
  const [description, setDescription] = useState("");
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [loading, setLoading] = useState(false);
  const [busy, setBusy] = useState(false);
  const [customRequests, setCustomRequests] = useState<
    Awaited<ReturnType<typeof listPendingCustomKpiRequests>>
  >([]);
  const [customRequestsLoading, setCustomRequestsLoading] = useState(false);
  const [customRequestBusyId, setCustomRequestBusyId] = useState<number | null>(
    null,
  );
  const [customRequestComments, setCustomRequestComments] = useState<
    Record<number, string>
  >({});
  const [customRequestCategories, setCustomRequestCategories] = useState<
    Record<number, string>
  >({});
  const canCreate = has(authorities, "KPI_LIBRARY:CREATE");
  const canEdit = has(authorities, "KPI_LIBRARY:EDIT");
  const canDelete = has(authorities, "KPI_LIBRARY:DELETE");
  const canViewCustomRequests = has(authorities, "KPI_REQUESTS:VIEW");
  const canReviewCustomRequests = has(authorities, "KPI_REQUESTS:APPROVE");

  useEffect(() => {
    setCategoryQuery(categorySearch);
  }, [categorySearch]);
  useEffect(() => {
    setKpiQuery(kpiSearch);
  }, [kpiSearch]);

  const loadCustomRequests = useCallback(async () => {
    if (!canViewCustomRequests) {
      setCustomRequests([]);
      return;
    }
    setCustomRequestsLoading(true);
    setError("");
    try {
      setCustomRequests(await listPendingCustomKpiRequests());
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setCustomRequestsLoading(false);
    }
  }, [canViewCustomRequests]);

  useEffect(() => {
    void loadCustomRequests();
  }, [loadCustomRequests]);

  useEffect(() => {
    listDepartments()
      .then((result) => {
        setDepartments(result);
        updateQueryParams({
          kpiDepartment: (current) => current || String(result[0]?.id ?? ""),
        });
      })
      .catch((reason: unknown) => setError(messageOf(reason)));
  }, [updateQueryParams]);

  const libraryPageSize = 20;
  const loadCategories = useCallback(async () => {
    if (!departmentId) return;
    setLoading(true);
    setError("");
    try {
      const params = new URLSearchParams({
        page: String(categoryPage),
        size: String(libraryPageSize),
      });
      if (categorySearch) params.set("q", categorySearch);
      if (categoryActiveFilter) params.set("active", categoryActiveFilter);
      const result = await listCategories(departmentId, params);
      setCategories(result.items);
      setCategoryTotal(result.total);
      setCategoryId((current) =>
        current && result.items.some((item) => item.id === current)
          ? current
          : (result.items[0]?.id ?? null),
      );
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setLoading(false);
    }
  }, [categoryActiveFilter, categoryPage, categorySearch, departmentId]);
  useEffect(() => {
    void loadCategories();
  }, [loadCategories]);

  const loadKpis = useCallback(async () => {
    if (categoryId === null) {
      setKpis([]);
      setKpiTotal(0);
      return;
    }
    setKpiLoading(true);
    setError("");
    try {
      const params = new URLSearchParams({
        page: String(kpiPage),
        size: String(libraryPageSize),
      });
      if (kpiSearch) params.set("q", kpiSearch);
      if (kpiActiveFilter) params.set("active", kpiActiveFilter);
      const result = await listCategoryKpis(categoryId, params);
      setKpis(result.items);
      setKpiTotal(result.total);
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setKpiLoading(false);
    }
  }, [categoryId, kpiActiveFilter, kpiPage, kpiSearch]);
  useEffect(() => {
    void loadKpis();
  }, [loadKpis]);

  function openEditor(kind: "category" | "kpi", item?: LibraryItem) {
    setEditor({ kind, item });
    setName(item?.name ?? "");
    setDescription(item?.description ?? "");
  }
  async function saveItem(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!editor) return;
    setBusy(true);
    setError("");
    try {
      const payload = {
        name: name.trim(),
        description: description.trim(),
        ...(editor.item ? { version: editor.item.version } : {}),
      };
      if (editor.kind === "category") {
        await saveCategory(departmentId, editor.item?.id ?? null, payload);
        await loadCategories();
      } else {
        await saveKpi(categoryId, editor.item?.id ?? null, payload);
        await loadKpis();
      }
      setNotice(
        `${editor.kind === "category" ? "Category" : "KPI"} ${editor.item ? "updated" : "created"}.`,
      );
      setEditor(null);
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setBusy(false);
    }
  }
  async function toggleActive(kind: "category" | "kpi", item: LibraryItem) {
    if (
      item.active &&
      !(await confirm({
        title: `Deactivate ${kind}?`,
        message: `Deactivate "${item.name}"?`,
        tone: "warning",
        confirmText: `Deactivate ${kind}`,
      }))
    )
      return;
    setBusy(true);
    setError("");
    try {
      await setLibraryItemActive(kind, item.id, item.active);
      setNotice(
        `${kind === "category" ? "Category" : "KPI"} ${item.active ? "deactivated" : "reactivated"}.`,
      );
      if (kind === "category") await loadCategories();
      else await loadKpis();
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setBusy(false);
    }
  }

  async function decideCustomRequest(requestId: number, approve: boolean) {
    const comment = customRequestComments[requestId]?.trim() ?? "";
    const categoryId = Number(customRequestCategories[requestId]);
    if (!comment) {
      setError("Enter a review comment before deciding this request.");
      return;
    }
    if (approve && (!Number.isInteger(categoryId) || categoryId <= 0)) {
      setError("Select an active category before approving this request.");
      return;
    }
    setCustomRequestBusyId(requestId);
    setError("");
    setNotice("");
    try {
      await decideCustomKpiRequest(requestId, {
        approve,
        categoryId: approve ? categoryId : null,
        comment,
      });
      setCustomRequests((current) =>
        current.filter((request) => request.id !== requestId),
      );
      setNotice(`Custom KPI request ${approve ? "approved" : "rejected"}.`);
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setCustomRequestBusyId(null);
    }
  }

  return (
    <>
      <div className="workflow-stack">
        <ErrorMessage>{error}</ErrorMessage>
        <SuccessMessage>{notice}</SuccessMessage>
        {canViewCustomRequests && (
          <section className="surface workflow-panel">
            <div className="workflow-panel-heading">
              <div>
                <h2>Custom KPI requests</h2>
                <p>
                  Review employee proposals. Approved KPIs are added only to the
                  requester’s current appraisal.
                </p>
              </div>
              <div className="inline-actions">
                <span className="count-badge">{customRequests.length}</span>
                <button
                  type="button"
                  className={`secondary-button compact-button${customRequestsLoading ? " is-loading" : ""}`}
                  disabled={customRequestsLoading}
                  onClick={() => void loadCustomRequests()}
                >
                  Refresh
                </button>
              </div>
            </div>
            {customRequestsLoading ? (
              <EmptyMessage>Loading custom KPI requests…</EmptyMessage>
            ) : customRequests.length === 0 ? (
              <EmptyMessage>No pending custom KPI requests.</EmptyMessage>
            ) : (
              <div className="workflow-list">
                {customRequests.map((request) => (
                  <article className="request-card" key={request.id}>
                    <div>
                      <strong>
                        {request.proposedName} · {request.employeeName}
                      </strong>
                      <p>
                        {request.employeeCode} · {request.cycleName}
                      </p>
                      <p>{request.proposedDescription}</p>
                      <p>Suggested category: {request.suggestedCategory}</p>
                      <p>
                        <b>Measurement criteria:</b>{" "}
                        {request.measurementCriteria}
                      </p>
                      <p>
                        <b>Justification:</b> {request.justification}
                      </p>
                    </div>
                    {canReviewCustomRequests ? (
                      <>
                        <label className="field-label">
                          Active KPI category for this employee
                          <select
                            aria-label={`Category for ${request.proposedName}`}
                            value={customRequestCategories[request.id] ?? ""}
                            onChange={(event) =>
                              setCustomRequestCategories((current) => ({
                                ...current,
                                [request.id]: event.target.value,
                              }))
                            }
                          >
                            <option value="">Select category</option>
                            {request.availableCategories.map((category) => (
                              <option value={category.id} key={category.id}>
                                {category.name}
                              </option>
                            ))}
                          </select>
                        </label>
                        <label className="field-label">
                          Review comment
                          <textarea
                            required
                            rows={2}
                            maxLength={1000}
                            value={customRequestComments[request.id] ?? ""}
                            onChange={(event) =>
                              setCustomRequestComments((current) => ({
                                ...current,
                                [request.id]: event.target.value,
                              }))
                            }
                          />
                        </label>
                        <div className="inline-actions">
                          <button
                            type="button"
                            className={`primary-button compact-button${customRequestBusyId === request.id ? " is-loading" : ""}`}
                            disabled={
                              customRequestBusyId !== null ||
                              !customRequestCategories[request.id] ||
                              !customRequestComments[request.id]?.trim()
                            }
                            onClick={() =>
                              void decideCustomRequest(request.id, true)
                            }
                          >
                            Approve
                          </button>
                          <button
                            type="button"
                            className="secondary-button compact-button"
                            disabled={
                              customRequestBusyId !== null ||
                              !customRequestComments[request.id]?.trim()
                            }
                            onClick={() =>
                              void decideCustomRequest(request.id, false)
                            }
                          >
                            Reject
                          </button>
                        </div>
                      </>
                    ) : (
                      <p className="inline-note">View-only access.</p>
                    )}
                  </article>
                ))}
              </div>
            )}
          </section>
        )}
        <section className="surface workflow-panel">
          <div className="workflow-panel-heading">
            <label className="field-label compact-field">
              Department
              <select
                value={departmentId}
                onChange={(event) =>
                  updateQueryParams({
                    kpiDepartment: event.currentTarget.value,
                    kpiCategory: null,
                    kpiCategoryPage: null,
                    kpiPage: null,
                  })
                }
              >
                <option value="">Select department</option>
                {departments.map((department) => (
                  <option value={department.id} key={department.id}>
                    {department.name}
                  </option>
                ))}
              </select>
            </label>
          </div>
          <div className="library-columns">
            <section className="library-pane">
              <div className="workflow-panel-heading">
                <div>
                  <h3>Categories</h3>
                  <p>{categoryTotal} total</p>
                </div>
                <div className="inline-actions">
                  <input
                    className="search-input"
                    aria-label="Search categories"
                    placeholder="Search categories"
                    value={categoryQuery}
                    onChange={(event) => setCategoryQuery(event.target.value)}
                  />
                  <button
                    type="button"
                    className={`secondary-button compact-button${loading ? " is-loading" : ""}`}
                    disabled={loading}
                    onClick={() =>
                      updateQueryParams({
                        kpiCategoryQ: categoryQuery.trim(),
                        kpiCategoryPage: null,
                      })
                    }
                  >
                    Search
                  </button>
                  <select
                    aria-label="Filter categories by status"
                    value={categoryActiveFilter}
                    onChange={(event) =>
                      updateQueryParams({
                        kpiCategoryActive: event.target.value,
                        kpiCategoryPage: null,
                      })
                    }
                  >
                    <option value="">All statuses</option>
                    <option value="true">Active</option>
                    <option value="false">Inactive</option>
                  </select>
                  {canCreate && (
                    <button
                      type="button"
                      className="secondary-button compact-button"
                      disabled={!departmentId}
                      onClick={() => openEditor("category")}
                    >
                      Add category
                    </button>
                  )}
                </div>
              </div>
              {loading ? (
                <EmptyMessage>Loading categories…</EmptyMessage>
              ) : categories.length === 0 ? (
                <EmptyMessage>
                  {categorySearch
                    ? "No categories match this search."
                    : "No categories for this department."}
                </EmptyMessage>
              ) : (
                <div className="workflow-list">
                  {categories.map((category) => (
                    <div
                      key={category.id}
                      className={`library-item ${category.id === categoryId ? "selected" : ""}`}
                    >
                      <button
                        className="library-select"
                        type="button"
                        onClick={() => {
                          updateQueryParams({
                            kpiCategory: String(category.id),
                            kpiPage: null,
                            kpiQ: null,
                          });
                          setKpiQuery("");
                        }}
                      >
                        <strong>{category.name}</strong>
                        <span>{category.description || "No description"}</span>
                        <small
                          className={`status-pill ${category.active ? "status-progress" : "status-neutral"}`}
                        >
                          {category.active ? "Active" : "Inactive"}
                        </small>
                      </button>
                      <div className="inline-actions">
                        {canEdit && (
                          <button
                            type="button"
                            className="text-button"
                            onClick={() => openEditor("category", category)}
                          >
                            Edit
                          </button>
                        )}
                        {(category.active ? canDelete : canEdit) && (
                          <button
                            type="button"
                            className={`text-button${busy ? " is-loading" : ""}`}
                            disabled={busy}
                            onClick={() =>
                              void toggleActive("category", category)
                            }
                          >
                            {category.active ? "Deactivate" : "Reactivate"}
                          </button>
                        )}
                      </div>
                    </div>
                  ))}
                </div>
              )}
              {!loading && categories.length > 0 && (
                <PageControls
                  page={categoryPage}
                  size={libraryPageSize}
                  total={categoryTotal}
                  onPage={setCategoryPage}
                  loading={loading}
                />
              )}
            </section>
            <section className="library-pane">
              <div className="workflow-panel-heading">
                <div>
                  <h3>KPIs</h3>
                  <p>{kpiTotal} total</p>
                </div>
                <div className="inline-actions">
                  <input
                    className="search-input"
                    aria-label="Search KPIs"
                    placeholder="Search KPIs"
                    value={kpiQuery}
                    onChange={(event) => setKpiQuery(event.target.value)}
                  />
                  <button
                    type="button"
                    className={`secondary-button compact-button${kpiLoading ? " is-loading" : ""}`}
                    disabled={kpiLoading}
                    onClick={() =>
                      updateQueryParams({
                        kpiQ: kpiQuery.trim(),
                        kpiPage: null,
                      })
                    }
                  >
                    Search
                  </button>
                  <select
                    aria-label="Filter KPIs by status"
                    value={kpiActiveFilter}
                    onChange={(event) =>
                      updateQueryParams({
                        kpiActive: event.target.value,
                        kpiPage: null,
                      })
                    }
                  >
                    <option value="">All statuses</option>
                    <option value="true">Active</option>
                    <option value="false">Inactive</option>
                  </select>
                  {canCreate && categoryId !== null && (
                    <button
                      type="button"
                      className="secondary-button compact-button"
                      onClick={() => openEditor("kpi")}
                    >
                      Add KPI
                    </button>
                  )}
                </div>
              </div>
              {categoryId === null ? (
                <EmptyMessage>Select a category to view KPIs.</EmptyMessage>
              ) : kpiLoading ? (
                <EmptyMessage>Loading KPIs…</EmptyMessage>
              ) : kpis.length === 0 ? (
                <EmptyMessage>
                  {kpiSearch
                    ? "No KPIs match this search."
                    : "No KPIs in this category."}
                </EmptyMessage>
              ) : (
                <div className="workflow-list">
                  {kpis.map((kpi) => (
                    <article key={kpi.id} className="library-item">
                      <div className="library-select">
                        <strong>{kpi.name}</strong>
                        <span>{kpi.description || "No description"}</span>
                        <small
                          className={`status-pill ${kpi.active ? "status-progress" : "status-neutral"}`}
                        >
                          {kpi.active ? "Active" : "Inactive"}
                        </small>
                      </div>
                      <div className="inline-actions">
                        {canEdit && (
                          <button
                            type="button"
                            className="text-button"
                            onClick={() => openEditor("kpi", kpi)}
                          >
                            Edit
                          </button>
                        )}
                        {(kpi.active ? canDelete : canEdit) && (
                          <button
                            type="button"
                            className={`text-button${busy ? " is-loading" : ""}`}
                            disabled={busy}
                            onClick={() => void toggleActive("kpi", kpi)}
                          >
                            {kpi.active ? "Deactivate" : "Reactivate"}
                          </button>
                        )}
                      </div>
                    </article>
                  ))}
                </div>
              )}
              {!kpiLoading && kpis.length > 0 && (
                <PageControls
                  page={kpiPage}
                  size={libraryPageSize}
                  total={kpiTotal}
                  onPage={setKpiPage}
                  loading={kpiLoading}
                />
              )}
            </section>
          </div>
        </section>
        {editor && (
          <section className="surface workflow-panel">
            <div className="workflow-panel-heading">
              <div>
                <h2>
                  {editor.item ? "Edit" : "Add"} {editor.kind}
                </h2>
                <p>
                  Names and descriptions are visible in performance workflows.
                </p>
              </div>
              <button
                className="text-button"
                type="button"
                onClick={() => setEditor(null)}
              >
                Cancel
              </button>
            </div>
            <form
              className="form-grid"
              onSubmit={(event) => void saveItem(event)}
            >
              <label className="field-label">
                Name
                <input
                  required
                  maxLength={100}
                  value={name}
                  onChange={(event) => setName(event.target.value)}
                />
              </label>
              <label className="field-label">
                Description
                <textarea
                  rows={3}
                  maxLength={500}
                  value={description}
                  onChange={(event) => setDescription(event.target.value)}
                />
              </label>
              <div className="span-two">
                <button
                  className={`primary-button compact-button${busy ? " is-loading" : ""}`}
                  disabled={busy}
                  type="submit"
                >
                  {busy ? "Saving…" : "Save"}
                </button>
              </div>
            </form>
          </section>
        )}
      </div>
      <AppDialog dialog={dialog} onResolve={resolveDialog} />
    </>
  );
}
