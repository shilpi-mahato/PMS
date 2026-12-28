import {
  useCallback,
  useEffect,
  useMemo,
  useState,
  type FormEvent,
} from "react";
import { searchEmployees } from "@/services/employeeService";
import {
  createUserAccount,
  listUserAccounts,
  listUserRoles,
  resetUserPassword,
  updateUserAccount,
} from "@/services/userService";
import { useDebouncedValue } from "@/lib/useDebouncedValue";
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
import type { EmployeeRecord, UserAccount, UserRole } from "@/types";
import {
  accountSortFields,
  has,
  messageOf,
  type WorkflowProps,
} from "@/pages/shared/workflowShared";

export function UserAdministrationPage({ authorities }: WorkflowProps) {
  const { dialog, confirm, resolveDialog } = useAppDialog();
  const [accounts, setAccounts] = useState<UserAccount[]>([]);
  const [roles, setRoles] = useState<UserRole[]>([]);
  const [employees, setEmployees] = useState<EmployeeRecord[]>([]);
  const [query, setQuery] = useState("");
  const [search] = useQueryParam("accountQ");
  const [enabledFilter] = useQueryParam("accountEnabled");
  const [sort, setSort] = useQueryParam("accountSort", "employee:asc");
  const [employeeQuery, setEmployeeQuery] = useState("");
  const [employeeSearch, setEmployeeSearch] = useState("");
  const debouncedEmployeeQuery = useDebouncedValue(employeeQuery);
  const [employeeId, setEmployeeId] = useState("");
  const [username, setUsername] = useState("");
  const [newRoles, setNewRoles] = useState<string[]>([]);
  const [drafts, setDrafts] = useState<
    Record<number, { enabled: boolean; roles: string[] }>
  >({});
  const [temporaryPassword, setTemporaryPassword] = useState("");
  const [page, setPage] = useQueryPage("accountPage");
  const updateQueryParams = useUpdateQueryParams();
  const [total, setTotal] = useState(0);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const pageSize = 20;
  const canCreate = has(authorities, "USER_ADMIN:CREATE");
  const canEdit = has(authorities, "USER_ADMIN:EDIT");
  const sortedAccounts = useMemo(
    () => sortRows(accounts, sort, accountSortFields, "employee"),
    [accounts, sort],
  );

  useEffect(() => {
    setQuery(search);
  }, [search]);

  const loadAccounts = useCallback(
    async (term: string, requestedPage: number, enabled: string) => {
      setLoading(true);
      setError("");
      try {
        const params = new URLSearchParams({
          q: term,
          page: String(requestedPage),
          size: String(pageSize),
        });
        if (enabled) params.set("enabled", enabled);
        const response = await listUserAccounts(params);
        setAccounts(response.items);
        setTotal(response.total);
        setDrafts(
          Object.fromEntries(
            response.items.map((account) => [
              account.id,
              { enabled: account.enabled, roles: account.roles },
            ]),
          ),
        );
      } catch (reason) {
        setError(messageOf(reason));
      } finally {
        setLoading(false);
      }
    },
    [],
  );

  useEffect(() => {
    void loadAccounts(search, page, enabledFilter);
    listUserRoles()
      .then(setRoles)
      .catch((reason: unknown) => setError(messageOf(reason)));
  }, [loadAccounts, search, page, enabledFilter]);

  useEffect(() => {
    setEmployeeSearch(debouncedEmployeeQuery.trim());
  }, [debouncedEmployeeQuery]);

  useEffect(() => {
    const controller = new AbortController();
    searchEmployees(employeeSearch, controller.signal)
      .then((response) => setEmployees(response.items))
      .catch((reason: unknown) => {
        if (!controller.signal.aborted) setError(messageOf(reason));
      });
    return () => controller.abort();
  }, [employeeSearch]);

  async function createAccount(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError("");
    setNotice("");
    setTemporaryPassword("");
    setBusy(true);
    try {
      const result = await createUserAccount({
        employeeId: Number(employeeId),
        username: username.trim(),
        roles: newRoles,
      });
      setTemporaryPassword(result.temporaryPassword);
      setNotice(
        `Account created for ${result.account.employeeCode}. Copy the temporary password now; it will not be shown again.`,
      );
      setEmployeeId("");
      setUsername("");
      setNewRoles([]);
      await loadAccounts(search, page, enabledFilter);
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setBusy(false);
    }
  }

  async function saveAccount(account: UserAccount) {
    const draft = drafts[account.id];
    if (!draft || draft.roles.length === 0) {
      setError("At least one role must remain assigned.");
      return;
    }
    setBusy(true);
    setError("");
    setNotice("");
    try {
      await updateUserAccount(account.id, draft);
      setNotice(`Updated access for ${account.employeeCode}.`);
      await loadAccounts(search, page, enabledFilter);
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setBusy(false);
    }
  }

  async function resetPassword(account: UserAccount) {
    if (
      !(await confirm({
        title: "Reset password?",
        message: `Reset the password for ${account.employeeCode}? The current password will stop working.`,
        tone: "warning",
        confirmText: "Reset password",
      }))
    )
      return;
    setBusy(true);
    setError("");
    setNotice("");
    setTemporaryPassword("");
    try {
      const result = await resetUserPassword(account.id);
      setTemporaryPassword(result.temporaryPassword);
      setNotice(
        `Temporary password created for ${account.employeeCode}. The user must change it at next login.`,
      );
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setBusy(false);
    }
  }

  function toggleRole(accountId: number, role: string) {
    setDrafts((current) => {
      const draft = current[accountId];
      if (!draft) return current;
      const assigned = new Set(draft.roles);
      if (assigned.has(role)) assigned.delete(role);
      else assigned.add(role);
      return {
        ...current,
        [accountId]: { ...draft, roles: [...assigned].sort() },
      };
    });
  }

  return (
    <>
      <div className="workflow-stack">
        <ErrorMessage>{error}</ErrorMessage>
        <SuccessMessage>{notice}</SuccessMessage>
        {temporaryPassword && (
          <div className="surface workflow-panel">
            <strong>Temporary password</strong>
            <p>
              <code>{temporaryPassword}</code>
            </p>
            <small>
              Store and share it securely. It is displayed only for this
              response.
            </small>
          </div>
        )}
        {canCreate && (
          <section className="surface workflow-panel">
            <div className="workflow-panel-heading">
              <div>
                <h2>Create account</h2>
                <p>
                  Choose an existing active employee and assign one or more
                  roles.
                </p>
              </div>
            </div>
            <form
              className="form-grid"
              onSubmit={(event) => void createAccount(event)}
            >
              <label className="field-label">
                Find employee
                <span className="inline-actions">
                  <input
                    className="search-input"
                    aria-label="Search employees for an account"
                    value={employeeQuery}
                    onChange={(event) => setEmployeeQuery(event.target.value)}
                    placeholder="Search name or employee code"
                  />
                  <button
                    type="button"
                    className="secondary-button compact-button"
                    onClick={() => setEmployeeSearch(employeeQuery.trim())}
                  >
                    Search
                  </button>
                </span>
              </label>
              <label className="field-label">
                Employee
                <select
                  required
                  value={employeeId}
                  onChange={(event) => setEmployeeId(event.target.value)}
                >
                  <option value="">Select employee</option>
                  {employees
                    .filter(
                      (employee) => employee.employmentStatus === "ACTIVE",
                    )
                    .map((employee) => (
                      <option key={employee.id} value={employee.id}>
                        {employee.employeeCode} · {employee.fullName}
                      </option>
                    ))}
                </select>
              </label>
              <label className="field-label">
                Username
                <input
                  required
                  maxLength={100}
                  value={username}
                  onChange={(event) => setUsername(event.target.value)}
                />
              </label>
              <fieldset className="field-label">
                <legend>Roles</legend>
                {roles.map((role) => (
                  <label className="check-label" key={role.code}>
                    <input
                      type="checkbox"
                      checked={newRoles.includes(role.code)}
                      onChange={() =>
                        setNewRoles((current) =>
                          current.includes(role.code)
                            ? current.filter((value) => value !== role.code)
                            : [...current, role.code],
                        )
                      }
                    />
                    <span>{role.name}</span>
                  </label>
                ))}
              </fieldset>
              <div className="span-two form-actions">
                <button
                  className={`primary-button${busy ? " is-loading" : ""}`}
                  type="submit"
                  disabled={
                    busy ||
                    !employeeId ||
                    !username.trim() ||
                    newRoles.length === 0
                  }
                >
                  {busy ? "Creating…" : "Create account"}
                </button>
              </div>
            </form>
          </section>
        )}
        <section className="surface workflow-panel">
          <div className="workflow-panel-heading">
            <div>
              <h2>Account access</h2>
              <p>
                Role changes and account disablement take effect on the next API
                request.
              </p>
            </div>
            <div className="inline-actions">
              <input
                className="search-input"
                aria-label="Search user accounts"
                placeholder="Search users"
                value={query}
                onChange={(event) => setQuery(event.target.value)}
                onKeyDown={(event) => {
                  if (event.key === "Enter") {
                    event.preventDefault();
                    updateQueryParams({
                      accountQ: query.trim(),
                      accountPage: null,
                    });
                  }
                }}
              />
              <button
                type="button"
                className={`secondary-button compact-button${loading ? " is-loading" : ""}`}
                disabled={loading}
                onClick={() =>
                  updateQueryParams({
                    accountQ: query.trim(),
                    accountPage: null,
                  })
                }
              >
                Search
              </button>
              <select
                aria-label="Filter user accounts by status"
                value={enabledFilter}
                onChange={(event) =>
                  updateQueryParams({
                    accountEnabled: event.target.value,
                    accountPage: null,
                  })
                }
              >
                <option value="">All statuses</option>
                <option value="true">Enabled</option>
                <option value="false">Disabled</option>
              </select>
            </div>
          </div>
          {loading ? (
            <EmptyMessage>Loading user accounts…</EmptyMessage>
          ) : accounts.length === 0 ? (
            <EmptyMessage>No user accounts found.</EmptyMessage>
          ) : (
            <div className="table-scroll">
              <table className="workflow-table">
                <thead>
                  <tr>
                    <SortHeader
                      field="employee"
                      label="Account"
                      sort={sort}
                      onSort={(field) => toggleSort(setSort, field)}
                    />
                    <SortHeader
                      field="enabled"
                      label="Status"
                      sort={sort}
                      onSort={(field) => toggleSort(setSort, field)}
                    />
                    <SortHeader
                      field="roles"
                      label="Roles"
                      sort={sort}
                      onSort={(field) => toggleSort(setSort, field)}
                    />
                    <th>Password</th>
                    {canEdit && <th>Actions</th>}
                  </tr>
                </thead>
                <tbody>
                  {sortedAccounts.map((account) => {
                    const draft = drafts[account.id] ?? {
                      enabled: account.enabled,
                      roles: account.roles,
                    };
                    return (
                      <tr key={account.id}>
                        <td>
                          <strong>{account.employeeName}</strong>
                          <small>
                            {account.employeeCode} · {account.username}
                          </small>
                        </td>
                        <td>
                          {canEdit ? (
                            <label className="check-label">
                              <input
                                type="checkbox"
                                checked={draft.enabled}
                                onChange={(event) =>
                                  setDrafts((current) => ({
                                    ...current,
                                    [account.id]: {
                                      ...draft,
                                      enabled: event.target.checked,
                                    },
                                  }))
                                }
                              />
                              <span>
                                {draft.enabled ? "Enabled" : "Disabled"}
                              </span>
                            </label>
                          ) : (
                            <span
                              className={`status-pill ${account.enabled ? "status-progress" : "status-neutral"}`}
                            >
                              {account.enabled ? "Enabled" : "Disabled"}
                            </span>
                          )}
                        </td>
                        <td>
                          {canEdit ? (
                            <div className="inline-actions">
                              {roles.map((role) => (
                                <label className="check-label" key={role.code}>
                                  <input
                                    type="checkbox"
                                    checked={draft.roles.includes(role.code)}
                                    onChange={() =>
                                      toggleRole(account.id, role.code)
                                    }
                                  />
                                  <span>{role.name}</span>
                                </label>
                              ))}
                            </div>
                          ) : (
                            account.roles.join(", ")
                          )}
                        </td>
                        <td>
                          <span
                            className={`status-pill ${account.mustChangePassword ? "status-progress" : "status-neutral"}`}
                          >
                            {account.mustChangePassword
                              ? "Change required"
                              : "Set"}
                          </span>
                        </td>
                        {canEdit && (
                          <td>
                            <div className="table-actions">
                              <button
                                type="button"
                                className={`text-button${busy ? " is-loading" : ""}`}
                                disabled={busy}
                                onClick={() => void saveAccount(account)}
                              >
                                Save
                              </button>
                              <button
                                type="button"
                                className={`text-button${busy ? " is-loading" : ""}`}
                                disabled={busy}
                                onClick={() => void resetPassword(account)}
                              >
                                Reset password
                              </button>
                            </div>
                          </td>
                        )}
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          )}
          {!loading && accounts.length > 0 && (
            <PageControls
              page={page}
              size={pageSize}
              total={total}
              onPage={setPage}
              loading={loading}
            />
          )}
        </section>
      </div>
      <AppDialog dialog={dialog} onResolve={resolveDialog} />
    </>
  );
}
