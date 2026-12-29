import {
  useCallback,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from "react";
import type { AppraisalItem, CurrentUser, Cycle } from "@/types";
import {
  listMyAppraisals,
  listPendingReviews,
} from "@/services/appraisalService";
import { listCycles } from "@/services/cycleService";
import type { PageId } from "@/routes/types";
import {
  AppraisalWorkspace,
  CycleManagementPage,
  DesignationMappingPage,
  EmployeeDirectoryPage,
  KpiLibraryPage,
  NotificationsPage,
  AuditHistoryPage,
  ReportsPage,
  UserAdministrationPage,
  AccessControlPage,
} from "@/pages/WorkflowPages";
import { displayName } from "@/lib/userDisplay";
import {
  ArrowIcon,
  CalendarIcon,
  ChartIcon,
  CheckIcon,
  LayersIcon,
  PersonIcon,
  RefreshIcon,
  ReviewIcon,
  ShieldIcon,
} from "@/components/icons/AppIcons";

export function WorkspacePage({
  page,
  user,
  onNavigate,
}: {
  page: PageId;
  user: CurrentUser;
  onNavigate: (page: PageId) => void;
}) {
  const [cycles, setCycles] = useState<Cycle[]>([]);
  const [appraisals, setAppraisals] = useState<AppraisalItem[]>([]);
  const [reviews, setReviews] = useState<AppraisalItem[]>([]);
  const [appraisalTotal, setAppraisalTotal] = useState(0);
  const [reviewTotal, setReviewTotal] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const authorities = useMemo(
    () => new Set(user.authorities),
    [user.authorities],
  );
  const isHr =
    authorities.has("CYCLES:VIEW") || authorities.has("REPORTS:VIEW");
  const canSeeAppraisals =
    authorities.has("MY_APPRAISAL:VIEW") && !user.director;
  const canSeeReviews = authorities.has("MY_REVIEWS:VIEW");
  const canSeeCycles = authorities.has("CYCLES:VIEW");

  const loadWorkspace = useCallback(async () => {
    setLoading(true);
    setError("");
    const results = await Promise.allSettled([
      canSeeCycles
        ? listCycles("page=0&size=8")
        : Promise.resolve({ items: [] as Cycle[] }),
      canSeeAppraisals
        ? listMyAppraisals(new URLSearchParams({ page: "0", size: "8" }))
        : Promise.resolve({ items: [] as AppraisalItem[], total: 0 }),
      canSeeReviews
        ? listPendingReviews(new URLSearchParams({ page: "0", size: "8" }))
        : Promise.resolve({ items: [] as AppraisalItem[], total: 0 }),
    ]);
    const failures: string[] = [];
    if (results[0].status === "fulfilled") setCycles(results[0].value.items);
    else failures.push(errorMessage(results[0].reason));
    if (results[1].status === "fulfilled") {
      setAppraisals(results[1].value.items);
      setAppraisalTotal(results[1].value.total);
    } else failures.push(errorMessage(results[1].reason));
    if (results[2].status === "fulfilled") {
      setReviews(results[2].value.items);
      setReviewTotal(results[2].value.total);
    } else failures.push(errorMessage(results[2].reason));
    if (failures.length) setError(failures[0]);
    setLoading(false);
  }, [canSeeAppraisals, canSeeCycles, canSeeReviews]);

  useEffect(() => {
    if (page === "overview") void loadWorkspace();
  }, [loadWorkspace, page]);

  const title = pageTitle(page);
  const subtitle = pageSubtitle(page, isHr);

  return (
    <>
      <div className="page-heading">
        <div>
          {page === "overview" && (
            <div className="eyebrow">
              {new Intl.DateTimeFormat("en", {
                weekday: "long",
                month: "long",
                day: "numeric",
                year: "numeric",
              }).format(new Date())}
            </div>
          )}
          <h1>
            {page === "overview"
              ? `${greeting()}, ${displayName(user.username)}!`
              : title}
          </h1>
          <p>
            {page === "overview"
              ? "Here’s your performance workspace at a glance."
              : subtitle}
          </p>
        </div>
        {page === "overview" && (
          <button
            className={`refresh-button${loading ? " is-loading" : ""}`}
            onClick={() => void loadWorkspace()}
            type="button"
            disabled={loading}
            aria-label="Refresh workspace"
          >
            <RefreshIcon /> Refresh
          </button>
        )}
      </div>

      {error && (
        <div className="error-banner workspace-error" role="alert">
          <span>{error}</span>
          <button
            type="button"
            className={`secondary-button compact-button${loading ? " is-loading" : ""}`}
            onClick={() => void loadWorkspace()}
            disabled={loading}
          >
            Try again
          </button>
        </div>
      )}

      {page === "overview" && (
        <>
          <section className="welcome-banner">
            <div className="welcome-copy">
              <div className="banner-label">Your performance, in focus</div>
              <h2>
                {isHr
                  ? "Build a culture of meaningful growth."
                  : "Make your progress count."}
              </h2>
              <p>
                {isHr
                  ? "Manage cycles, keep reviews moving, and support every employee."
                  : "Your goals, feedback, and review deadlines—all in one place."}
              </p>
            </div>
            <div className="banner-art" aria-hidden="true">
              <ChartIcon />
            </div>
          </section>

          <section className="stat-grid" aria-label="Workspace summary">
            {isHr && (
              <StatCard
                label="Active cycles"
                value={
                  loading
                    ? "—"
                    : String(
                        cycles.filter((cycle) => cycle.status === "LAUNCHED")
                          .length,
                      )
                }
                icon={<CalendarIcon />}
              />
            )}
            {canSeeAppraisals && (
              <StatCard
                label="My appraisals"
                value={loading ? "—" : String(appraisalTotal)}
                icon={<PersonIcon />}
              />
            )}
            {canSeeReviews && (
              <StatCard
                label="Reviews waiting"
                value={loading ? "—" : String(reviewTotal)}
                icon={<ReviewIcon />}
              />
            )}
            {isHr && (
              <StatCard
                label="Total cycles"
                value={loading ? "—" : String(cycles.length)}
                icon={<LayersIcon />}
              />
            )}
          </section>

          <div className="dashboard-grid">
            {isHr && (
              <CyclePanel
                cycles={cycles}
                loading={loading}
                onOpen={() => onNavigate("cycles")}
              />
            )}
            {(canSeeAppraisals || canSeeReviews) && (
              <ActionPanel
                appraisals={appraisals}
                reviews={reviews}
                total={appraisalTotal + reviewTotal}
                loading={loading}
                canSeeAppraisals={canSeeAppraisals}
                canSeeReviews={canSeeReviews}
              />
            )}
            {!isHr && !canSeeAppraisals && !canSeeReviews && (
              <section className="surface empty-access">
                <div className="empty-icon">
                  <ShieldIcon />
                </div>
                <h2>Your workspace is ready</h2>
                <p>
                  There are no performance actions assigned to this account yet.
                </p>
              </section>
            )}
          </div>
        </>
      )}

      {page === "cycles" && (
        <CycleManagementPage authorities={user.authorities} />
      )}
      {page === "appraisals" && (
        <AppraisalWorkspace authorities={user.authorities} mode="self" />
      )}
      {page === "reviews" && (
        <AppraisalWorkspace authorities={user.authorities} mode="review" />
      )}
      {page === "kpis" && <KpiLibraryPage authorities={user.authorities} />}
      {page === "mappings" && (
        <DesignationMappingPage authorities={user.authorities} />
      )}
      {page === "reports" && <ReportsPage authorities={user.authorities} />}
      {page === "employees" && (
        <EmployeeDirectoryPage authorities={user.authorities} />
      )}
      {page === "notifications" && <NotificationsPage />}
      {page === "audit" && <AuditHistoryPage />}
      {page === "accounts" && (
        <UserAdministrationPage authorities={user.authorities} />
      )}
      {page === "access-control" && (
        <AccessControlPage authorities={user.authorities} />
      )}
    </>
  );
}

function StatCard({
  label,
  value,
  icon,
}: {
  label: string;
  value: string;
  icon: ReactNode;
}) {
  return (
    <article className="surface stat-card">
      <div className="stat-icon">{icon}</div>
      <div className="stat-copy">
        <span>{label}</span>
        <strong>{value}</strong>
      </div>
    </article>
  );
}

function CyclePanel({
  cycles,
  loading,
  onOpen,
  expanded = false,
}: {
  cycles: Cycle[];
  loading: boolean;
  onOpen: () => void;
  expanded?: boolean;
}) {
  return (
    <section className={`surface data-panel ${expanded ? "full-panel" : ""}`}>
      <div className="panel-heading">
        <div>
          <h2>Performance cycles</h2>
          <p>Cycle schedule and current status</p>
        </div>
        {!expanded && (
          <button className="text-button" type="button" onClick={onOpen}>
            View all <ArrowIcon />
          </button>
        )}
      </div>
      {loading ? (
        <LoadingRows />
      ) : cycles.length === 0 ? (
        <EmptyState
          title="No cycles yet"
          message="Cycles will appear here when available."
        />
      ) : (
        <div className="cycle-list">
          {cycles.map((cycle) => (
            <div className="cycle-row" key={cycle.id}>
              <div className="cycle-symbol">
                <CalendarIcon />
              </div>
              <div className="cycle-details">
                <strong>{cycle.name}</strong>
                <span>
                  {formatDate(cycle.schedule.periodStart)} –{" "}
                  {formatDate(cycle.schedule.periodEnd)}
                </span>
              </div>
              <span
                className={`status-pill status-${cycle.status.toLowerCase()}`}
              >
                {sentenceCase(cycle.status)}
              </span>
            </div>
          ))}
        </div>
      )}
    </section>
  );
}

function ActionPanel({
  appraisals,
  reviews,
  total,
  loading,
  canSeeAppraisals,
  canSeeReviews,
  expanded = false,
}: {
  appraisals: AppraisalItem[];
  reviews: AppraisalItem[];
  total: number;
  loading: boolean;
  canSeeAppraisals: boolean;
  canSeeReviews: boolean;
  expanded?: boolean;
}) {
  const tasks = [
    ...(canSeeAppraisals
      ? appraisals.map((item) => ({ ...item, kind: "Self review" }))
      : []),
    ...(canSeeReviews
      ? reviews.map((item) => ({
          ...item,
          kind: reviewStageLabel(item.stage),
        }))
      : []),
  ];
  return (
    <section className={`surface data-panel ${expanded ? "full-panel" : ""}`}>
      <div className="panel-heading">
        <div>
          <h2>{expanded ? "My work" : "Your next steps"}</h2>
          <p>Appraisals and reviews that need your attention</p>
        </div>
        <span className="count-badge">{total}</span>
      </div>
      {loading ? (
        <LoadingRows />
      ) : tasks.length === 0 ? (
        <EmptyState
          title="All caught up"
          message="There are no appraisal tasks waiting for you."
        />
      ) : (
        <div className="task-list">
          {tasks.slice(0, expanded ? 30 : 5).map((item) => (
            <div className="task-row" key={`${item.kind}-${item.id}`}>
              <div className="task-marker" />
              <div className="task-details">
                <strong>{item.cycle}</strong>
                <span>
                  {item.kind} <i>·</i> {sentenceCase(item.progress)}
                </span>
              </div>
              <div className="task-due">
                <span>Due</span>
                <strong>{formatDate(item.dueDate)}</strong>
              </div>
            </div>
          ))}
        </div>
      )}
    </section>
  );
}

function EmptyState({ title, message }: { title: string; message: string }) {
  return (
    <div className="empty-state">
      <div className="empty-icon">
        <CheckIcon />
      </div>
      <strong>{title}</strong>
      <p>{message}</p>
    </div>
  );
}

function LoadingRows() {
  return (
    <div className="loading-rows" aria-label="Loading">
      <span />
      <span />
      <span />
    </div>
  );
}

function pageTitle(page: PageId) {
  return {
    overview: "Dashboard",
    appraisals: "My appraisals",
    reviews: "My reviews",
    cycles: "Performance cycles",
    kpis: "KPI library",
    mappings: "Designation mapping",
    reports: "Reports",
    employees: "Employees",
    notifications: "Notifications",
    audit: "Audit history",
    accounts: "User accounts",
    "access-control": "Access control",
  }[page];
}

function pageSubtitle(page: PageId, isHr: boolean) {
  if (page === "appraisals")
    return "Your performance goals and review progress.";
  if (page === "reviews") return "Team reviews assigned to you.";
  if (page === "cycles") return "Manage performance periods and deadlines.";
  if (page === "kpis")
    return "Maintain the performance indicators available to teams.";
  if (page === "mappings")
    return "Configure the KPI framework for each designation.";
  if (page === "reports")
    return "Explore performance scores and rating distributions.";
  if (page === "employees")
    return "Maintain employee profiles and organizational assignments.";
  if (page === "notifications")
    return "Stay informed about your review workflow.";
  if (page === "audit")
    return "Review a traceable history of performance workflow changes.";
  if (page === "accounts")
    return "Create accounts, assign roles, disable access, and reset passwords.";
  if (page === "access-control")
    return "Manage employees, roles, resources, and application permissions.";
  return isHr
    ? "Manage performance cycles and support your teams."
    : "Track your goals, feedback, and review progress.";
}

function greeting() {
  const hour = new Date().getHours();
  return hour < 12
    ? "Good morning"
    : hour < 17
      ? "Good afternoon"
      : "Good evening";
}

function reviewStageLabel(stage: string) {
  const labels: Record<string, string> = {
    SELF: "Self review",
    L1: "First reviewer",
    L2: "Second reviewer",
    L3: "Final reviewer",
  };
  return labels[stage] ?? `${sentenceCase(stage)} review`;
}

function sentenceCase(value: string) {
  const text = value.replaceAll("_", " ").trim().toLowerCase();
  return text ? text[0].toUpperCase() + text.slice(1) : "";
}

function formatDate(value: string) {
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

function errorMessage(error: unknown) {
  return error instanceof Error
    ? error.message
    : "Unable to load workspace data.";
}
