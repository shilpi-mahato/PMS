import {
  useCallback,
  useEffect,
  useRef,
  useState,
  type FormEvent,
} from "react";
import {
  createKpiRequest as createKpiRequestApi,
  decideKpiRequest as decideKpiRequestApi,
  getMyAppraisal,
  getReview,
  listKpiOptions,
  listKpiRequests,
  listMyAppraisals,
  listPendingReviews,
  markGoalsComplete,
  saveEvaluation,
} from "@/services/appraisalService";
import {
  listCustomKpiCategories,
  listEmployeeCustomKpiRequests,
  submitCustomKpiRequest,
} from "@/services/customKpiRequestService";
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
import type {
  AppraisalItem,
  AppraisalView,
  CustomKpiCategoryOption,
  CustomKpiRequest,
  Evaluation,
  KpiOption,
  KpiRequest,
  Stage,
} from "@/types";
import type {
  CustomKpiRequestCreate,
  EvaluationSaveRequest,
} from "@/types/requests";
import {
  appraisalStageLabels,
  formatDate,
  has,
  messageOf,
  sentenceCase,
  stages,
  statusTone,
  type WorkflowProps,
} from "@/pages/shared/workflowShared";

export function AppraisalWorkspace({
  authorities,
  mode,
}: WorkflowProps & { mode: "self" | "review" }) {
  const { dialog, confirm, resolveDialog } = useAppDialog();
  const [items, setItems] = useState<AppraisalItem[]>([]);
  const [total, setTotal] = useState(0);
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [query, setQuery] = useState("");
  const searchKey = mode === "review" ? "reviewQ" : "appraisalQ";
  const pageKey = mode === "review" ? "reviewPage" : "appraisalPage";
  const [search] = useQueryParam(searchKey);
  const [page, setPage] = useQueryPage(pageKey);
  const [stageFilterValue] = useQueryParam("reviewStage");
  const updateQueryParams = useUpdateQueryParams();
  const stageFilter = stages.find((stage) => stage === stageFilterValue) ?? "";
  const pageSize = 20;
  const submitSearch = () => {
    updateQueryParams({
      [searchKey]: query.trim(),
      [pageKey]: null,
    });
  };
  const [view, setView] = useState<AppraisalView | null>(null);
  const [busy, setBusy] = useState(false);
  const [loadingItems, setLoadingItems] = useState(true);
  const [loadingView, setLoadingView] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [comments, setComments] = useState("");
  const [overallScore, setOverallScore] = useState("");
  const [scoringMethod, setScoringMethod] = useState<"KPI_WISE" | "OVERALL">(
    "KPI_WISE",
  );
  const [ratings, setRatings] = useState<
    Record<number, { rating: string; comment: string }>
  >({});
  const [kpiOptions, setKpiOptions] = useState<KpiOption[]>([]);
  const [requestedKpi, setRequestedKpi] = useState("");
  const [requestReason, setRequestReason] = useState("");
  const [requests, setRequests] = useState<KpiRequest[]>([]);
  const [requestComments, setRequestComments] = useState<
    Record<number, string>
  >({});
  const [customRequests, setCustomRequests] = useState<CustomKpiRequest[]>([]);
  const [customCategories, setCustomCategories] = useState<
    CustomKpiCategoryOption[]
  >([]);
  const [customRequestsLoading, setCustomRequestsLoading] = useState(false);
  const [customProposedName, setCustomProposedName] = useState("");
  const [customDescription, setCustomDescription] = useState("");
  const [customSuggestedCategory, setCustomSuggestedCategory] = useState("");
  const [customMeasurementCriteria, setCustomMeasurementCriteria] =
    useState("");
  const [customJustification, setCustomJustification] = useState("");
  const listRequest = useRef<AbortController | null>(null);
  const hasNoSelfCycles =
    mode === "self" && !loadingItems && !error && total === 0 && !search.trim();
  const hasNoSelfMatches =
    mode === "self" &&
    !loadingItems &&
    !error &&
    items.length === 0 &&
    Boolean(search.trim());
  const hideSelfDetail =
    mode === "self" && !loadingItems && !error && items.length === 0;

  useEffect(() => {
    setQuery(search);
  }, [search]);

  const canEdit =
    mode === "self"
      ? has(authorities, "MY_APPRAISAL:EDIT")
      : has(authorities, "REVIEW_FORM:EDIT");
  const canSubmit =
    mode === "self"
      ? has(authorities, "MY_APPRAISAL:SUBMIT")
      : has(authorities, "REVIEW_FORM:SUBMIT");
  const canRequestKpi =
    mode === "self" && has(authorities, "MY_APPRAISAL:CREATE");
  const canDecideKpi =
    mode === "review" && has(authorities, "MY_REVIEWS:APPROVE");
  const activeStage: Stage =
    mode === "self"
      ? "SELF"
      : (items.find((item) => item.id === selectedId)?.stage ?? "L1");
  const usesOverallL3 = activeStage === "L3" && scoringMethod === "OVERALL";

  const loadItems = useCallback(async () => {
    listRequest.current?.abort();
    const controller = new AbortController();
    listRequest.current = controller;
    setLoadingItems(true);
    setError("");
    try {
      const params = new URLSearchParams({
        q: search,
        page: String(page),
        size: String(pageSize),
      });
      if (mode === "review" && stageFilter) params.set("stage", stageFilter);
      const result =
        mode === "self"
          ? await listMyAppraisals(params, controller.signal)
          : await listPendingReviews(params, controller.signal);
      if (controller.signal.aborted) return;
      setItems(result.items);
      setTotal(result.total);
      setSelectedId((current) =>
        current && result.items.some((item) => item.id === current)
          ? current
          : (result.items[0]?.id ?? null),
      );
    } catch (reason) {
      if (!controller.signal.aborted) setError(messageOf(reason));
    } finally {
      if (listRequest.current === controller) {
        listRequest.current = null;
        setLoadingItems(false);
      }
    }
  }, [mode, page, search, stageFilter]);

  useEffect(() => {
    void loadItems();
    return () => {
      const request = listRequest.current;
      listRequest.current = null;
      request?.abort();
    };
  }, [loadItems]);

  useEffect(() => {
    if (selectedId === null) {
      setView(null);
      return;
    }
    let active = true;
    setLoadingView(true);
    setError("");
    const request =
      mode === "self"
        ? getMyAppraisal(selectedId)
        : getReview(selectedId, activeStage);
    request
      .then((result) => {
        if (active) setView(result);
      })
      .catch((reason: unknown) => {
        if (active) setError(messageOf(reason));
      })
      .finally(() => {
        if (active) setLoadingView(false);
      });
    return () => {
      active = false;
    };
  }, [activeStage, mode, selectedId]);

  const evaluation: Evaluation | undefined = view?.evaluations.find(
    (entry) => entry.stage === activeStage,
  );
  const kpisByCategory = view?.kpis.reduce((groups, kpi) => {
    const items = groups.get(kpi.category) ?? [];
    items.push(kpi);
    groups.set(kpi.category, items);
    return groups;
  }, new Map<string, AppraisalView["kpis"]>());
  const priorEvaluations = view
    ? view.evaluations
        .filter(
          (entry) =>
            entry.stage !== activeStage &&
            (mode === "self" ||
              stages.indexOf(entry.stage) < stages.indexOf(activeStage)),
        )
        .sort(
          (left, right) =>
            stages.indexOf(left.stage) - stages.indexOf(right.stage),
        )
    : [];

  useEffect(() => {
    if (!view) return;
    setComments(evaluation?.comments ?? "");
    setScoringMethod(evaluation?.scoringMethod ?? "KPI_WISE");
    setOverallScore(
      evaluation?.draftOverallScore == null
        ? ""
        : String(evaluation.draftOverallScore),
    );
    const existing = new Map(
      (evaluation?.ratings ?? []).map((rating) => [rating.kpiId, rating]),
    );
    setRatings(
      Object.fromEntries(
        view.kpis.map((kpi) => {
          const rating = existing.get(kpi.id);
          return [
            kpi.id,
            {
              rating: rating?.rating == null ? "" : String(rating.rating),
              comment: rating?.comment ?? "",
            },
          ];
        }),
      ),
    );
  }, [evaluation, view]);

  useEffect(() => {
    if (!canDecideKpi) return;
    listKpiRequests()
      .then(setRequests)
      .catch((reason: unknown) => setError(messageOf(reason)));
  }, [canDecideKpi]);

  useEffect(() => {
    if (!canRequestKpi || selectedId === null || !view?.goalSettingOpen) {
      setKpiOptions([]);
      return;
    }
    listKpiOptions(selectedId)
      .then(setKpiOptions)
      .catch((reason: unknown) => setError(messageOf(reason)));
  }, [canRequestKpi, selectedId, view?.goalSettingOpen]);

  useEffect(() => {
    if (mode !== "self" || selectedId === null) {
      setCustomRequests([]);
      setCustomRequestsLoading(false);
      return;
    }
    let active = true;
    setCustomRequestsLoading(true);
    listEmployeeCustomKpiRequests(selectedId)
      .then((result) => {
        if (active) setCustomRequests(result);
      })
      .catch((reason: unknown) => {
        if (active) setError(messageOf(reason));
      })
      .finally(() => {
        if (active) setCustomRequestsLoading(false);
      });
    return () => {
      active = false;
    };
  }, [mode, selectedId]);

  useEffect(() => {
    if (!canRequestKpi || selectedId === null || !view?.goalSettingOpen) {
      setCustomCategories([]);
      return;
    }
    let active = true;
    listCustomKpiCategories(selectedId)
      .then((result) => {
        if (active) setCustomCategories(result);
      })
      .catch((reason: unknown) => {
        if (active) setError(messageOf(reason));
      });
    return () => {
      active = false;
    };
  }, [canRequestKpi, selectedId, view?.goalSettingOpen]);

  async function saveReview(submit: boolean) {
    if (!view) return;
    if (
      submit &&
      !(await confirm({
        title: "Submit review?",
        message: "You may not be able to edit this review afterward.",
        tone: "warning",
        confirmText: "Submit review",
      }))
    )
      return;
    setBusy(true);
    setError("");
    setNotice("");
    const body: EvaluationSaveRequest = {
      version: evaluation?.version ?? 0,
      comments,
      scoringMethod: activeStage === "L3" ? scoringMethod : null,
      overallScore: usesOverallL3 && overallScore ? Number(overallScore) : null,
      ratings: usesOverallL3
        ? []
        : view.kpis.map((kpi) => ({
            kpiId: kpi.id,
            rating: ratings[kpi.id]?.rating
              ? Number(ratings[kpi.id].rating)
              : null,
            comment: ratings[kpi.id]?.comment ?? "",
          })),
    };
    try {
      const updated = await saveEvaluation(
        mode,
        view.id,
        activeStage,
        submit,
        body,
      );
      setView(updated);
      setNotice(submit ? "Review submitted." : "Draft saved.");
      if (submit) await loadItems();
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setBusy(false);
    }
  }

  async function completeGoals() {
    if (selectedId === null) return;
    setBusy(true);
    setError("");
    try {
      await markGoalsComplete(selectedId);
      setView(await getMyAppraisal(selectedId));
      setNotice("Goal setting marked complete.");
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setBusy(false);
    }
  }

  async function changeScoringMethod(next: "KPI_WISE" | "OVERALL") {
    if (next === scoringMethod) return;
    const hasEntries =
      scoringMethod === "KPI_WISE"
        ? Object.values(ratings).some(
            (entry) => entry.rating !== "" || entry.comment.trim() !== "",
          )
        : overallScore !== "" || comments.trim() !== "";
    const confirmation =
      `Switch to ${next === "OVERALL" ? "overall" : "KPI-wise"} scoring? ` +
      "Entries for the current scoring method will be cleared.";
    if (
      hasEntries &&
      !(await confirm({
        title: "Change scoring method?",
        message: confirmation,
        tone: "warning",
        confirmText: `Switch to ${next === "OVERALL" ? "overall" : "KPI-wise"}`,
      }))
    )
      return;
    setScoringMethod(next);
    if (next === "OVERALL") {
      setRatings({});
    } else {
      setOverallScore("");
      setComments("");
    }
  }

  async function createKpiRequest(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (selectedId === null || !requestedKpi) return;
    setBusy(true);
    setError("");
    setNotice("");
    try {
      await createKpiRequestApi(selectedId, {
        kpiId: Number(requestedKpi),
        reason: requestReason,
      });
      setNotice("KPI request submitted to your first reviewer.");
      setRequestedKpi("");
      setRequestReason("");
      setKpiOptions([]);
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setBusy(false);
    }
  }

  async function createCustomKpiRequest(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (selectedId === null) return;
    const request: CustomKpiRequestCreate = {
      proposedName: customProposedName.trim(),
      description: customDescription.trim(),
      suggestedCategory: customSuggestedCategory.trim(),
      measurementCriteria: customMeasurementCriteria.trim(),
      justification: customJustification.trim(),
    };
    setBusy(true);
    setError("");
    setNotice("");
    try {
      await submitCustomKpiRequest(selectedId, request);
      setCustomRequests(await listEmployeeCustomKpiRequests(selectedId));
      setCustomProposedName("");
      setCustomDescription("");
      setCustomSuggestedCategory("");
      setCustomMeasurementCriteria("");
      setCustomJustification("");
      setNotice("Custom KPI request submitted to HR.");
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setBusy(false);
    }
  }

  async function decideKpiRequest(id: number, approve: boolean) {
    const comment = requestComments[id]?.trim();
    if (!comment) {
      setError(
        "Add a decision comment before responding to an extra KPI request.",
      );
      return;
    }
    setBusy(true);
    setError("");
    try {
      await decideKpiRequestApi(id, { approve, comment });
      setRequests((current) => current.filter((request) => request.id !== id));
      setNotice(`KPI request ${approve ? "approved" : "rejected"}.`);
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
        {canDecideKpi && (
          <section className="surface workflow-panel">
            <div className="workflow-panel-heading">
              <div>
                <h2>Extra KPI requests</h2>
                <p>Requests from employees in their goal-setting window.</p>
              </div>
              <span className="count-badge">{requests.length}</span>
            </div>
            {requests.length === 0 ? (
              <EmptyMessage>No pending KPI requests.</EmptyMessage>
            ) : (
              <div className="workflow-list">
                {requests.map((request) => (
                  <article className="request-card" key={request.id}>
                    <div>
                      <strong>
                        {request.employeeName} · {request.kpiName}
                      </strong>
                      <p>
                        {request.category} ·{" "}
                        {request.categoryWeightage === 0
                          ? "Tracking only · excluded from the final score"
                          : `Category weight ${request.categoryWeightage}%`}
                      </p>
                      <p>{request.reason}</p>
                    </div>
                    <label className="field-label">
                      Decision comment
                      <input
                        value={requestComments[request.id] ?? ""}
                        maxLength={1000}
                        onChange={(event) =>
                          setRequestComments((current) => ({
                            ...current,
                            [request.id]: event.target.value,
                          }))
                        }
                      />
                    </label>
                    <div className="inline-actions">
                      <button
                        className={`primary-button compact-button${busy ? " is-loading" : ""}`}
                        disabled={busy}
                        onClick={() => void decideKpiRequest(request.id, true)}
                        type="button"
                      >
                        Approve
                      </button>
                      <button
                        className={`secondary-button compact-button${busy ? " is-loading" : ""}`}
                        disabled={busy}
                        onClick={() => void decideKpiRequest(request.id, false)}
                        type="button"
                      >
                        Reject
                      </button>
                    </div>
                  </article>
                ))}
              </div>
            )}
          </section>
        )}
        {hasNoSelfCycles ? (
          <section
            className="surface workflow-panel workflow-empty-cycle"
            aria-label="No appraisal cycles"
            role="status"
          >
            <h2>No appraisal cycles</h2>
            <p>No appraisal cycles are assigned to you yet.</p>
          </section>
        ) : (
          <div
            className={`workflow-columns${mode === "self" ? " appraisal-self" : ""}${hasNoSelfMatches ? " appraisal-no-matches" : ""}`}
          >
            <section className="surface workflow-panel workflow-queue">
              <div className="workflow-panel-heading">
                <div>
                  <h2>{mode === "self" ? "Your cycles" : "Review queue"}</h2>
                  <p>
                    {mode === "self"
                      ? "Open a cycle to view its status and details."
                      : "Select an assigned review to continue."}
                  </p>
                </div>
                <button
                  type="button"
                  className={`secondary-button compact-button${loadingItems ? " is-loading" : ""}`}
                  onClick={() => void loadItems()}
                  disabled={loadingItems}
                >
                  Refresh
                </button>
              </div>
              <div className="review-queue-controls">
                <div
                  className="review-queue-search"
                  role="search"
                  aria-label={
                    mode === "self" ? "Search appraisals" : "Search reviews"
                  }
                >
                  <input
                    className="search-input"
                    aria-label={
                      mode === "self"
                        ? "Search your appraisals"
                        : "Search reviews"
                    }
                    placeholder={
                      mode === "self"
                        ? "Search cycles"
                        : "Search cycle or employee"
                    }
                    value={query}
                    onChange={(event) => setQuery(event.target.value)}
                    onKeyDown={(event) => {
                      if (event.key === "Enter") {
                        event.preventDefault();
                        submitSearch();
                      }
                    }}
                  />
                  <button
                    type="button"
                    className={`secondary-button compact-button${loadingItems ? " is-loading" : ""}`}
                    disabled={loadingItems}
                    onClick={submitSearch}
                  >
                    Search
                  </button>
                </div>
                {mode === "review" && (
                  <label className="review-stage-filter">
                    Review stage
                    <select
                      aria-label="Filter by stage"
                      value={stageFilter}
                      onChange={(event) =>
                        updateQueryParams({
                          reviewStage: event.target.value,
                          [pageKey]: null,
                        })
                      }
                    >
                      <option value="">All stages</option>
                      {stages.slice(1).map((stage) => (
                        <option key={stage} value={stage}>
                          {appraisalStageLabels[stage]}
                        </option>
                      ))}
                    </select>
                  </label>
                )}
              </div>
              {loadingItems ? (
                <EmptyMessage>Loading work items…</EmptyMessage>
              ) : items.length === 0 ? (
                <EmptyMessage>
                  {mode === "self" && search.trim()
                    ? "No matching cycles"
                    : mode === "self"
                      ? "No appraisal cycles are assigned to you yet."
                      : "No assigned reviews are waiting here."}
                </EmptyMessage>
              ) : (
                <div className="workflow-list">
                  {items.map((item) => (
                    <button
                      key={`${item.id}-${item.stage}`}
                      className={`queue-item ${selectedId === item.id ? "selected" : ""}`}
                      onClick={() => setSelectedId(item.id)}
                      type="button"
                    >
                      <span className="queue-item-top">
                        <strong>
                          {mode === "self" ? item.cycle : item.employeeName}
                        </strong>
                        {mode === "review" && (
                          <span
                            className={`status-pill ${statusTone(item.stage)}`}
                          >
                            {appraisalStageLabels[item.stage]}
                          </span>
                        )}
                      </span>
                      {mode === "self" ? (
                        <span
                          className={`status-pill ${statusTone(item.progress)}`}
                        >
                          {item.goalSettingOpen
                            ? "Goal setting open"
                            : sentenceCase(item.progress)}
                        </span>
                      ) : (
                        <span>{`${item.cycle} · ${item.employeeCode}`}</span>
                      )}
                      <small>Due {formatDate(item.dueDate)}</small>
                    </button>
                  ))}
                </div>
              )}
              {!loadingItems && items.length > 0 && (
                <PageControls
                  page={page}
                  size={pageSize}
                  total={total}
                  onPage={setPage}
                  loading={loadingItems}
                />
              )}
            </section>

            {!hideSelfDetail && (
              <section className="surface workflow-panel workflow-detail">
                {loadingView ? (
                  <EmptyMessage>Loading appraisal details…</EmptyMessage>
                ) : !view ? (
                  <EmptyMessage>
                    Select an item to see its details.
                  </EmptyMessage>
                ) : (
                  <>
                    <div className="workflow-panel-heading">
                      <div>
                        <h2>
                          {mode === "self" ? view.cycle : view.employeeName}
                        </h2>
                        <p>
                          {mode === "self"
                            ? `Employee code ${view.employeeCode} · ${appraisalStageLabels[activeStage]}`
                            : `${view.cycle} · ${view.employeeCode} · ${appraisalStageLabels[activeStage]} evaluation`}
                        </p>
                      </div>
                      <span
                        className={`status-pill ${statusTone(view.progress)}`}
                      >
                        {mode === "self"
                          ? view.goalSettingOpen
                            ? "Goal setting open"
                            : sentenceCase(view.progress)
                          : view.progress.replaceAll("_", " ")}
                      </span>
                    </div>
                    {mode === "self" && view.goalSettingOpen && (
                      <div className="inline-note">
                        <p>
                          Goal setting remains open through its deadline.
                          Self-review opens the following day; you can request
                          an additional KPI during this window.
                        </p>
                        {view.goalSettingCompleted ? (
                          <p role="status">Goals marked complete.</p>
                        ) : (
                          canEdit && (
                            <button
                              className={`secondary-button compact-button${busy ? " is-loading" : ""}`}
                              type="button"
                              disabled={busy}
                              onClick={() => void completeGoals()}
                            >
                              {busy ? "Saving…" : "Mark Goals Complete"}
                            </button>
                          )
                        )}
                      </div>
                    )}
                    {mode === "self" &&
                      !view.goalSettingOpen &&
                      view.goalSettingCompleted && (
                        <p className="inline-note" role="status">
                          Goals marked complete.
                        </p>
                      )}
                    {mode === "self" && view.finalRating != null && (
                      <section
                        className="released-result"
                        aria-label="Released appraisal result"
                      >
                        <div className="released-result-heading">
                          <div>
                            <h3>Released result</h3>
                            <span>Final rating</span>
                          </div>
                          <strong>{view.finalRating.toFixed(2)}</strong>
                        </div>
                        <div className="reviewer-score-grid">
                          {view.evaluations
                            .filter(
                              (entry) =>
                                entry.stage !== "SELF" && entry.score != null,
                            )
                            .sort(
                              (left, right) =>
                                stages.indexOf(left.stage) -
                                stages.indexOf(right.stage),
                            )
                            .map((entry) => (
                              <div className="reviewer-score" key={entry.stage}>
                                <span>
                                  {appraisalStageLabels[entry.stage]} score
                                </span>
                                <strong>{entry.score?.toFixed(2)}</strong>
                              </div>
                            ))}
                        </div>
                      </section>
                    )}
                    <div
                      className="deadline-strip"
                      aria-label="Review deadlines"
                    >
                      {stages.map(
                        (stage) =>
                          view.deadlines[stage] && (
                            <span key={stage}>
                              <b>
                                {mode === "self"
                                  ? appraisalStageLabels[stage]
                                  : appraisalStageLabels[stage]}
                              </b>
                              <time dateTime={view.deadlines[stage]}>
                                {formatDate(view.deadlines[stage]!)}
                              </time>
                            </span>
                          ),
                      )}
                    </div>
                    {activeStage === "L3" && (
                      <label className="field-label">
                        Final reviewer scoring method
                        <select
                          disabled={!canEdit || !view.editable}
                          value={scoringMethod}
                          onChange={(event) =>
                            void changeScoringMethod(
                              event.target.value as "KPI_WISE" | "OVERALL",
                            )
                          }
                        >
                          <option value="KPI_WISE">KPI-wise</option>
                          <option value="OVERALL">Overall</option>
                        </select>
                      </label>
                    )}
                    {priorEvaluations.length > 0 && (
                      <section
                        className="prior-review-summary"
                        aria-label="Previous submitted reviews"
                      >
                        <h3>
                          {mode === "self"
                            ? "Reviewer feedback"
                            : "Previous submitted reviews"}
                        </h3>
                        {priorEvaluations.map((entry) => (
                          <article
                            className="prior-review-item"
                            key={entry.stage}
                          >
                            <div>
                              <strong>
                                {mode === "self"
                                  ? appraisalStageLabels[entry.stage]
                                  : appraisalStageLabels[entry.stage]}
                              </strong>
                              {entry.score != null &&
                                !(
                                  mode === "self" && view.finalRating != null
                                ) && (
                                  <span>Score {entry.score.toFixed(2)}</span>
                                )}
                            </div>
                            {entry.comments && <p>{entry.comments}</p>}
                          </article>
                        ))}
                      </section>
                    )}
                    {usesOverallL3 ? (
                      <div className="scoring-mode-note">
                        This final-reviewer evaluation uses one overall score;
                        individual KPI ratings are not part of this stage.
                      </div>
                    ) : view.kpis.length === 0 ? (
                      <EmptyMessage>
                        No KPI items are assigned to this appraisal.
                      </EmptyMessage>
                    ) : (
                      <div className="evaluation-list">
                        {Array.from(kpisByCategory ?? []).map(
                          ([category, kpis]) => (
                            <section
                              className="evaluation-category"
                              key={category}
                            >
                              <div className="evaluation-category-heading">
                                <h3>{category}</h3>
                              </div>
                              {kpis.map((kpi) => (
                                <article
                                  className="evaluation-card"
                                  key={kpi.id}
                                >
                                  <div className="evaluation-card-heading">
                                    <div>
                                      <h3>
                                        {kpi.name}
                                        {kpi.additional ? " · Additional" : ""}
                                      </h3>
                                    </div>
                                    <span className="weightage">
                                      {kpi.weightage === 0
                                        ? "Supplemental · not scored"
                                        : `${mode === "self" ? "Weight: " : ""}${kpi.weightage}%`}
                                    </span>
                                  </div>
                                  {kpi.description && (
                                    <p className="kpi-description">
                                      {kpi.description}
                                    </p>
                                  )}
                                  {kpi.target && (
                                    <p className="kpi-target">
                                      <b>Target:</b> {kpi.target}
                                    </p>
                                  )}
                                  {priorEvaluations.some((entry) =>
                                    entry.ratings.some(
                                      (rating) =>
                                        rating.kpiId === kpi.id &&
                                        (rating.rating != null ||
                                          Boolean(rating.comment?.trim())),
                                    ),
                                  ) && (
                                    <div className="prior-kpi-ratings">
                                      <span>Previous ratings</span>
                                      {priorEvaluations.map((entry) => {
                                        const priorRating = entry.ratings.find(
                                          (rating) => rating.kpiId === kpi.id,
                                        );
                                        if (
                                          !priorRating ||
                                          (priorRating.rating == null &&
                                            !priorRating.comment?.trim())
                                        )
                                          return null;
                                        return (
                                          <div
                                            className="prior-kpi-rating"
                                            key={entry.stage}
                                          >
                                            <strong>
                                              {
                                                appraisalStageLabels[
                                                  entry.stage
                                                ]
                                              }
                                            </strong>
                                            {priorRating.rating != null && (
                                              <span>
                                                Rating {priorRating.rating}
                                              </span>
                                            )}
                                            {priorRating.comment && (
                                              <p>{priorRating.comment}</p>
                                            )}
                                          </div>
                                        );
                                      })}
                                    </div>
                                  )}
                                  <div className="form-grid">
                                    <label className="field-label">
                                      Rating (1–5)
                                      <select
                                        disabled={!canEdit || !view.editable}
                                        value={ratings[kpi.id]?.rating ?? ""}
                                        onChange={(event) =>
                                          setRatings((current) => ({
                                            ...current,
                                            [kpi.id]: {
                                              ...current[kpi.id],
                                              rating: event.target.value,
                                              comment:
                                                current[kpi.id]?.comment ?? "",
                                            },
                                          }))
                                        }
                                      >
                                        <option value="">Not rated</option>
                                        {[1, 2, 3, 4, 5].map((score) => (
                                          <option key={score} value={score}>
                                            {score}
                                          </option>
                                        ))}
                                      </select>
                                    </label>
                                    <label className="field-label">
                                      KPI comment
                                      <textarea
                                        disabled={!canEdit || !view.editable}
                                        rows={2}
                                        maxLength={2000}
                                        value={ratings[kpi.id]?.comment ?? ""}
                                        onChange={(event) =>
                                          setRatings((current) => ({
                                            ...current,
                                            [kpi.id]: {
                                              ...current[kpi.id],
                                              rating:
                                                current[kpi.id]?.rating ?? "",
                                              comment: event.target.value,
                                            },
                                          }))
                                        }
                                      />
                                    </label>
                                  </div>
                                </article>
                              ))}
                            </section>
                          ),
                        )}
                      </div>
                    )}
                    {usesOverallL3 && (
                      <label className="field-label overall-field">
                        Overall score (1–5)
                        <input
                          type="number"
                          min="1"
                          max="5"
                          step="1"
                          disabled={!canEdit || !view.editable}
                          value={overallScore}
                          onChange={(event) =>
                            setOverallScore(event.target.value)
                          }
                        />
                      </label>
                    )}
                    {(activeStage !== "L3" || usesOverallL3) && (
                      <label className="field-label overall-field">
                        Overall comments
                        <textarea
                          rows={4}
                          maxLength={2000}
                          disabled={!canEdit || !view.editable}
                          value={comments}
                          onChange={(event) => setComments(event.target.value)}
                        />
                      </label>
                    )}
                    {mode === "review" && view.finalRating != null && (
                      <div className="final-rating">
                        Final rating{" "}
                        <strong>{view.finalRating.toFixed(2)}</strong>
                      </div>
                    )}
                    {view.editable && (canEdit || canSubmit) && (
                      <div className="inline-actions form-actions">
                        {canEdit && (
                          <button
                            className={`secondary-button${busy ? " is-loading" : ""}`}
                            disabled={busy}
                            onClick={() => void saveReview(false)}
                            type="button"
                          >
                            Save draft
                          </button>
                        )}
                        {canSubmit && (
                          <button
                            className={`primary-button${busy ? " is-loading" : ""}`}
                            disabled={busy}
                            onClick={() => void saveReview(true)}
                            type="button"
                          >
                            {busy ? "Saving…" : "Submit review"}
                          </button>
                        )}
                      </div>
                    )}
                    {canRequestKpi &&
                      view.goalSettingOpen &&
                      kpiOptions.length > 0 && (
                        <form
                          className="request-form"
                          onSubmit={(event) => void createKpiRequest(event)}
                        >
                          <h3>Request an additional KPI</h3>
                          <div className="form-grid">
                            <label className="field-label">
                              KPI
                              <select
                                required
                                value={requestedKpi}
                                onChange={(event) =>
                                  setRequestedKpi(event.target.value)
                                }
                              >
                                <option value="">
                                  Select an available KPI
                                </option>
                                {kpiOptions.map((option) => (
                                  <option
                                    key={option.kpiId}
                                    value={option.kpiId}
                                  >
                                    {option.category} · {option.name} ·{" "}
                                    {option.categoryWeightage === 0
                                      ? "supplemental, not scored"
                                      : `weight ${option.categoryWeightage}%`}
                                  </option>
                                ))}
                              </select>
                            </label>
                            <label className="field-label">
                              Reason
                              <input
                                required
                                maxLength={1000}
                                value={requestReason}
                                onChange={(event) =>
                                  setRequestReason(event.target.value)
                                }
                              />
                            </label>
                          </div>
                          <button
                            className={`secondary-button compact-button${busy ? " is-loading" : ""}`}
                            disabled={busy}
                            type="submit"
                          >
                            Send request
                          </button>
                        </form>
                      )}
                    {mode === "self" &&
                      canRequestKpi &&
                      view.goalSettingOpen && (
                        <form
                          className="request-form"
                          onSubmit={(event) =>
                            void createCustomKpiRequest(event)
                          }
                        >
                          <h3>Request a custom KPI</h3>
                          <p>
                            Use this form when the KPI is not available in the
                            existing list. HR will review it for this cycle.
                          </p>
                          <div className="form-grid">
                            <label className="field-label">
                              Proposed KPI name
                              <input
                                required
                                maxLength={150}
                                value={customProposedName}
                                onChange={(event) =>
                                  setCustomProposedName(event.target.value)
                                }
                              />
                            </label>
                            <label className="field-label">
                              Suggested category
                              <input
                                required
                                maxLength={100}
                                list="custom-kpi-categories"
                                value={customSuggestedCategory}
                                onChange={(event) =>
                                  setCustomSuggestedCategory(event.target.value)
                                }
                              />
                              <datalist id="custom-kpi-categories">
                                {customCategories.map((category) => (
                                  <option
                                    key={category.id}
                                    value={category.name}
                                  />
                                ))}
                              </datalist>
                            </label>
                            <label className="field-label span-two">
                              Description
                              <textarea
                                required
                                rows={3}
                                maxLength={1000}
                                value={customDescription}
                                onChange={(event) =>
                                  setCustomDescription(event.target.value)
                                }
                              />
                            </label>
                            <label className="field-label span-two">
                              Measurement criteria
                              <textarea
                                required
                                rows={2}
                                maxLength={500}
                                value={customMeasurementCriteria}
                                onChange={(event) =>
                                  setCustomMeasurementCriteria(
                                    event.target.value,
                                  )
                                }
                              />
                            </label>
                            <label className="field-label span-two">
                              Justification
                              <textarea
                                required
                                rows={2}
                                maxLength={1000}
                                value={customJustification}
                                onChange={(event) =>
                                  setCustomJustification(event.target.value)
                                }
                              />
                            </label>
                          </div>
                          <button
                            className={`secondary-button compact-button${busy ? " is-loading" : ""}`}
                            disabled={busy}
                            type="submit"
                          >
                            {busy ? "Submitting…" : "Submit custom KPI request"}
                          </button>
                        </form>
                      )}
                    {mode === "self" && (
                      <section
                        className="request-form"
                        aria-label="Custom KPI request history"
                      >
                        <h3>Your custom KPI requests</h3>
                        {customRequestsLoading ? (
                          <EmptyMessage>Loading request history…</EmptyMessage>
                        ) : customRequests.length === 0 ? (
                          <EmptyMessage>
                            You have not submitted a custom KPI request for this
                            cycle.
                          </EmptyMessage>
                        ) : (
                          <div className="workflow-list">
                            {customRequests.map((request) => (
                              <article
                                className="request-card"
                                key={request.id}
                              >
                                <div>
                                  <strong>{request.proposedName}</strong>
                                  <p>
                                    {request.suggestedCategory} ·{" "}
                                    {sentenceCase(request.status)}
                                    {request.resolvedCategory &&
                                      request.resolvedCategory !==
                                        request.suggestedCategory &&
                                      ` · placed in ${request.resolvedCategory}`}
                                  </p>
                                  <p>{request.proposedDescription}</p>
                                  {request.reviewComment && (
                                    <p>
                                      <b>HR comment:</b> {request.reviewComment}
                                    </p>
                                  )}
                                </div>
                              </article>
                            ))}
                          </div>
                        )}
                      </section>
                    )}
                  </>
                )}
              </section>
            )}
          </div>
        )}
      </div>
      <AppDialog dialog={dialog} onResolve={resolveDialog} />
    </>
  );
}
