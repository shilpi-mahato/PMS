import {
  useCallback,
  useEffect,
  useMemo,
  useState,
  type FormEvent,
} from "react";
import { AppDialog, useAppDialog } from "@/components/AppDialog";
import {
  EmptyMessage,
  ErrorMessage,
  SuccessMessage,
} from "@/components/Feedback";
import { EmployeeDirectoryPage } from "@/pages/employees/EmployeeDirectoryPage";
import {
  createAccessResource,
  createAccessRole,
  getEmployeeRoleAssignments,
  getRolePermissionMatrix,
  listAccessResources,
  listAccessRoles,
  saveEmployeeRoleAssignments,
  saveRolePermissions,
  setAccessResourceActive,
  setAccessRoleActive,
  updateAccessResource,
  updateAccessRole,
  type AccessResource,
  type AccessRole,
  type EmployeeRoleAssignments,
  type ResourcePayload,
  type RolePermissionMatrix,
  type RolePayload,
} from "@/services/accessControlService";
import type { EmployeeRecord } from "@/types";
import { messageOf, type WorkflowProps } from "@/pages/shared/workflowShared";

type Tab = "employees" | "roles" | "resources" | "permissions";

const emptyRole: RolePayload = { roleCode: "", roleName: "", description: "" };
const emptyResource: ResourcePayload = {
  resourceCode: "",
  resourceName: "",
  description: "",
  routePath: "",
  displayOrder: 0,
  showInMenu: true,
};

const tabs: { id: Tab; label: string }[] = [
  { id: "employees", label: "Employee Master" },
  { id: "roles", label: "Role Master" },
  { id: "resources", label: "Resource Master" },
  { id: "permissions", label: "Permission Mapping" },
];

