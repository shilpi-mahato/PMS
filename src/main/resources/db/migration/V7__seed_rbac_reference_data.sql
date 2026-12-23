
-- ============================================================
-- V7: RBAC REFERENCE DATA
--
-- Seeds:
--   1. Roles
--   2. Permissions
--   3. Resources
--   4. Role-resource-permission mappings
--
-- Important:
--   Reviewer L1 and L2 are NOT permanent roles.
--   Reviewer access is determined by reviewer assignment.
--   Employees receive their roles through employee_role_mapping.
-- ============================================================


-- ============================================================
-- 1. ROLES
-- ============================================================

INSERT INTO role_master (
    role_code,
    role_name,
    description,
    is_active
)
VALUES
    (
        'HR_ADMIN',
        'HR Administrator',
        'Manages performance cycles, KPI library, access control and HR operations.',
        TRUE
    ),
    (
        'EMPLOYEE',
        'Employee',
        'Accesses personal appraisal and assigned review responsibilities.',
        TRUE
    );


-- ============================================================
-- 2. PERMISSIONS
-- ============================================================

INSERT INTO permission_master (
    permission_code,
    permission_name,
    description,
    is_active
)
VALUES
    ('VIEW', 'View', 'View records and screens.', TRUE),
    ('CREATE', 'Create', 'Create new records.', TRUE),
    ('EDIT', 'Edit', 'Modify existing records.', TRUE),
    ('DELETE', 'Delete', 'Delete or deactivate records where permitted.', TRUE),
    ('SUBMIT', 'Submit', 'Submit forms and appraisal stages.', TRUE),
    ('APPROVE', 'Approve', 'Approve or reject assigned review items.', TRUE),
    ('LAUNCH', 'Launch', 'Launch a performance cycle.', TRUE),
    ('EXTEND', 'Extend', 'Extend cycle deadlines.', TRUE),
    ('RELEASE', 'Release', 'Release appraisal results to employees.', TRUE),
    ('CLOSE', 'Close', 'Close a performance cycle.', TRUE),
    ('REOPEN', 'Reopen', 'Reopen an eligible appraisal stage.', TRUE),
    ('IMPORT', 'Import', 'Import data from external files.', TRUE),
    ('EXPORT', 'Export', 'Export reports and records.', TRUE);


-- ============================================================
-- 3. RESOURCES
-- ============================================================

INSERT INTO resource_master (
    resource_code,
    resource_name,
    description,
    route_path,
    is_active
)
VALUES
    (
        'KPI_LIBRARY',
        'KPI Library',
        'Manage KPI categories and KPI definitions.',
        '/kpi-library',
        TRUE
    ),
    (
        'DESIGNATION_MAPPING',
        'Designation Mapping',
        'Manage KPI category and KPI mappings for designations.',
        '/designation-mapping',
        TRUE
    ),
    (
        'CYCLES',
        'Performance Cycles',
        'Manage performance cycle lifecycle.',
        '/performance-cycles',
        TRUE
    ),
    (
        'CYCLE_FORM',
        'Cycle Form',
        'Create and edit performance cycle details.',
        '/performance-cycles/form',
        TRUE
    ),
    (
        'REVIEWER_ASSIGNMENT',
        'Reviewer Assignment',
        'Manage reviewer assignments and overrides.',
        '/reviewer-assignment',
        TRUE
    ),
    (
        'CYCLE_PROGRESS',
        'Cycle Progress',
        'Monitor and manage performance cycle progress.',
        '/cycle-progress',
        TRUE
    ),
    (
        'REPORTS',
        'Reports',
        'View and export performance reports.',
        '/reports',
        TRUE
    ),
    (
        'AUDIT_LOG',
        'Audit Log',
        'View system audit history.',
        '/audit-log',
        TRUE
    ),
    (
        'ACCESS_CONTROL',
        'Access Control',
        'Manage roles, resources and permissions.',
        '/access-control',
        TRUE
    ),
    (
        'MY_APPRAISAL',
        'My Appraisal',
        'Access personal appraisal information.',
        '/my-appraisal',
        TRUE
    ),
    (
        'MY_REVIEWS',
        'My Reviews',
        'Access reviews assigned to the logged-in employee.',
        '/my-reviews',
        TRUE
    ),
    (
        'REVIEW_FORM',
        'Review Form',
        'Complete self-review and assigned reviewer forms.',
        '/review-form',
        TRUE
    );


-- ============================================================
-- 4. ROLE-RESOURCE-PERMISSION MAPPINGS
--
-- Total expected mappings:
--   HR_ADMIN = 31
--   EMPLOYEE = 9
--   TOTAL    = 40
--
-- Mapping is resolved using role_code, resource_code
-- and permission_code. No hardcoded database IDs.
-- ============================================================

