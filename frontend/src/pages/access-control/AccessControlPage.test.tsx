import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { AccessControlPage } from "@/pages/access-control/AccessControlPage";

const mocks = vi.hoisted(() => ({
  listAccessRoles: vi.fn(),
  listAccessResources: vi.fn(),
  getRolePermissionMatrix: vi.fn(),
  saveRolePermissions: vi.fn(),
}));

vi.mock("@/services/accessControlService", () => mocks);
vi.mock("@/pages/employees/EmployeeDirectoryPage", () => ({
  EmployeeDirectoryPage: () => <div>Employee directory</div>,
}));

const role = {
  id: 7,
  code: "HR_ADMIN",
  name: "HR Administrator",
  description: null,
  systemRole: true,
  active: true,
  employeeCount: 2,
};

const matrix = {
  roleId: 7,
  roleCode: "HR_ADMIN",
  roleName: "HR Administrator",
  roleActive: true,
  systemRole: true,
  resources: [
    {
      resourceId: 10,
      resourceCode: "ACCESS_CONTROL",
      resourceName: "Access Control",
      description: null,
      active: true,
      permissions: [
        { id: 1, code: "VIEW", name: "View", active: true, granted: true },
        { id: 2, code: "EDIT", name: "Edit", active: true, granted: false },
      ],
    },
  ],
};

describe("AccessControlPage permission mappings", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mocks.listAccessRoles.mockResolvedValue({
      items: [role],
      page: 0,
      size: 100,
      total: 1,
    });
    mocks.listAccessResources.mockResolvedValue({
      items: [],
      page: 0,
      size: 100,
      total: 0,
    });
    mocks.getRolePermissionMatrix.mockResolvedValue(matrix);
    mocks.saveRolePermissions.mockResolvedValue(matrix);
  });

  it("saves the selected role-resource-permission grants as one mapping update", async () => {
    render(
      <MemoryRouter>
        <AccessControlPage
          authorities={[
            "HR_ADMIN",
            "ACCESS_CONTROL:VIEW",
            "ACCESS_CONTROL:EDIT",
            "ACCESS_CONTROL:CREATE",
          ]}
        />
      </MemoryRouter>,
    );

    fireEvent.click(screen.getByRole("tab", { name: "Permission Mapping" }));
    await screen.findByRole("heading", {
      name: "Access Control",
    });
    fireEvent.click(screen.getByRole("checkbox", { name: /EDIT/ }));
    fireEvent.click(screen.getByRole("button", { name: "Save mappings" }));

    await waitFor(() => {
      expect(mocks.saveRolePermissions).toHaveBeenCalledWith(7, [
        { resourceId: 10, permissionId: 1 },
        { resourceId: 10, permissionId: 2 },
      ]);
    });
  });
});
