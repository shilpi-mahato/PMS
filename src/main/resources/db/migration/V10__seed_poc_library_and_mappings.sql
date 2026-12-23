-- Seed library and example mappings from the POC requirements.
INSERT INTO department (department_code, department_name) VALUES
                                                              ('TECH', 'Technical'), ('SALES', 'Sales');

INSERT INTO designation (designation_code, designation_name, department_id)
SELECT x.code, x.name, d.department_id
FROM (SELECT 'SOFTWARE_ENGINEER' AS code, 'Software Engineer' AS name
      UNION ALL SELECT 'TECH_LEAD', 'Tech Lead'
      UNION ALL SELECT 'REPORTING_MANAGER', 'Reporting Manager'
      UNION ALL SELECT 'DIRECTOR', 'Director') x
         JOIN department d ON d.department_code = 'TECH';

INSERT INTO kpi_category (department_id, category_code, category_name)
SELECT d.department_id, x.code, x.name
FROM (SELECT 'TECH' AS dept, 'DELIVERY' AS code, 'Delivery' AS name
      UNION ALL SELECT 'TECH', 'QUALITY', 'Quality'
      UNION ALL SELECT 'TECH', 'LEARNING', 'Learning'
      UNION ALL SELECT 'TECH', 'TEAM_MGMT', 'Team management'
      UNION ALL SELECT 'HR', 'HIRING', 'Hiring'
      UNION ALL SELECT 'HR', 'ENGAGEMENT', 'Engagement'
      UNION ALL SELECT 'SALES', 'REVENUE', 'Revenue') x
         JOIN department d ON d.department_code = x.dept;

-- "All / Behaviour" becomes one Behaviour category per department.
INSERT INTO kpi_category (department_id, category_code, category_name)
SELECT department_id, 'BEHAVIOUR', 'Behaviour' FROM department;

INSERT INTO kpi (category_id, kpi_code, kpi_name, description)
SELECT c.category_id, x.code, x.name, x.how
FROM (SELECT 'TECH' AS dept, 'DELIVERY' AS cat, 'ON_TIME_COMPLETION' AS code,
             'On-time task completion' AS name, 'Tasks closed by due date / tasks assigned' AS how
      UNION ALL SELECT 'TECH', 'QUALITY', 'DEFECTS_AFTER_RELEASE', 'Defects found after release',
                       'Bugs raised by QA or client per release'
      UNION ALL SELECT 'TECH', 'LEARNING', 'CERTIFICATIONS', 'Certifications or trainings',
                       'Number completed in the cycle'
      UNION ALL SELECT 'TECH', 'TEAM_MGMT', 'TEAM_MENTORING', 'Team mentoring and delivery',
                       'Director or manager judgement on the rating scale'
      UNION ALL SELECT 'HR', 'HIRING', 'TIME_TO_FILL_POSITION', 'Time to fill a position',
                       'Days from request to joining'
      UNION ALL SELECT 'HR', 'ENGAGEMENT', 'QUERY_TURNAROUND', 'Employee query turnaround',
                       'Average days to close a query'
      UNION ALL SELECT 'SALES', 'REVENUE', 'TARGET_ACHIEVEMENT', 'Target achievement',
                       'Closed revenue / target') x
         JOIN department d ON d.department_code = x.dept
         JOIN kpi_category c ON c.department_id = d.department_id AND c.category_code = x.cat;

INSERT INTO kpi (category_id, kpi_code, kpi_name, description)
SELECT category_id, 'TEAMWORK', 'Teamwork and communication', 'Manager judgement on the rating scale'
FROM kpi_category WHERE category_code = 'BEHAVIOUR';

INSERT INTO designation_category (designation_id, department_id, category_id, weightage)
SELECT g.designation_id, g.department_id, c.category_id, x.weightage
FROM (SELECT 'SOFTWARE_ENGINEER' AS des, 'DELIVERY' AS cat, 50 AS weightage
      UNION ALL SELECT 'SOFTWARE_ENGINEER', 'QUALITY', 30
      UNION ALL SELECT 'SOFTWARE_ENGINEER', 'LEARNING', 10
      UNION ALL SELECT 'SOFTWARE_ENGINEER', 'BEHAVIOUR', 10
      UNION ALL SELECT 'TECH_LEAD', 'DELIVERY', 40
      UNION ALL SELECT 'TECH_LEAD', 'QUALITY', 20
      UNION ALL SELECT 'TECH_LEAD', 'TEAM_MGMT', 30
      UNION ALL SELECT 'TECH_LEAD', 'BEHAVIOUR', 10) x
         JOIN designation g ON g.designation_code = x.des
         JOIN kpi_category c ON c.department_id = g.department_id AND c.category_code = x.cat;

INSERT INTO designation_kpi (designation_category_id, category_id, kpi_id)
SELECT dc.designation_category_id, dc.category_id, k.kpi_id
FROM designation_category dc
         JOIN designation g ON g.designation_id = dc.designation_id
         JOIN kpi k ON k.category_id = dc.category_id
WHERE g.designation_code IN ('SOFTWARE_ENGINEER', 'TECH_LEAD');