INSERT INTO role_resource_permission (
    role_id,
    resource_id,
    permission_id,
    is_active
)
SELECT
    rm.role_id,
    res.resource_id,
    pm.permission_id,
    TRUE
FROM (
         SELECT 'HR_ADMIN' AS role_code, 'KPI_LIBRARY' AS resource_code, 'VIEW' AS permission_code
         UNION ALL SELECT 'HR_ADMIN', 'KPI_LIBRARY', 'CREATE'
         UNION ALL SELECT 'HR_ADMIN', 'KPI_LIBRARY', 'EDIT'
         UNION ALL SELECT 'HR_ADMIN', 'KPI_LIBRARY', 'DELETE'

         UNION ALL SELECT 'HR_ADMIN', 'DESIGNATION_MAPPING', 'VIEW'
         UNION ALL SELECT 'HR_ADMIN', 'DESIGNATION_MAPPING', 'EDIT'

         UNION ALL SELECT 'HR_ADMIN', 'CYCLES', 'VIEW'
         UNION ALL SELECT 'HR_ADMIN', 'CYCLES', 'CREATE'
         UNION ALL SELECT 'HR_ADMIN', 'CYCLES', 'EDIT'
         UNION ALL SELECT 'HR_ADMIN', 'CYCLES', 'DELETE'
         UNION ALL SELECT 'HR_ADMIN', 'CYCLES', 'LAUNCH'
         UNION ALL SELECT 'HR_ADMIN', 'CYCLES', 'RELEASE'
         UNION ALL SELECT 'HR_ADMIN', 'CYCLES', 'CLOSE'

         UNION ALL SELECT 'HR_ADMIN', 'CYCLE_FORM', 'VIEW'
         UNION ALL SELECT 'HR_ADMIN', 'CYCLE_FORM', 'CREATE'
         UNION ALL SELECT 'HR_ADMIN', 'CYCLE_FORM', 'EDIT'

         UNION ALL SELECT 'HR_ADMIN', 'REVIEWER_ASSIGNMENT', 'VIEW'
         UNION ALL SELECT 'HR_ADMIN', 'REVIEWER_ASSIGNMENT', 'EDIT'
         UNION ALL SELECT 'HR_ADMIN', 'REVIEWER_ASSIGNMENT', 'IMPORT'
         UNION ALL SELECT 'HR_ADMIN', 'REVIEWER_ASSIGNMENT', 'EXPORT'

         UNION ALL SELECT 'HR_ADMIN', 'CYCLE_PROGRESS', 'VIEW'
         UNION ALL SELECT 'HR_ADMIN', 'CYCLE_PROGRESS', 'EXTEND'
         UNION ALL SELECT 'HR_ADMIN', 'CYCLE_PROGRESS', 'REOPEN'

         UNION ALL SELECT 'HR_ADMIN', 'REVIEW_FORM', 'VIEW'

         UNION ALL SELECT 'HR_ADMIN', 'REPORTS', 'VIEW'
         UNION ALL SELECT 'HR_ADMIN', 'REPORTS', 'EXPORT'

         UNION ALL SELECT 'HR_ADMIN', 'AUDIT_LOG', 'VIEW'

         UNION ALL SELECT 'HR_ADMIN', 'ACCESS_CONTROL', 'VIEW'
         UNION ALL SELECT 'HR_ADMIN', 'ACCESS_CONTROL', 'CREATE'
         UNION ALL SELECT 'HR_ADMIN', 'ACCESS_CONTROL', 'EDIT'
         UNION ALL SELECT 'HR_ADMIN', 'ACCESS_CONTROL', 'DELETE'

         UNION ALL SELECT 'EMPLOYEE', 'MY_APPRAISAL', 'VIEW'
         UNION ALL SELECT 'EMPLOYEE', 'MY_APPRAISAL', 'CREATE'
         UNION ALL SELECT 'EMPLOYEE', 'MY_APPRAISAL', 'EDIT'
         UNION ALL SELECT 'EMPLOYEE', 'MY_APPRAISAL', 'SUBMIT'

         UNION ALL SELECT 'EMPLOYEE', 'MY_REVIEWS', 'VIEW'
         UNION ALL SELECT 'EMPLOYEE', 'MY_REVIEWS', 'APPROVE'

         UNION ALL SELECT 'EMPLOYEE', 'REVIEW_FORM', 'VIEW'
         UNION ALL SELECT 'EMPLOYEE', 'REVIEW_FORM', 'EDIT'
         UNION ALL SELECT 'EMPLOYEE', 'REVIEW_FORM', 'SUBMIT'
     ) AS mapping
         JOIN role_master rm
              ON rm.role_code = mapping.role_code
         JOIN resource_master res
              ON res.resource_code = mapping.resource_code
         JOIN permission_master pm
              ON pm.permission_code = mapping.permission_code;


-- ============================================================
-- END OF V7
-- ============================================================