export function AccessControlPage({ authorities }: WorkflowProps) {
  const { dialog, confirm, resolveDialog } = useAppDialog();
  const [tab, setTab] = useState<Tab>("employees");
  const [roles, setRoles] = useState<AccessRole[]>([]);
  const [resources, setResources] = useState<AccessResource[]>([]);
  const [roleQuery, setRoleQuery] = useState("");
  const [resourceQuery, setResourceQuery] = useState("");
  const [roleDraft, setRoleDraft] = useState<RolePayload>(emptyRole);
  const [editingRole, setEditingRole] = useState<AccessRole | null>(null);
  const [resourceDraft, setResourceDraft] =
    useState<ResourcePayload>(emptyResource);
  const [editingResource, setEditingResource] = useState<AccessResource | null>(
    null,
  );
  const [selectedRoleId, setSelectedRoleId] = useState<number | null>(null);
  const [matrix, setMatrix] = useState<RolePermissionMatrix | null>(null);
  const [selectedEmployee, setSelectedEmployee] =
    useState<EmployeeRecord | null>(null);
  const [employeeRoles, setEmployeeRoles] =
    useState<EmployeeRoleAssignments | null>(null);
  const [selectedRoleCodes, setSelectedRoleCodes] = useState<string[]>([]);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");

  const canCreate = authorities.includes("ACCESS_CONTROL:CREATE");
  const canEdit = authorities.includes("ACCESS_CONTROL:EDIT");
  const matrixReady = matrix?.roleId === selectedRoleId;

  const refreshRoles = useCallback(async () => {
    const response = await listAccessRoles(roleQuery);
    setRoles(response.items);
    setSelectedRoleId((current) =>
      current && response.items.some((role) => role.id === current)
        ? current
        : (response.items[0]?.id ?? null),
    );
  }, [roleQuery]);

  const refreshResources = useCallback(async () => {
    const response = await listAccessResources(resourceQuery);
    setResources(response.items);
  }, [resourceQuery]);

  useEffect(() => {
    Promise.all([refreshRoles(), refreshResources()])
      .catch((reason: unknown) => setError(messageOf(reason)))
      .finally(() => setLoading(false));
  }, [refreshResources, refreshRoles]);

  useEffect(() => {
    if (tab !== "permissions" || selectedRoleId === null) return;
    let active = true;
    getRolePermissionMatrix(selectedRoleId)
      .then((result) => {
        if (active) setMatrix(result);
      })
      .catch((reason: unknown) => {
        if (active) setError(messageOf(reason));
      });
    return () => {
      active = false;
    };
  }, [tab, selectedRoleId]);

  async function submitRole(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError("");
    setNotice("");
    try {
      if (editingRole) {
        await updateAccessRole(editingRole.id, {
          roleName: roleDraft.roleName.trim(),
          description: roleDraft.description.trim(),
        });
        setNotice("Role details updated.");
      } else {
        await createAccessRole({
          ...roleDraft,
          roleCode: roleDraft.roleCode.trim().toUpperCase(),
          roleName: roleDraft.roleName.trim(),
          description: roleDraft.description.trim(),
        });
        setNotice("Role created.");
      }
      setRoleDraft(emptyRole);
      setEditingRole(null);
      await refreshRoles();
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setBusy(false);
    }
  }

  async function toggleRole(role: AccessRole) {
    const action = role.active ? "deactivate" : "activate";
    if (
      !(await confirm({
        title: `${action[0].toUpperCase()}${action.slice(1)} role?`,
        message: `This changes access for everyone assigned the ${role.name} role.`,
        tone: "warning",
        confirmText: action[0].toUpperCase() + action.slice(1),
      }))
    )
      return;
    setBusy(true);
    setError("");
    try {
      await setAccessRoleActive(role.id, !role.active);
      setNotice(`${role.name} ${role.active ? "deactivated" : "activated"}.`);
      await refreshRoles();
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setBusy(false);
    }
  }

  async function submitResource(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError("");
    setNotice("");
    try {
      const payload = {
        ...resourceDraft,
        resourceCode: resourceDraft.resourceCode.trim().toUpperCase(),
        resourceName: resourceDraft.resourceName.trim(),
        description: resourceDraft.description.trim(),
        routePath: resourceDraft.routePath.trim(),
      };
      if (editingResource) {
        await updateAccessResource(editingResource.id, payload);
        setNotice("Resource details updated.");
      } else {
        await createAccessResource(payload);
        setNotice("Resource created.");
      }
      setEditingResource(null);
      setResourceDraft(emptyResource);
      await refreshResources();
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setBusy(false);
    }
  }

  async function toggleResource(resource: AccessResource) {
    const action = resource.active ? "deactivate" : "activate";
    if (
      !(await confirm({
        title: `${action[0].toUpperCase()}${action.slice(1)} resource?`,
        message: `${resource.name} will ${resource.active ? "no longer grant access" : "be available"} through role permissions.`,
        tone: "warning",
        confirmText: action[0].toUpperCase() + action.slice(1),
      }))
    )
      return;
    setBusy(true);
    setError("");
    try {
      await setAccessResourceActive(resource.id, !resource.active);
      setNotice(
        `${resource.name} ${resource.active ? "deactivated" : "activated"}.`,
      );
      await refreshResources();
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setBusy(false);
    }
  }

  async function selectEmployee(employee: EmployeeRecord) {
    setSelectedEmployee(employee);
    setEmployeeRoles(null);
    setError("");
    try {
      const assigned = await getEmployeeRoleAssignments(employee.id);
      setEmployeeRoles(assigned);
      setSelectedRoleCodes(
        assigned.roles.filter((role) => role.assigned).map((role) => role.code),
      );
    } catch (reason) {
      setError(messageOf(reason));
    }
  }

  async function saveEmployeeRoles() {
    if (!selectedEmployee) return;
    if (!selectedRoleCodes.length) {
      setError("At least one role must remain assigned.");
      return;
    }
    setBusy(true);
    setError("");
    setNotice("");
    try {
      const result = await saveEmployeeRoleAssignments(
        selectedEmployee.id,
        selectedRoleCodes,
      );
      setEmployeeRoles(result);
      setSelectedRoleCodes(
        result.roles.filter((role) => role.assigned).map((role) => role.code),
      );
      setNotice(`Roles updated for ${result.employeeCode}.`);
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setBusy(false);
    }
  }

  const selectedRole = useMemo(
    () => roles.find((role) => role.id === selectedRoleId) ?? null,
    [roles, selectedRoleId],
  );

  function togglePermission(resourceId: number, permissionId: number) {
    setMatrix((current) =>
      current
        ? {
            ...current,
            resources: current.resources.map((resource) =>
              resource.resourceId !== resourceId
                ? resource
                : {
                    ...resource,
                    permissions: resource.permissions.map((permission) =>
                      permission.id === permissionId
                        ? { ...permission, granted: !permission.granted }
                        : permission,
                    ),
                  },
            ),
          }
        : current,
    );
  }

  async function savePermissions() {
    if (!matrix) return;
    setBusy(true);
    setError("");
    setNotice("");
    try {
      const mappings = matrix.resources.flatMap((resource) =>
        resource.active
          ? resource.permissions
              .filter((permission) => permission.active && permission.granted)
              .map((permission) => ({
                resourceId: resource.resourceId,
                permissionId: permission.id,
              }))
          : [],
      );
      const updated = await saveRolePermissions(matrix.roleId, mappings);
      setMatrix(updated);
      setNotice(`Permissions saved for ${updated.roleName}.`);
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="workflow-stack access-control-page">
      <ErrorMessage>{error}</ErrorMessage>
      <SuccessMessage>{notice}</SuccessMessage>
      <div
        className="access-control-tabs"
        role="tablist"
        aria-label="Access control sections"
      >
        {tabs.map((item) => (
          <button
            key={item.id}
            id={`access-tab-${item.id}`}
            type="button"
            role="tab"
            aria-selected={tab === item.id}
            aria-controls={`access-panel-${item.id}`}
            className={`access-control-tab${tab === item.id ? " selected" : ""}`}
            onClick={() => setTab(item.id)}
          >
            {item.label}
          </button>
        ))}
      </div>

      <section
        id={`access-panel-${tab}`}
        role="tabpanel"
        aria-labelledby={`access-tab-${tab}`}
        className="access-control-panel"
      >
        {tab === "employees" && (
          <>
            <EmployeeDirectoryPage
              authorities={authorities}
              onManageRoles={(employee) => void selectEmployee(employee)}
            />
            {selectedEmployee && (
              <section className="surface workflow-panel">
                <div className="workflow-panel-heading">
                  <div>
                    <h2>Role assignments: {selectedEmployee.fullName}</h2>
                    <p>
                      {selectedEmployee.employeeCode} ·{" "}
                      {selectedEmployee.employmentStatus}
                    </p>
                  </div>
                  <button
                    className="text-button"
                    type="button"
                    onClick={() => {
                      setSelectedEmployee(null);
                      setEmployeeRoles(null);
                    }}
                  >
                    Close
                  </button>
                </div>
                {!employeeRoles ? (
                  <EmptyMessage>Loading role assignments…</EmptyMessage>
                ) : (
                  <>
                    <div className="access-role-options">
                      {employeeRoles.roles.map((role) => {
                        const checked = selectedRoleCodes.includes(role.code);
                        return (
                          <label className="access-role-option" key={role.id}>
                            <input
                              type="checkbox"
                              checked={checked}
                              disabled={
                                busy ||
                                employeeRoles.employmentStatus !== "ACTIVE" ||
                                !canEdit ||
                                (!role.active && !checked)
                              }
                              onChange={() =>
                                setSelectedRoleCodes((current) =>
                                  checked
                                    ? current.filter(
                                        (code) => code !== role.code,
                                      )
                                    : [...current, role.code],
                                )
                              }
                            />
                            <span>
                              <strong>{role.name}</strong>
                              <small>
                                {role.code}
                                {!role.active ? " · Inactive" : ""}
                              </small>
                            </span>
                          </label>
                        );
                      })}
                    </div>
                    <button
                      type="button"
                      className="primary-button"
                      disabled={
                        busy ||
                        employeeRoles.employmentStatus !== "ACTIVE" ||
                        !canEdit
                      }
                      onClick={() => void saveEmployeeRoles()}
                    >
                      {busy ? "Saving…" : "Save role assignments"}
                    </button>
                  </>
                )}
              </section>
            )}
          </>
        )}

        {tab === "roles" && (
          <div className="workflow-columns access-control-columns">
            <section className="surface workflow-panel">
              <div className="workflow-panel-heading">
                <div>
                  <h2>{editingRole ? "Edit role" : "Create role"}</h2>
                  <p>System roles are protected from deactivation.</p>
                </div>
              </div>
              <form
                className="access-control-form"
                onSubmit={(event) => void submitRole(event)}
              >
                {!editingRole && (
                  <label>
                    Role code
                    <input
                      required
                      maxLength={30}
                      pattern="[A-Za-z][A-Za-z0-9_]{1,29}"
                      value={roleDraft.roleCode}
                      onChange={(event) =>
                        setRoleDraft({
                          ...roleDraft,
                          roleCode: event.target.value,
                        })
                      }
                    />
                  </label>
                )}
                <label>
                  Role name
                  <input
                    required
                    maxLength={100}
                    value={roleDraft.roleName}
                    onChange={(event) =>
                      setRoleDraft({
                        ...roleDraft,
                        roleName: event.target.value,
                      })
                    }
                  />
                </label>
                <label>
                  Description
                  <textarea
                    maxLength={500}
                    value={roleDraft.description}
                    onChange={(event) =>
                      setRoleDraft({
                        ...roleDraft,
                        description: event.target.value,
                      })
                    }
                  />
                </label>
                {(editingRole ? canEdit : canCreate) && (
                  <button
                    className="primary-button"
                    disabled={busy}
                    type="submit"
                  >
                    {busy
                      ? "Saving…"
                      : editingRole
                        ? "Save role"
                        : "Create role"}
                  </button>
                )}
                {editingRole && (
                  <button
                    className="secondary-button"
                    type="button"
                    onClick={() => {
                      setEditingRole(null);
                      setRoleDraft(emptyRole);
                    }}
                  >
                    Cancel edit
                  </button>
                )}
              </form>
            </section>
            <section className="surface workflow-panel">
              <div className="workflow-panel-heading access-control-list-heading">
                <div>
                  <h2>Roles</h2>
                  <p>{roles.length} roles shown</p>
                </div>
                <input
                  className="search-input"
                  aria-label="Search roles"
                  placeholder="Search roles"
                  value={roleQuery}
                  onChange={(event) => {
                    setLoading(true);
                    setError("");
                    setRoleQuery(event.target.value);
                  }}
                />
              </div>
              {loading ? (
                <EmptyMessage>Loading roles…</EmptyMessage>
              ) : roles.length === 0 ? (
                <EmptyMessage>No roles found.</EmptyMessage>
              ) : (
                <div className="table-scroll">
                  <table className="workflow-table">
                    <thead>
                      <tr>
                        <th>Role</th>
                        <th>Employees</th>
                        <th>Status</th>
                        <th>Actions</th>
                      </tr>
                    </thead>
                    <tbody>
                      {roles.map((role) => (
                        <tr key={role.id}>
                          <td>
                            <strong>{role.name}</strong>
                            <small>
                              {role.code}
                              {role.systemRole ? " · System" : ""}
                            </small>
                          </td>
                          <td>{role.employeeCount}</td>
                          <td>
                            <span
                              className={`status-pill status-${role.active ? "active" : "inactive"}`}
                            >
                              {role.active ? "Active" : "Inactive"}
                            </span>
                          </td>
                          <td>
                            <div className="inline-actions">
                              {canEdit && (
                                <button
                                  className="text-button"
                                  type="button"
                                  onClick={() => {
                                    setEditingRole(role);
                                    setRoleDraft({
                                      roleCode: role.code,
                                      roleName: role.name,
                                      description: role.description ?? "",
                                    });
                                  }}
                                >
                                  Edit
                                </button>
                              )}
                              {canEdit && (
                                <button
                                  className="text-button"
                                  type="button"
                                  disabled={
                                    busy || (role.systemRole && role.active)
                                  }
                                  onClick={() => void toggleRole(role)}
                                >
                                  {role.active ? "Deactivate" : "Activate"}
                                </button>
                              )}
                            </div>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </section>
          </div>
        )}

        {tab === "resources" && (
          <div className="workflow-columns access-control-columns">
            <section className="surface workflow-panel">
              <div className="workflow-panel-heading">
                <div>
                  <h2>
                    {editingResource ? "Edit resource" : "Register resource"}
                  </h2>
                  <p>System resources are protected from deactivation.</p>
                </div>
              </div>
              <form
                className="access-control-form"
                onSubmit={(event) => void submitResource(event)}
              >
                {!editingResource && (
                  <label>
                    Resource code
                    <input
                      required
                      maxLength={50}
                      pattern="[A-Za-z][A-Za-z0-9_]{1,49}"
                      value={resourceDraft.resourceCode}
                      onChange={(event) =>
                        setResourceDraft({
                          ...resourceDraft,
                          resourceCode: event.target.value,
                        })
                      }
                    />
                  </label>
                )}
                <label>
                  Resource name
                  <input
                    required
                    maxLength={100}
                    value={resourceDraft.resourceName}
                    onChange={(event) =>
                      setResourceDraft({
                        ...resourceDraft,
                        resourceName: event.target.value,
                      })
                    }
                  />
                </label>
                <label>
                  Description
                  <textarea
                    maxLength={500}
                    value={resourceDraft.description}
                    onChange={(event) =>
                      setResourceDraft({
                        ...resourceDraft,
                        description: event.target.value,
                      })
                    }
                  />
                </label>
                <label>
                  Route path
                  <input
                    required
                    maxLength={200}
                    pattern="/[A-Za-z0-9][A-Za-z0-9_/-]*"
                    value={resourceDraft.routePath}
                    onChange={(event) =>
                      setResourceDraft({
                        ...resourceDraft,
                        routePath: event.target.value,
                      })
                    }
                  />
                </label>
                <label>
                  Display order
                  <input
                    type="number"
                    min={0}
                    required
                    value={resourceDraft.displayOrder}
                    onChange={(event) =>
                      setResourceDraft({
                        ...resourceDraft,
                        displayOrder: Number(event.target.value),
                      })
                    }
                  />
                </label>
                <label className="access-checkbox-label">
                  <input
                    type="checkbox"
                    checked={resourceDraft.showInMenu}
                    onChange={(event) =>
                      setResourceDraft({
                        ...resourceDraft,
                        showInMenu: event.target.checked,
                      })
                    }
                  />
                  Show in navigation
                </label>
                {(editingResource ? canEdit : canCreate) && (
                  <button
                    className="primary-button"
                    disabled={busy}
                    type="submit"
                  >
                    {busy
                      ? "Saving…"
                      : editingResource
                        ? "Save resource"
                        : "Add resource"}
                  </button>
                )}
                {editingResource && (
                  <button
                    className="secondary-button"
                    type="button"
                    onClick={() => {
                      setEditingResource(null);
                      setResourceDraft(emptyResource);
                    }}
                  >
                    Cancel edit
                  </button>
                )}
              </form>
            </section>
            <section className="surface workflow-panel">
              <div className="workflow-panel-heading access-control-list-heading">
                <div>
                  <h2>Resources</h2>
                  <p>Registered screens and modules</p>
                </div>
                <input
                  className="search-input"
                  aria-label="Search resources"
                  placeholder="Search resources"
                  value={resourceQuery}
                  onChange={(event) => {
                    setLoading(true);
                    setError("");
                    setResourceQuery(event.target.value);
                  }}
                />
              </div>
              {loading ? (
                <EmptyMessage>Loading resources…</EmptyMessage>
              ) : resources.length === 0 ? (
                <EmptyMessage>No resources found.</EmptyMessage>
              ) : (
                <div className="table-scroll">
                  <table className="workflow-table">
                    <thead>
                      <tr>
                        <th>Resource</th>
                        <th>Permissions</th>
                        <th>Status</th>
                        <th>Actions</th>
                      </tr>
                    </thead>
                    <tbody>
                      {resources.map((resource) => (
                        <tr key={resource.id}>
                          <td>
                            <strong>{resource.name}</strong>
                            <small>
                              {resource.code} · {resource.routePath}
                              {resource.systemResource ? " · System" : ""}
                            </small>
                          </td>
                          <td>
                            {resource.permissions.length
                              ? resource.permissions.join(", ")
                              : "—"}
                          </td>
                          <td>
                            <span
                              className={`status-pill status-${resource.active ? "active" : "inactive"}`}
                            >
                              {resource.active ? "Active" : "Inactive"}
                            </span>
                          </td>
                          <td>
                            <div className="inline-actions">
                              {canEdit && (
                                <button
                                  className="text-button"
                                  type="button"
                                  onClick={() => {
                                    setEditingResource(resource);
                                    setResourceDraft({
                                      resourceCode: resource.code,
                                      resourceName: resource.name,
                                      description: resource.description ?? "",
                                      routePath: resource.routePath,
                                      displayOrder: resource.displayOrder,
                                      showInMenu: resource.showInMenu,
                                    });
                                  }}
                                >
                                  Edit
                                </button>
                              )}
                              {canEdit && (
                                <button
                                  className="text-button"
                                  type="button"
                                  disabled={
                                    busy ||
                                    (resource.systemResource && resource.active)
                                  }
                                  onClick={() => void toggleResource(resource)}
                                >
                                  {resource.active ? "Deactivate" : "Activate"}
                                </button>
                              )}
                            </div>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </section>
          </div>
        )}

        {tab === "permissions" && (
          <section className="surface workflow-panel">
            <div className="workflow-panel-heading">
              <div>
                <h2>Role → Resource → Permission</h2>
                <p>
                  Only active roles, resources and permissions can receive
                  grants.
                </p>
              </div>
              <div className="inline-actions">
                <label>
                  Select role
                  <select
                    aria-label="Select role to map permissions"
                    value={selectedRoleId ?? ""}
                    onChange={(event) =>
                      setSelectedRoleId(
                        event.target.value ? Number(event.target.value) : null,
                      )
                    }
                  >
                    {roles.map((role) => (
                      <option key={role.id} value={role.id}>
                        {role.name}
                        {role.active ? "" : " (Inactive)"}
                      </option>
                    ))}
                  </select>
                </label>
                <button
                  type="button"
                  className="primary-button"
                  disabled={!matrix || !matrix.roleActive || busy || !canEdit}
                  onClick={() => void savePermissions()}
                >
                  {busy ? "Saving…" : "Save mappings"}
                </button>
              </div>
            </div>
            {loading || (selectedRoleId !== null && !matrixReady && !error) ? (
              <EmptyMessage>Loading permissions…</EmptyMessage>
            ) : !matrixReady || !matrix || !selectedRole ? (
              <EmptyMessage>
                Select an available role to manage its permissions.
              </EmptyMessage>
            ) : (
              <div className="access-permission-grid">
                {matrix.resources.map((resource) => (
                  <section
                    className="access-permission-resource"
                    key={resource.resourceId}
                  >
                    <div>
                      <h3>{resource.resourceName}</h3>
                      <small>
                        {resource.resourceCode}
                        {!resource.active ? " · Inactive resource" : ""}
                      </small>
                    </div>
                    <div className="access-permission-options">
                      {resource.permissions.map((permission) => (
                        <label
                          key={permission.id}
                          className="access-role-option"
                        >
                          <input
                            type="checkbox"
                            checked={permission.granted}
                            disabled={
                              !canEdit ||
                              !matrix.roleActive ||
                              !resource.active ||
                              !permission.active
                            }
                            onChange={() =>
                              togglePermission(
                                resource.resourceId,
                                permission.id,
                              )
                            }
                          />
                          <span>
                            <strong>{permission.code}</strong>
                            {!permission.active && <small>Inactive</small>}
                          </span>
                        </label>
                      ))}
                    </div>
                  </section>
                ))}
              </div>
            )}
          </section>
        )}
      </section>
      <AppDialog dialog={dialog} onResolve={resolveDialog} />
    </div>
  );
}
