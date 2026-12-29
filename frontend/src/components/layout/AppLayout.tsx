import {
  useCallback,
  useEffect,
  useLayoutEffect,
  useRef,
  useState,
  type ReactNode,
} from "react";
import { Link, NavLink, Outlet, useLocation } from "react-router-dom";
import type { CurrentUser } from "@/types";
import type { PageId } from "@/routes/types";
import { displayName, initials } from "@/lib/userDisplay";
import {
  BrandIcon,
  ChevronDownIcon,
  ChevronUpIcon,
  CalendarIcon,
  ChartIcon,
  HistoryIcon,
  HomeIcon,
  LayersIcon,
  NotificationIcon,
  PersonIcon,
  ReviewIcon,
  ShieldIcon,
} from "@/components/icons/AppIcons";
import { PasswordChangeForm } from "@/components/auth/AuthPages";

const navigation: {
  id: PageId;
  label: string;
  authority?: string;
  role?: string;
  icon: ReactNode;
}[] = [
  { id: "overview", label: "Dashboard", icon: <HomeIcon /> },
  {
    id: "appraisals",
    label: "My appraisals",
    authority: "MY_APPRAISAL:VIEW",
    icon: <PersonIcon />,
  },
  {
    id: "reviews",
    label: "My reviews",
    authority: "MY_REVIEWS:VIEW",
    icon: <ReviewIcon />,
  },
  {
    id: "cycles",
    label: "Performance cycles",
    authority: "CYCLES:VIEW",
    icon: <CalendarIcon />,
  },
  {
    id: "kpis",
    label: "KPI library",
    authority: "KPI_LIBRARY:VIEW",
    icon: <LayersIcon />,
  },
  {
    id: "mappings",
    label: "Designation mapping",
    authority: "DESIGNATION_MAPPING:VIEW",
    icon: <LayersIcon />,
  },
  {
    id: "reports",
    label: "Reports",
    authority: "REPORTS:VIEW",
    icon: <ChartIcon />,
  },
  {
    id: "employees",
    label: "Employees",
    authority: "EMPLOYEE:VIEW",
    role: "HR_ADMIN",
    icon: <PersonIcon />,
  },
  {
    id: "notifications",
    label: "Notifications",
    authority: "NOTIFICATIONS:VIEW",
    icon: <NotificationIcon />,
  },
  {
    id: "audit",
    label: "Audit history",
    authority: "AUDIT_LOG:VIEW",
    icon: <HistoryIcon />,
  },
  {
    id: "accounts",
    label: "User accounts",
    authority: "USER_ADMIN:VIEW",
    role: "HR_ADMIN",
    icon: <PersonIcon />,
  },
  {
    id: "access-control",
    label: "Access control",
    authority: "ACCESS_CONTROL:VIEW",
    role: "HR_ADMIN",
    icon: <ShieldIcon />,
  },
];
function pageFromPath(pathname: string): PageId | null {
  const value = pathname.replace(/^\/+|\/+$/g, "").split("/")[0];
  return navigation.find((item) => item.id === value)?.id ?? null;
}
export function AppLayout({
  user,
  signingOut,
  passwordChangeOpen,
  onSignOut,
  onTogglePasswordChange,
  onPasswordChangeCancel,
  onPasswordChanged,
}: {
  user: CurrentUser;
  signingOut: boolean;
  passwordChangeOpen: boolean;
  onSignOut: () => void;
  onTogglePasswordChange: () => void;
  onPasswordChangeCancel: () => void;
  onPasswordChanged: () => void;
}) {
  const page = pageFromPath(useLocation().pathname);
  const [theme, setTheme] = useState<"light" | "dark">(() =>
    localStorage.getItem("pms.theme") === "light" ? "light" : "dark",
  );
  const availableNavigation = navigation.filter(
    (item) =>
      (!item.authority || user.authorities.includes(item.authority)) &&
      (!item.role || user.authorities.includes(item.role)) &&
      !(item.id === "appraisals" && user.director),
  );
  const sidebarNavigationRef = useRef<HTMLElement | null>(null);
  const [canScrollSidebarUp, setCanScrollSidebarUp] = useState(false);
  const [canScrollSidebarDown, setCanScrollSidebarDown] = useState(false);
  const updateSidebarScrollState = useCallback(() => {
    const sidebarNavigation = sidebarNavigationRef.current;
    if (!sidebarNavigation) return;
    setCanScrollSidebarUp(sidebarNavigation.scrollTop > 0);
    setCanScrollSidebarDown(
      sidebarNavigation.scrollTop + sidebarNavigation.clientHeight <
        sidebarNavigation.scrollHeight - 1,
    );
  }, []);

  useEffect(() => {
    const sidebarNavigation = sidebarNavigationRef.current;
    if (!sidebarNavigation) return;
    updateSidebarScrollState();
    sidebarNavigation.addEventListener("scroll", updateSidebarScrollState, {
      passive: true,
    });
    window.addEventListener("resize", updateSidebarScrollState);
    const resizeObserver =
      typeof ResizeObserver === "undefined"
        ? null
        : new ResizeObserver(updateSidebarScrollState);
    resizeObserver?.observe(sidebarNavigation);
    return () => {
      sidebarNavigation.removeEventListener("scroll", updateSidebarScrollState);
      window.removeEventListener("resize", updateSidebarScrollState);
      resizeObserver?.disconnect();
    };
  }, [availableNavigation.length, updateSidebarScrollState]);

  useEffect(() => {
    const activeNavigationItem = sidebarNavigationRef.current?.querySelector(
      '[aria-current="page"]',
    );
    activeNavigationItem?.scrollIntoView({ block: "nearest" });
  }, [page]);

  const scrollSidebar = useCallback((direction: -1 | 1) => {
    const sidebarNavigation = sidebarNavigationRef.current;
    if (!sidebarNavigation) return;
    sidebarNavigation.scrollBy({
      top: direction * Math.max(120, sidebarNavigation.clientHeight * 0.75),
      behavior: "smooth",
    });
  }, []);

  useLayoutEffect(() => {
    document.documentElement.dataset.theme = theme;
    localStorage.setItem("pms.theme", theme);
  }, [theme]);

  return (
    <div className="app-shell">
      <a
        className="sr-only focus:not-sr-only focus:fixed focus:left-4 focus:top-4 focus:z-50 focus:rounded-lg focus:bg-white focus:px-4 focus:py-2 focus:text-slate-900"
        href="#main-content"
      >
        Skip to main content
      </a>
      <header className="topbar">
        <Link className="brand" to="/overview">
          <span className="brand-mark">
            <BrandIcon />
          </span>
          <span className="brand-name">PMS</span>
          <span className="brand-divider" />
          <span className="brand-product">Performance</span>
        </Link>
        <div className="topbar-user">
          <button
            type="button"
            className="theme-toggle"
            onClick={() =>
              setTheme((current) => (current === "light" ? "dark" : "light"))
            }
            aria-label={`Switch to ${theme === "light" ? "dark" : "light"} theme`}
          >
            {theme === "light" ? "Dark mode" : "Light mode"}
          </button>
          <details
            className="profile-menu"
            onKeyDown={(event) => {
              if (event.key === "Escape") {
                event.preventDefault();
                event.currentTarget.open = false;
                event.currentTarget.querySelector("summary")?.focus();
              }
            }}
          >
            <summary
              className="profile-menu-trigger"
              aria-label={`Account options for ${displayName(user.username)}`}
            >
              <span className="avatar" aria-hidden="true">
                {initials(user.username)}
              </span>
            </summary>
            <div className="profile-menu-panel">
              <div className="profile-menu-identity">
                <span>Signed in as</span>
                <strong>{displayName(user.username)}</strong>
              </div>
              {!user.mustChangePassword && (
                <button
                  type="button"
                  className="profile-menu-action"
                  onClick={(event) => {
                    event.currentTarget
                      .closest("details")
                      ?.removeAttribute("open");
                    onTogglePasswordChange();
                  }}
                >
                  Change password
                </button>
              )}
              <button
                type="button"
                className={`profile-menu-action${signingOut ? " is-loading" : ""}`}
                disabled={signingOut}
                onClick={(event) => {
                  event.currentTarget
                    .closest("details")
                    ?.removeAttribute("open");
                  onSignOut();
                }}
              >
                {signingOut ? "Signing out…" : "Sign out"}
              </button>
            </div>
          </details>
        </div>
      </header>
      <div className="workspace">
        {!user.mustChangePassword && !passwordChangeOpen && (
          <aside className="sidebar" aria-label="Main navigation">
            <div className="side-heading">Workspace</div>
            <nav aria-label="Workspace pages" ref={sidebarNavigationRef}>
              {availableNavigation.map((item) => (
                <NavLink
                  to={`/${item.id}`}
                  key={item.id}
                  className={({ isActive }) =>
                    `nav-item ${isActive ? "active" : ""}`
                  }
                  aria-current={page === item.id ? "page" : undefined}
                >
                  <span className="nav-icon">{item.icon}</span>
                  <span>{item.label}</span>
                  {page === item.id && <span className="nav-indicator" />}
                </NavLink>
              ))}
            </nav>
            {(canScrollSidebarUp || canScrollSidebarDown) && (
              <div className="sidebar-scroll-controls">
                <button
                  type="button"
                  className="sidebar-scroll-button"
                  aria-label="Previous navigation options"
                  disabled={!canScrollSidebarUp}
                  onClick={() => scrollSidebar(-1)}
                >
                  <ChevronUpIcon />
                </button>
                <button
                  type="button"
                  className="sidebar-scroll-button"
                  aria-label="Next navigation options"
                  disabled={!canScrollSidebarDown}
                  onClick={() => scrollSidebar(1)}
                >
                  <ChevronDownIcon />
                </button>
              </div>
            )}
            <div className="sidebar-footer">
              <span className="secure-dot" />
              <span>Secure workspace</span>
            </div>
          </aside>
        )}
        <main className="main-content" id="main-content">
          <div className="content-wrap">
            {user.mustChangePassword || passwordChangeOpen ? (
              <PasswordChangeForm
                required={user.mustChangePassword}
                onCancel={onPasswordChangeCancel}
                onChanged={onPasswordChanged}
              />
            ) : (
              <Outlet />
            )}
            {!user.mustChangePassword && !passwordChangeOpen && (
              <footer className="footer-note">
                PMS <span>·</span> Performance Management
              </footer>
            )}
          </div>
        </main>
      </div>
    </div>
  );
}
