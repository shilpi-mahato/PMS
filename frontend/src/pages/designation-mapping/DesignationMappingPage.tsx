import { useEffect, useState } from "react";
import {
  getDesignationMapping,
  saveDesignationMapping,
} from "@/services/designationMappingService";
import { listCategories, listCategoryKpis } from "@/services/kpiService";
import {
  listDepartments,
  listDesignations,
} from "@/services/organizationService";
import {
  useQueryPage,
  useQueryParam,
  useUpdateQueryParams,
} from "@/lib/useQueryParam";
import { EmptyMessage, ErrorMessage } from "@/components/Feedback";
import { AppDialog, useAppDialog } from "@/components/AppDialog";
import { PageControls } from "@/components/PageControls";
import type { DepartmentOption, DesignationOption, LibraryItem } from "@/types";
import type { DesignationMappingSaveRequest } from "@/types/requests";
import {
  has,
  messageOf,
  type WorkflowProps,
} from "@/pages/shared/workflowShared";

type MappingSelection = { weightage: string; kpis: Record<number, string> };

export function DesignationMappingPage({ authorities }: WorkflowProps) {
  const { dialog, showMessage, resolveDialog } = useAppDialog();
  const [departments, setDepartments] = useState<DepartmentOption[]>([]);
  const [departmentId] = useQueryParam("mappingDepartment");
  const [designations, setDesignations] = useState<DesignationOption[]>([]);
  const [designationId] = useQueryParam("mappingDesignation");
  const [categories, setCategories] = useState<LibraryItem[]>([]);
  const [categoryTotal, setCategoryTotal] = useState(0);
  const [categoryPage, setCategoryPage] = useQueryPage("mappingCategoryPage");
  const [categoryQuery, setCategoryQuery] = useState("");
  const [categorySearch] = useQueryParam("mappingCategoryQ");
  const categoryPageSize = 20;
  const kpiPageSize = 20;
  const updateQueryParams = useUpdateQueryParams();
  const [kpisByCategory, setKpisByCategory] = useState<
    Record<number, LibraryItem[]>
  >({});
  const [kpiTotals, setKpiTotals] = useState<Record<number, number>>({});
  const [kpiPages, setKpiPages] = useState<Record<number, number>>({});
  const [kpiLoadingByCategory, setKpiLoadingByCategory] = useState<
    Record<number, boolean>
  >({});
  const [kpiQueries, setKpiQueries] = useState<Record<number, string>>({});
  const [kpiSearchDrafts, setKpiSearchDrafts] = useState<
    Record<number, string>
  >({});
  const [selection, setSelection] = useState<Record<number, MappingSelection>>(
    {},
  );
  const [version, setVersion] = useState<number | null>(null);
  const [loading, setLoading] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const canEdit = has(authorities, "DESIGNATION_MAPPING:EDIT");
  const selectedCategories = Object.entries(selection);
  const totalWeightage = selectedCategories.reduce(
    (sum, [, value]) => sum + (Number(value.weightage) || 0),
    0,
  );
  const mappingInvalid =
    selectedCategories.length === 0 ||
    selectedCategories.some(
      ([, value]) => Object.keys(value.kpis).length === 0,
    ) ||
    totalWeightage !== 100;
  const visibleCategories = categories.filter(
    (category) => category.active || Boolean(selection[category.id]),
  );

  useEffect(() => {
    setCategoryQuery(categorySearch);
  }, [categorySearch]);

  useEffect(() => {
    listDepartments()
      .then((result) => {
        setDepartments(result);
        updateQueryParams({
          mappingDepartment: (current) =>
            current || String(result[0]?.id ?? ""),
        });
      })
      .catch((reason: unknown) => setError(messageOf(reason)));
  }, [updateQueryParams]);

  useEffect(() => {
    if (!departmentId) return;
    let active = true;
    setSelection({});
    setCategories([]);
    setCategoryQuery("");
    setKpisByCategory({});
    setKpiTotals({});
    setKpiPages({});
    setKpiLoadingByCategory({});
    setKpiQueries({});
    setKpiSearchDrafts({});
    listDesignations(departmentId)
      .then((result) => {
        if (active) setDesignations(result);
      })
      .catch((reason: unknown) => {
        if (active) setError(messageOf(reason));
      });
    return () => {
      active = false;
    };
  }, [departmentId]);

  useEffect(() => {
    if (!departmentId) return;
    let active = true;
    const params = new URLSearchParams({
      page: String(categoryPage),
      size: String(categoryPageSize),
    });
    if (categorySearch) params.set("q", categorySearch);
    listCategories(departmentId, params)
      .then((result) => {
        if (active) {
          setCategories(result.items);
          setCategoryTotal(result.total);
        }
      })
      .catch((reason: unknown) => {
        if (active) setError(messageOf(reason));
      });
    return () => {
      active = false;
    };
  }, [categoryPage, categorySearch, departmentId]);

  useEffect(() => {
    if (!designationId) return;
    let active = true;
    setLoading(true);
    setError("");
    getDesignationMapping(designationId)
      .then(async (result) => {
        if (!active) return;
        setVersion(result.version);
        const next: Record<number, MappingSelection> = {};
        result.categories.forEach((category) => {
          next[category.categoryId] = {
            weightage: String(category.weightage),
            kpis: Object.fromEntries(
              category.kpis.map((kpi) => [
                kpi.kpiId,
                kpi.targetDescription ?? "",
              ]),
            ),
          };
        });
        setSelection(next);
        const loaded = await Promise.all(
          result.categories.map(async (category) => {
            const response = await listCategoryKpis(
              category.categoryId,
              new URLSearchParams({ page: "0", size: String(kpiPageSize) }),
            );
            return [category.categoryId, response] as const;
          }),
        );
        if (active) {
          setKpisByCategory((current) => ({
            ...current,
            ...Object.fromEntries(
              loaded.map(([id, response]) => [id, response.items]),
            ),
          }));
          setKpiTotals((current) => ({
            ...current,
            ...Object.fromEntries(
              loaded.map(([id, response]) => [id, response.total]),
            ),
          }));
        }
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
  }, [designationId]);

  async function loadCategoryKpis(categoryId: number, page = 0, query = "") {
    const params = new URLSearchParams({
      page: String(page),
      size: String(kpiPageSize),
    });
    if (query) params.set("q", query);
    setKpiLoadingByCategory((current) => ({ ...current, [categoryId]: true }));
    try {
      const response = await listCategoryKpis(categoryId, params);
      setKpisByCategory((current) => ({
        ...current,
        [categoryId]: response.items,
      }));
      setKpiTotals((current) => ({ ...current, [categoryId]: response.total }));
      setKpiPages((current) => ({ ...current, [categoryId]: page }));
      setKpiQueries((current) => ({ ...current, [categoryId]: query }));
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setKpiLoadingByCategory((current) => ({
        ...current,
        [categoryId]: false,
      }));
    }
  }

  function toggleCategory(categoryId: number, checked: boolean) {
    if (checked) {
      setSelection((current) => ({
        ...current,
        [categoryId]: { weightage: "", kpis: {} },
      }));
      void loadCategoryKpis(categoryId);
    } else {
      setSelection((current) => {
        const next = { ...current };
        delete next[categoryId];
        return next;
      });
    }
  }

  function toggleKpi(categoryId: number, kpiId: number, target: string | null) {
    setSelection((current) => {
      const selected = current[categoryId];
      if (!selected) return current;
      const kpis = { ...selected.kpis };
      if (kpiId in kpis) delete kpis[kpiId];
      else kpis[kpiId] = target ?? "";
      return { ...current, [categoryId]: { ...selected, kpis } };
    });
  }

  async function saveMapping() {
    if (!designationId) return;
    const selected = selectedCategories;
    if (mappingInvalid) {
      setError(
        "Select at least one KPI for every category and make category weightages total 100%.",
      );
      return;
    }
    setBusy(true);
    setError("");
    try {
      const request: DesignationMappingSaveRequest = {
        version,
        categories: selected.map(([id, value]) => ({
          categoryId: Number(id),
          weightage: Number(value.weightage),
          kpis: Object.entries(value.kpis).map(
            ([kpiId, targetDescription]) => ({
              kpiId: Number(kpiId),
              targetDescription,
            }),
          ),
        })),
      };
      const result = await saveDesignationMapping(designationId, request);
      setVersion(result.version);
      await showMessage({
        title: "Mapping saved",
        message: "Designation KPI mapping saved successfully.",
        tone: "success",
      });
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
        <section className="surface workflow-panel designation-mapping-panel">
          <div className="workflow-panel-heading">
            <div>
              <h2>Mapping setup</h2>
              <p>
                Choose categories and KPIs, then assign category weightages
                totaling 100%.
              </p>
            </div>
            <div className="mapping-selectors">
              <label className="field-label">
                Department
                <select
                  value={departmentId}
                  onChange={(event) =>
                    updateQueryParams({
                      mappingDepartment: event.target.value,
                      mappingDesignation: null,
                      mappingCategoryPage: null,
                      mappingCategoryQ: null,
                    })
                  }
                >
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
                      mappingDesignation: event.currentTarget.value,
                      mappingCategoryPage: null,
                      mappingCategoryQ: null,
                    })
                  }
                >
                  <option value="">Select designation</option>
                  {designations.map((designation) => (
                    <option key={designation.id} value={designation.id}>
                      {designation.name}
                    </option>
                  ))}
                </select>
              </label>
            </div>
          </div>
          {!canEdit && (
            <p className="inline-note">
              You have view-only access to mappings.
            </p>
          )}
          {designationId && !loading && (
            <div className="mapping-search">
              <input
                className="search-input"
                aria-label="Search mapping categories"
                placeholder="Search mapping categories"
                value={categoryQuery}
                onChange={(event) => setCategoryQuery(event.target.value)}
              />
              <button
                type="button"
                className={`secondary-button compact-button${loading ? " is-loading" : ""}`}
                disabled={loading}
                onClick={() =>
                  updateQueryParams({
                    mappingCategoryQ: categoryQuery.trim(),
                    mappingCategoryPage: null,
                  })
                }
              >
                Search
              </button>
            </div>
          )}
          {!designationId ? (
            <EmptyMessage>
              Select a designation to view and edit its KPI mapping.
            </EmptyMessage>
          ) : loading ? (
            <EmptyMessage>Loading mapping…</EmptyMessage>
          ) : categories.length === 0 ? (
            <EmptyMessage>
              {categorySearch
                ? "No categories match this search."
                : "No categories are available for this department."}
            </EmptyMessage>
          ) : (
            <>
              <div className="mapping-list">
                {visibleCategories.map((category) => {
                  const selected = selection[category.id];
                  const options = (kpisByCategory[category.id] ?? []).filter(
                    (kpi) =>
                      kpi.active ||
                      Boolean(selected && kpi.id in selected.kpis),
                  );
                  return (
                    <article
                      className={`mapping-category ${selected ? "selected" : ""}`}
                      key={category.id}
                    >
                      <div className="mapping-category-top">
                        <label className="check-label">
                          <input
                            type="checkbox"
                            checked={!!selected}
                            disabled={!canEdit}
                            onChange={(event) =>
                              toggleCategory(category.id, event.target.checked)
                            }
                          />
                          <span>
                            <strong>
                              {category.name}
                              {!category.active && " · Inactive"}
                            </strong>
                            <small>{category.description}</small>
                          </span>
                        </label>
                        {selected && (
                          <label className="field-label weightage-field">
                            Category weightage (%)
                            <input
                              type="number"
                              min="0.01"
                              max="100"
                              step="0.01"
                              disabled={!canEdit}
                              value={selected.weightage}
                              onChange={(event) =>
                                setSelection((current) => ({
                                  ...current,
                                  [category.id]: {
                                    ...selected,
                                    weightage: event.target.value,
                                  },
                                }))
                              }
                            />
                          </label>
                        )}
                      </div>
                      {selected && (
                        <div className="mapping-kpis">
                          <div className="inline-actions">
                            <input
                              className="search-input"
                              aria-label={`Search KPIs in ${category.name}`}
                              placeholder="Search KPIs"
                              value={kpiSearchDrafts[category.id] ?? ""}
                              onChange={(event) =>
                                setKpiSearchDrafts((current) => ({
                                  ...current,
                                  [category.id]: event.target.value,
                                }))
                              }
                            />
                            <button
                              type="button"
                              className={`secondary-button compact-button${kpiLoadingByCategory[category.id] ? " is-loading" : ""}`}
                              disabled={
                                kpiLoadingByCategory[category.id] ?? false
                              }
                              onClick={() =>
                                void loadCategoryKpis(
                                  category.id,
                                  0,
                                  (kpiSearchDrafts[category.id] ?? "").trim(),
                                )
                              }
                            >
                              Search
                            </button>
                          </div>
                          {options.length === 0 ? (
                            <span className="inline-note">
                              {kpiLoadingByCategory[category.id]
                                ? "Loading KPIs…"
                                : kpiQueries[category.id]
                                  ? "No KPIs match this search."
                                  : "No active KPIs are available in this category."}
                            </span>
                          ) : (
                            options.map((kpi) => {
                              const checked = kpi.id in selected.kpis;
                              return (
                                <div className="mapping-kpi" key={kpi.id}>
                                  <label className="check-label">
                                    <input
                                      type="checkbox"
                                      checked={checked}
                                      disabled={!canEdit}
                                      onChange={() =>
                                        toggleKpi(
                                          category.id,
                                          kpi.id,
                                          kpi.description,
                                        )
                                      }
                                    />
                                    <span>
                                      <strong>
                                        {kpi.name}
                                        {!kpi.active && " · Inactive"}
                                      </strong>
                                      <small>{kpi.description}</small>
                                    </span>
                                  </label>
                                  {checked && (
                                    <label className="field-label">
                                      Target description
                                      <input
                                        maxLength={500}
                                        disabled={!canEdit}
                                        value={selected.kpis[kpi.id]}
                                        onChange={(event) =>
                                          setSelection((current) => ({
                                            ...current,
                                            [category.id]: {
                                              ...selected,
                                              kpis: {
                                                ...selected.kpis,
                                                [kpi.id]: event.target.value,
                                              },
                                            },
                                          }))
                                        }
                                      />
                                    </label>
                                  )}
                                </div>
                              );
                            })
                          )}
                          <PageControls
                            page={kpiPages[category.id] ?? 0}
                            size={kpiPageSize}
                            total={kpiTotals[category.id] ?? options.length}
                            onPage={(page) =>
                              void loadCategoryKpis(
                                category.id,
                                page,
                                kpiQueries[category.id] ?? "",
                              )
                            }
                            loading={kpiLoadingByCategory[category.id] ?? false}
                          />
                        </div>
                      )}
                    </article>
                  );
                })}
              </div>
              <PageControls
                page={categoryPage}
                size={categoryPageSize}
                total={categoryTotal}
                onPage={setCategoryPage}
              />
              {canEdit && (
                <div
                  className={`mapping-footer ${mappingInvalid ? "mapping-footer-invalid" : ""}`}
                >
                  <span>
                    Total category weightage{" "}
                    <strong aria-live="polite">
                      {totalWeightage.toFixed(2)}%
                    </strong>
                  </span>
                  <button
                    className={`primary-button${busy ? " is-loading" : ""}`}
                    type="button"
                    disabled={busy || mappingInvalid}
                    onClick={() => void saveMapping()}
                  >
                    {busy ? "Saving…" : "Save mapping"}
                  </button>
                </div>
              )}
            </>
          )}
        </section>
      </div>
      <AppDialog dialog={dialog} onResolve={resolveDialog} />
    </>
  );
}
