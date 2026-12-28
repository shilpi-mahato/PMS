import { useEffect, useState, type FormEvent } from "react";
import { ErrorMessage } from "@/components/Feedback";
import type {
  DepartmentOption,
  DesignationOption,
  EmployeeRecord,
} from "@/types";
import { listDesignations } from "@/services/organizationService";
import type { EmployeePayload } from "@/types/requests";
import { messageOf } from "@/pages/shared/workflowShared";

export function EmployeeEditor({
  employee,
  departments,
  employees,
  busy,
  onCancel,
  onSave,
}: {
  employee: EmployeeRecord | null;
  departments: DepartmentOption[];
  employees: EmployeeRecord[];
  busy: boolean;
  onCancel: () => void;
  onSave: (payload: EmployeePayload) => void;
}) {
  const [employeeCode, setEmployeeCode] = useState(
    employee?.employeeCode ?? "",
  );
  const [firstName, setFirstName] = useState(employee?.firstName ?? "");
  const [lastName, setLastName] = useState(employee?.lastName ?? "");
  const [email, setEmail] = useState(employee?.email ?? "");
  const [phone, setPhone] = useState(employee?.phone ?? "");
  const [departmentId, setDepartmentId] = useState(
    String(employee?.departmentId ?? ""),
  );
  const [designationId, setDesignationId] = useState(
    String(employee?.designationId ?? ""),
  );
  const [managerId, setManagerId] = useState(String(employee?.managerId ?? ""));
  const [techLeadId, setTechLeadId] = useState(
    String(employee?.techLeadId ?? ""),
  );
  const [dateOfJoining, setDateOfJoining] = useState(
    employee?.dateOfJoining ?? "",
  );
  const [employmentStatus, setEmploymentStatus] = useState<
    EmployeePayload["employmentStatus"]
  >(employee?.employmentStatus ?? "ACTIVE");
  const [designations, setDesignations] = useState<DesignationOption[]>([]);
  const [error, setError] = useState("");

  useEffect(() => {
    if (!departmentId) {
      setDesignations([]);
      return;
    }
    let active = true;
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

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError("");
    if (!departmentId || !designationId || !dateOfJoining) {
      setError("Department, designation, and start date are required.");
      return;
    }
    onSave({
      employeeCode: employeeCode.trim(),
      firstName: firstName.trim(),
      lastName: lastName.trim(),
      email: email.trim(),
      phone: phone.trim() || null,
      departmentId: Number(departmentId),
      designationId: Number(designationId),
      managerId: managerId ? Number(managerId) : null,
      techLeadId: techLeadId ? Number(techLeadId) : null,
      dateOfJoining,
      employmentStatus,
    });
  }

  const possibleManagers = employees.filter(
    (person) => person.id !== employee?.id,
  );
  return (
    <section className="surface workflow-panel">
      <div className="workflow-panel-heading">
        <div>
          <h2>{employee ? "Edit employee" : "Add employee"}</h2>
          <p>
            Fields marked required are used by cycle eligibility and
            assignments.
          </p>
        </div>
        <button className="text-button" type="button" onClick={onCancel}>
          Cancel
        </button>
      </div>
      <ErrorMessage>{error}</ErrorMessage>
      <form className="form-grid" onSubmit={submit}>
        <label className="field-label">
          Employee code
          <input
            required
            maxLength={30}
            value={employeeCode}
            onChange={(event) => setEmployeeCode(event.target.value)}
          />
        </label>
        <label className="field-label">
          First name
          <input
            required
            maxLength={100}
            value={firstName}
            onChange={(event) => setFirstName(event.target.value)}
          />
        </label>
        <label className="field-label">
          Last name
          <input
            required
            maxLength={100}
            value={lastName}
            onChange={(event) => setLastName(event.target.value)}
          />
        </label>
        <label className="field-label">
          Email
          <input
            required
            type="email"
            maxLength={255}
            value={email}
            onChange={(event) => setEmail(event.target.value)}
          />
        </label>
        <label className="field-label">
          Phone
          <input
            pattern="[0-9+() -]{7,20}"
            maxLength={20}
            value={phone}
            onChange={(event) => setPhone(event.target.value)}
          />
        </label>
        <label className="field-label">
          Department
          <select
            required
            value={departmentId}
            onChange={(event) => {
              setDepartmentId(event.target.value);
              setDesignationId("");
            }}
          >
            <option value="">Select department</option>
            {departments.map((department) => (
              <option value={department.id} key={department.id}>
                {department.name}
              </option>
            ))}
          </select>
        </label>
        <label className="field-label">
          Designation
          <select
            required
            disabled={!departmentId}
            value={designationId}
            onChange={(event) => setDesignationId(event.target.value)}
          >
            <option value="">Select designation</option>
            {designations.map((designation) => (
              <option key={designation.id} value={designation.id}>
                {designation.name}
              </option>
            ))}
          </select>
        </label>
        <label className="field-label">
          Manager
          <select
            value={managerId}
            onChange={(event) => setManagerId(event.target.value)}
          >
            <option value="">No manager</option>
            {possibleManagers.map((person) => (
              <option value={person.id} key={person.id}>
                {person.employeeCode} · {person.fullName}
              </option>
            ))}
          </select>
        </label>
        <label className="field-label">
          Tech lead
          <select
            value={techLeadId}
            onChange={(event) => setTechLeadId(event.target.value)}
          >
            <option value="">No tech lead</option>
            {possibleManagers.map((person) => (
              <option value={person.id} key={person.id}>
                {person.employeeCode} · {person.fullName}
              </option>
            ))}
          </select>
        </label>
        <label className="field-label">
          Date of joining
          <input
            required
            type="date"
            value={dateOfJoining}
            onChange={(event) => setDateOfJoining(event.target.value)}
          />
        </label>
        <label className="field-label">
          Employment status
          <select
            value={employmentStatus}
            onChange={(event) =>
              setEmploymentStatus(
                event.target.value as EmployeePayload["employmentStatus"],
              )
            }
          >
            <option value="ACTIVE">Active</option>
            <option value="INACTIVE">Inactive</option>
          </select>
        </label>
        <div className="span-two inline-actions form-actions">
          <button
            className={`secondary-button${busy ? " is-loading" : ""}`}
            disabled={busy}
            type="button"
            onClick={onCancel}
          >
            Cancel
          </button>
          <button
            className={`primary-button${busy ? " is-loading" : ""}`}
            disabled={busy}
            type="submit"
          >
            {busy ? "Saving…" : employee ? "Save changes" : "Create employee"}
          </button>
        </div>
      </form>
    </section>
  );
}
