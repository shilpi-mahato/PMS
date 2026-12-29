import { useCallback, useEffect, useState, type ReactNode } from "react";
import { Navigate, Outlet, Route, Routes, useNavigate } from "react-router-dom";
import { ApiError, clearToken, hasToken } from "@/services/api";
import { getCurrentUser, logout } from "@/services/authService";
import type { CurrentUser } from "@/types";
import type { PageId } from "@/routes/types";
import { AppLayout } from "@/components/layout/AppLayout";
import { AppDialog, useAppDialog } from "@/components/AppDialog";
import {
  ForbiddenPage,
  Login,
  NotFoundPage,
} from "@/components/auth/AuthPages";
import { WorkspacePage } from "@/pages/WorkspacePage";

export function AppRouter() {
  const { dialog, confirm, resolveDialog } = useAppDialog();
  const [user, setUser] = useState<CurrentUser | null>(null);
  const [checkingSession, setCheckingSession] = useState(true);
  const [sessionMessage, setSessionMessage] = useState("");
  const [signOutWarning, setSignOutWarning] = useState("");
  const [signingOut, setSigningOut] = useState(false);
  const [passwordChangeOpen, setPasswordChangeOpen] = useState(false);
  const routerNavigate = useNavigate();

  const navigate = useCallback(
    (next: PageId | "login" | "forbidden") => {
      routerNavigate(`/${next}`);
    },
    [routerNavigate],
  );

  const signOut = useCallback(async () => {
    if (
      !(await confirm({
        title: "Sign out?",
        message: "Are you sure you want to sign out?",
        tone: "warning",
        confirmText: "Sign out",
      }))
    )
      return;

    setSigningOut(true);
    setSignOutWarning("");
    void logout()
      .catch((error: unknown) => {
        setSignOutWarning(
          error instanceof Error
            ? `This device was signed out, but the server could not revoke the token: ${error.message}`
            : "This device was signed out, but the server could not revoke the token.",
        );
      })
      .finally(() => {
        clearToken();
        setUser(null);
        navigate("login");
        setSigningOut(false);
      });
  }, [confirm, navigate]);

  useEffect(() => {
    const onUnauthorized = () => {
      setUser(null);
      setSessionMessage("Your session expired. Please sign in again.");
      navigate("login");
    };
    const onForbidden = () => navigate("forbidden");
    window.addEventListener("pms:unauthorized", onUnauthorized);
    window.addEventListener("pms:forbidden", onForbidden);
    return () => {
      window.removeEventListener("pms:unauthorized", onUnauthorized);
      window.removeEventListener("pms:forbidden", onForbidden);
    };
  }, [navigate]);

  useEffect(() => {
    let active = true;
    if (!hasToken()) {
      setCheckingSession(false);
      return () => {
        active = false;
      };
    }

    getCurrentUser()
      .then((currentUser) => {
        if (active) setUser(currentUser);
      })
      .catch((error: unknown) => {
        if (active && !(error instanceof ApiError && error.status === 401)) {
          setSessionMessage(
            error instanceof Error
              ? error.message
              : "Could not verify your session.",
          );
        }
      })
      .finally(() => {
        if (active) setCheckingSession(false);
      });

    return () => {
      active = false;
    };
  }, []);

  if (checkingSession) {
    return (
      <div className="app-loading">
        <span className="spinner" />
        Loading your workspace…
      </div>
    );
  }

  return (
    <>
      <Routes>
        <Route
          path="/login"
          element={
            user ? (
              <Navigate to="/overview" replace />
            ) : (
              <Login
                onSignedIn={(currentUser) => {
                  setUser(currentUser);
                  navigate("overview");
                }}
                notice={sessionMessage}
                warning={signOutWarning}
              />
            )
          }
        />
        <Route element={<ProtectedRoute user={user} />}>
          <Route
            element={
              user ? (
                <AppLayout
                  user={user}
                  signingOut={signingOut}
                  passwordChangeOpen={passwordChangeOpen}
                  onSignOut={signOut}
                  onTogglePasswordChange={() =>
                    setPasswordChangeOpen((open) => !open)
                  }
                  onPasswordChangeCancel={() => setPasswordChangeOpen(false)}
                  onPasswordChanged={() => {
                    clearToken();
                    setUser(null);
                    setPasswordChangeOpen(false);
                    setSessionMessage(
                      "Password updated. Sign in with your new password.",
                    );
                    navigate("login");
                  }}
                />
              ) : null
            }
          >
            <Route index element={<Navigate to="/overview" replace />} />
            <Route
              path="overview"
              element={
                <WorkspacePage
                  page="overview"
                  user={user!}
                  onNavigate={navigate}
                />
              }
            />
            <Route
              path="appraisals"
              element={
                <AuthorityRoute
                  user={user}
                  authority="MY_APPRAISAL:VIEW"
                  denied={user?.director ?? false}
                >
                  <WorkspacePage
                    page="appraisals"
                    user={user!}
                    onNavigate={navigate}
                  />
                </AuthorityRoute>
              }
            />
            <Route
              path="reviews"
              element={
                <AuthorityRoute user={user} authority="MY_REVIEWS:VIEW">
                  <WorkspacePage
                    page="reviews"
                    user={user!}
                    onNavigate={navigate}
                  />
                </AuthorityRoute>
              }
            />
            <Route
              path="cycles"
              element={
                <AuthorityRoute user={user} authority="CYCLES:VIEW">
                  <WorkspacePage
                    page="cycles"
                    user={user!}
                    onNavigate={navigate}
                  />
                </AuthorityRoute>
              }
            />
            <Route
              path="kpis"
              element={
                <AuthorityRoute user={user} authority="KPI_LIBRARY:VIEW">
                  <WorkspacePage
                    page="kpis"
                    user={user!}
                    onNavigate={navigate}
                  />
                </AuthorityRoute>
              }
            />
            <Route
              path="mappings"
              element={
                <AuthorityRoute
                  user={user}
                  authority="DESIGNATION_MAPPING:VIEW"
                >
                  <WorkspacePage
                    page="mappings"
                    user={user!}
                    onNavigate={navigate}
                  />
                </AuthorityRoute>
              }
            />
            <Route
              path="reports"
              element={
                <AuthorityRoute user={user} authority="REPORTS:VIEW">
                  <WorkspacePage
                    page="reports"
                    user={user!}
                    onNavigate={navigate}
                  />
                </AuthorityRoute>
              }
            />
            <Route
              path="employees"
              element={
                <AuthorityRoute
                  user={user}
                  authority="EMPLOYEE:VIEW"
                  denied={!user?.authorities.includes("HR_ADMIN")}
                >
                  <WorkspacePage
                    page="employees"
                    user={user!}
                    onNavigate={navigate}
                  />
                </AuthorityRoute>
              }
            />
            <Route
              path="notifications"
              element={
                <WorkspacePage
                  page="notifications"
                  user={user!}
                  onNavigate={navigate}
                />
              }
            />
            <Route
              path="audit"
              element={
                <AuthorityRoute user={user} authority="AUDIT_LOG:VIEW">
                  <WorkspacePage
                    page="audit"
                    user={user!}
                    onNavigate={navigate}
                  />
                </AuthorityRoute>
              }
            />
            <Route
              path="accounts"
              element={
                <AuthorityRoute
                  user={user}
                  authority="USER_ADMIN:VIEW"
                  denied={!user?.authorities.includes("HR_ADMIN")}
                >
                  <WorkspacePage
                    page="accounts"
                    user={user!}
                    onNavigate={navigate}
                  />
                </AuthorityRoute>
              }
            />
            <Route
              path="access-control"
              element={
                <AuthorityRoute
                  user={user}
                  authority="ACCESS_CONTROL:VIEW"
                  denied={!user?.authorities.includes("HR_ADMIN")}
                >
                  <WorkspacePage
                    page="access-control"
                    user={user!}
                    onNavigate={navigate}
                  />
                </AuthorityRoute>
              }
            />
            <Route
              path="*"
              element={<NotFoundPage onHome={() => navigate("overview")} />}
            />
          </Route>
        </Route>
        <Route
          path="/forbidden"
          element={
            user ? (
              <ForbiddenPage onHome={() => navigate("overview")} />
            ) : (
              <Navigate to="/login" replace />
            )
          }
        />
        <Route
          path="*"
          element={
            user ? (
              <NotFoundPage onHome={() => navigate("overview")} />
            ) : (
              <Navigate to="/login" replace />
            )
          }
        />
      </Routes>
      <AppDialog dialog={dialog} onResolve={resolveDialog} />
    </>
  );
}

function ProtectedRoute({ user }: { user: CurrentUser | null }) {
  return user ? <Outlet /> : <Navigate to="/login" replace />;
}

function AuthorityRoute({
  user,
  authority,
  denied = false,
  children,
}: {
  user: CurrentUser | null;
  authority: string;
  denied?: boolean;
  children: ReactNode;
}) {
  return user?.authorities.includes(authority) && !denied ? (
    children
  ) : (
    <Navigate to="/forbidden" replace />
  );
}
