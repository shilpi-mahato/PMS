import { useState, type ChangeEvent, type FormEvent } from "react";
import { clearToken, formatApiError, saveToken } from "@/services/api";
import { changePassword, getCurrentUser, login } from "@/services/authService";
import type { CurrentUser } from "@/types";
import { BrandIcon, Icon } from "@/components/icons/AppIcons";

export function ForbiddenPage({ onHome }: { onHome: () => void }) {
  return (
    <main className="route-message">
      <section className="surface workflow-panel">
        <h1>Access denied</h1>
        <p>Your account does not have permission to view this page.</p>
        <button className="primary-button" type="button" onClick={onHome}>
          Return to dashboard
        </button>
      </section>
    </main>
  );
}

export function NotFoundPage({ onHome }: { onHome: () => void }) {
  return (
    <main className="route-message">
      <section className="surface workflow-panel">
        <h1>Page not found</h1>
        <p>The page you requested does not exist.</p>
        <button className="primary-button" type="button" onClick={onHome}>
          Return to dashboard
        </button>
      </section>
    </main>
  );
}

export function PasswordChangeForm({
  required,
  onCancel,
  onChanged,
}: {
  required: boolean;
  onCancel: () => void;
  onChanged: () => void;
}) {
  const [currentPassword, setCurrentPassword] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError("");
    if (newPassword !== confirmPassword) {
      setError("The new passwords do not match.");
      return;
    }
    if (
      Array.from(newPassword).length < 12 ||
      new TextEncoder().encode(newPassword).length > 72
    ) {
      setError(
        "Password must be at least 12 characters and no more than 72 UTF-8 bytes.",
      );
      return;
    }
    setBusy(true);
    try {
      await changePassword({ currentPassword, newPassword });
      onChanged();
    } catch (reason) {
      setError(formatApiError(reason, "Unable to change the password."));
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="surface workflow-panel">
      <h1>{required ? "Change your temporary password" : "Change password"}</h1>
      {required && (
        <p>
          Your administrator set a temporary password. Change it to continue.
        </p>
      )}
      {error && (
        <div className="error-banner" role="alert">
          {error}
        </div>
      )}
      <form className="login-form" onSubmit={(event) => void submit(event)}>
        <PasswordField
          id="current-password"
          label="Current password"
          autoComplete="current-password"
          value={currentPassword}
          onChange={setCurrentPassword}
          required
        />
        <PasswordField
          id="new-password"
          label="New password (at least 12 characters)"
          autoComplete="new-password"
          value={newPassword}
          onChange={setNewPassword}
          required
        />
        <PasswordField
          id="confirm-password"
          label="Confirm new password"
          autoComplete="new-password"
          value={confirmPassword}
          onChange={setConfirmPassword}
          required
        />
        <div className="inline-actions">
          <button
            className={`primary-button${busy ? " is-loading" : ""}`}
            disabled={busy}
            type="submit"
          >
            {busy ? "Saving…" : "Update password"}
          </button>
          {!required && (
            <button
              className={`secondary-button${busy ? " is-loading" : ""}`}
              disabled={busy}
              type="button"
              onClick={onCancel}
            >
              Cancel
            </button>
          )}
        </div>
      </form>
    </section>
  );
}

export function Login({
  onSignedIn,
  notice,
  warning,
}: {
  onSignedIn: (user: CurrentUser) => void;
  notice: string;
  warning: string;
}) {
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError("");
    setBusy(true);
    try {
      const result = await login({ username: username.trim(), password });
      saveToken(result.token);
      const currentUser = await getCurrentUser();
      onSignedIn(currentUser);
    } catch (reason) {
      clearToken();
      setError(formatApiError(reason, "Unable to sign in. Please try again."));
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="login-page">
      <section className="login-card">
        <a
          className="brand login-brand"
          href="#"
          onClick={(event) => event.preventDefault()}
        >
          <span className="brand-mark">
            <BrandIcon />
          </span>
          <span className="brand-name">PMS</span>
        </a>
        <div className="login-eyebrow">Performance management</div>
        <h1>Welcome back</h1>
        <p className="login-subtitle">
          Sign in to continue to your performance workspace.
        </p>
        {notice && (
          <div className="notice" role="status">
            {notice}
          </div>
        )}
        {warning && (
          <div className="error-banner" role="alert">
            {warning}
          </div>
        )}
        {error && (
          <div className="error-banner" role="alert">
            {error}
          </div>
        )}
        <form className="login-form" onSubmit={submit}>
          <label htmlFor="username">Username</label>
          <input
            autoComplete="username"
            autoFocus
            id="username"
            name="username"
            onChange={(event) => setUsername(event.target.value)}
            placeholder="Enter your username"
            required
            value={username}
          />
          <PasswordField
            id="password"
            label="Password"
            autoComplete="current-password"
            value={password}
            onChange={setPassword}
            placeholder="Enter your password"
            required
          />
          <button
            className={`primary-button login-button${busy ? " is-loading" : ""}`}
            disabled={busy}
            type="submit"
          >
            {busy ? (
              <>
                <span className="button-spinner" />
                Signing in…
              </>
            ) : (
              "Sign in"
            )}
          </button>
        </form>
        <div className="login-footnote">
          <span className="secure-dot" />
          Protected by your organization
        </div>
      </section>
      <div className="login-decoration decoration-one" />
      <div className="login-decoration decoration-two" />
    </main>
  );
}

function PasswordField({
  id,
  label,
  value,
  onChange,
  autoComplete,
  placeholder,
  required = false,
}: {
  id: string;
  label: string;
  value: string;
  onChange: (value: string) => void;
  autoComplete: string;
  placeholder?: string;
  required?: boolean;
}) {
  const [visible, setVisible] = useState(false);
  const handleChange = (event: ChangeEvent<HTMLInputElement>) =>
    onChange(event.target.value);

  return (
    <>
      <label htmlFor={id}>{label}</label>
      <span className="password-field">
        <input
          id={id}
          type={visible ? "text" : "password"}
          autoComplete={autoComplete}
          placeholder={placeholder}
          value={value}
          onChange={handleChange}
          required={required}
        />
        <button
          type="button"
          className="password-visibility"
          aria-label={`${visible ? "Hide" : "Show"} ${label.toLowerCase()}`}
          onClick={() => setVisible((current) => !current)}
        >
          <Icon
            paths={
              visible ? (
                <>
                  <path d="M3 3l18 18" />
                  <path d="M10.6 10.6a2 2 0 0 0 2.8 2.8" />
                  <path d="M9.9 5.2A10.7 10.7 0 0 1 12 5c5.5 0 9 7 9 7a14.8 14.8 0 0 1-3.1 3.9" />
                  <path d="M6.2 6.2C4.1 7.6 3 12 3 12s3.5 7 9 7c.8 0 1.6-.1 2.3-.4" />
                </>
              ) : (
                <>
                  <path d="M2.5 12s3.5-7 9.5-7 9.5 7 9.5 7-3.5 7-9.5 7-9.5-7-9.5-7Z" />
                  <circle cx="12" cy="12" r="3" />
                </>
              )
            }
          />
        </button>
      </span>
    </>
  );
}
