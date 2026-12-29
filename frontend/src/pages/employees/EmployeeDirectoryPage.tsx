import { useEffect, useMemo, useState } from "react";
import { useFetch } from "@/lib/useFetch";
import {
  useQueryPage,
  useQueryParam,
  useUpdateQueryParams,
} from "@/lib/useQueryParam";
import { useEmployees } from "@/hooks/useEmployees";
import { saveEmployee as saveEmployeeApi } from "@/services/employeeService";
import { listDesignations } from "@/services/organizationService";
import {
  EmptyMessage,
  ErrorMessage,
  SuccessMessage,
} from "@/components/Feedback";
import { PageControls } from "@/components/PageControls";
import { SortHeader } from "@/components/SortHeader";
import { sortRows, toggleSort } from "@/lib/tableSort";
import type {
  DepartmentOption,
  DesignationOption,
  EmployeeRecord,
} from "@/types";
import type { EmployeePayload } from "@/types/requests";
import {
  employeeSortFields,
  formatDate,
  has,
  messageOf,
  sentenceCase,
  statusTone,
  type WorkflowProps,
} from "@/pages/shared/workflowShared";
import { EmployeeEditor } from "@/pages/employees/EmployeeEditor";

export function EmployeeDirectoryPage({
  authorities,
  onManageRoles,
}: WorkflowProps & {
  onManageRoles?: (employee: EmployeeRecord) => void;
}) {
  const { data: departments, error: departmentsError } = useFetch<
    DepartmentOption[]
  >("/departments", []);
  const [designationOptions, setDesignationOptions] = useState<
    DesignationOption[]
  >([]);
  const [query, setQuery] = useState("");
  const [search] = useQueryParam("employeeQ");
  const [page, setPage] = useQueryPage("employeePage");
  const [statusFilter] = useQueryParam("employeeStatus");
  const [departmentFilter] = useQueryParam("employeeDepartment");
  const [designationFilter, setDesignationFilter] = useQueryParam(
    "employeeDesignation",
  );
  const [sort, setSort] = useQueryParam("employeeSort", "employee:asc");
  const updateQueryParams = useUpdateQueryParams();
  const pageSize = 20;
  const [editing, setEditing] = useState<EmployeeRecord | null | undefined>(
    undefined,
  );
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const canCreate = has(authorities, "EMPLOYEE:CREATE");
  const canEdit = has(authorities, "EMPLOYEE:EDIT");
  const {
    employees,
    total,
    loading,
    error: employeeError,
    refresh: refreshEmployees,
  } = useEmployees({
    search,
    page,
    status: statusFilter,
    departmentId: departmentFilter,
    designationId: designationFilter,
  });
  const sortedEmployees = useMemo(
    () => sortRows(employees, sort, employeeSortFields, "employee"),
    [employees, sort],
  );

  useEffect(() => {
    setQuery(search);
  }, [search]);
  useEffect(() => {
    if (!departmentFilter) {
      setDesignationOptions([]);
      setDesignationFilter("");
      return;
    }
    let active = true;
    listDesignations(departmentFilter)
      .then((result) => {
        if (active) setDesignationOptions(result);
      })
      .catch((reason: unknown) => {
        if (active) setError(messageOf(reason));
      });
    return () => {
      active = false;
    };
  }, [departmentFilter]);

  async function saveEmployee(payload: EmployeePayload) {
    setBusy(true);
    setError("");
    try {
      await saveEmployeeApi(editing ? editing.id : null, payload);
      setNotice(editing ? "Employee updated." : "Employee created.");
      setEditing(undefined);
      refreshEmployees();
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="workflow-stack">
      <ErrorMessage>{error || employeeError || departmentsError}</ErrorMessage>
      <SuccessMessage>{notice}</SuccessMessage>
      {editing !== undefined && (
        <EmployeeEditor
          employee={editing}
          departments={departments}
          employees={employees}
          busy={busy}
          onCancel={() => setEditing(undefined)}
          onSave={(payload) => void saveEmployee(payload)}
        />
      )}
      <section className="surface workflow-panel">
        <div className="workflow-panel-heading">
          <div>
            <h2>Employee records</h2>
            <p>Maintain employee records used by performance cycles.</p>
          </div>
          <div className="inline-actions">
            <input
              className="search-input"
              aria-label="Search employees"
              placeholder="Search by name or code"
              value={query}
              onChange={(event) => setQuery(event.target.value)}
              onKeyDown={(event) => {
                if (event.key === "Enter") {
                  event.preventDefault();
                  updateQueryParams({
                    employeeQ: query.trim(),
                    employeePage: null,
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
                  employeeQ: query.trim(),
                  employeePage: null,
                })
              }
            >
              Search
            </button>
            <select
              aria-label="Filter employees by status"
              value={statusFilter}
              onChange={(event) =>
                updateQueryParams({
                  employeeStatus: event.target.value,
                  employeePage: null,
                })
              }
            >
              <option value="">All statuses</option>
              <option value="ACTIVE">Active</option>
              <option value="INACTIVE">Inactive</option>
            </select>
            <select
              aria-label="Filter employees by department"
              value={departmentFilter}
              onChange={(event) =>
                updateQueryParams({
                  employeeDepartment: event.target.value,
                  employeeDesignation: null,
                  employeePage: null,
                })
              }
            >
              <option value="">All departments</option>
              {departments.map((department) => (
                <option key={department.id} value={department.id}>
                  {department.name}
                </option>
              ))}
            </select>
            <select
              aria-label="Filter employees by designation"
              value={designationFilter}
              disabled={!departmentFilter}
              onChange={(event) =>
                updateQueryParams({
                  employeeDesignation: event.target.value,
                  employeePage: null,
                })
              }
            >
              <option value="">All designations</option>
              {designationOptions.map((designation) => (
                <option key={designation.id} value={designation.id}>
                  {designation.name}
                </option>
              ))}
            </select>
            {canCreate && (
              <button
                type="button"
                className="primary-button compact-button"
                onClick={() => setEditing(null)}
              >
                Add employee
              </button>
            )}
          </div>
        </div>
        {loading ? (
          <EmptyMessage>Loading employees…</EmptyMessage>
        ) : employees.length === 0 ? (
          <EmptyMessage>No employees match this search.</EmptyMessage>
        ) : (
          <div className="table-scroll">
            <table className="workflow-table">
              <thead>
                <tr>
                  <SortHeader
                    field="employee"
                    label="Employee"
                    sort={sort}
                    onSort={(field) => toggleSort(setSort, field)}
                  />
                  <SortHeader
                    field="department"
                    label="Department"
                    sort={sort}
                    onSort={(field) => toggleSort(setSort, field)}
                  />
                  <SortHeader
                    field="designation"
                    label="Designation"
                    sort={sort}
                    onSort={(field) => toggleSort(setSort, field)}
                  />
                  <SortHeader
                    field="manager"
                    label="Manager"
                    sort={sort}
                    onSort={(field) => toggleSort(setSort, field)}
                  />
                  <SortHeader
                    field="joined"
                    label="Joined"
                    sort={sort}
                    onSort={(field) => toggleSort(setSort, field)}
                  />
                  <SortHeader
                    field="status"
                    label="Status"
                    sort={sort}
                    onSort={(field) => toggleSort(setSort, field)}
                  />
                  {(canEdit || onManageRoles) && <th>Actions</th>}
                </tr>
              </thead>
              <tbody>
                {sortedEmployees.map((employee) => (
                  <tr key={employee.id}>
                    <td>
                      <strong>{employee.fullName}</strong>
                      <small>
                        {employee.employeeCode} · {employee.email}
                      </small>
                    </td>
                    <td>{employee.departmentName}</td>
                    <td>{employee.designationName}</td>
                    <td>{employee.managerName || "—"}</td>
                    <td>{formatDate(employee.dateOfJoining)}</td>
                    <td>
                      <span
                        className={`status-pill ${statusTone(employee.employmentStatus)}`}
                      >
                        {sentenceCase(employee.employmentStatus)}
                      </span>
                    </td>
                    {(canEdit || onManageRoles) && (
                      <td>
                        <div className="inline-actions">
                          {canEdit && (
                            <button
                              className="text-button"
                              type="button"
                              onClick={() => setEditing(employee)}
                            >
                              Edit
                            </button>
                          )}
                          {onManageRoles && (
                            <button
                              className="text-button"
                              type="button"
                              onClick={() => onManageRoles(employee)}
                            >
                              Roles
                            </button>
                          )}
                        </div>
                      </td>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        {!loading && employees.length > 0 && (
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
  );
}
