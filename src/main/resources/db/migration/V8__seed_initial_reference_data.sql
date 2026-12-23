
-- ============================================================
-- V8: SEED INITIAL REFERENCE DATA
--
-- Seeds:
--   4 departments
--   13 designations
--   16 KPI categories
--   64 KPIs
--   52 designation-category mappings
--   208 designation-KPI mappings
--
-- No employee or user accounts are created here.
-- IDs are resolved through business codes, never hardcoded.
--
-- Database requirements:
--   MySQL 8.0.16+
--   InnoDB
-- ============================================================


-- ============================================================
-- 1. DEPARTMENTS
-- ============================================================

INSERT INTO department (
    department_code,
    department_name,
    description
)
VALUES
    ('ENG', 'Engineering', 'Software engineering and technical delivery.'),
    ('HR', 'Human Resources', 'People management and human resources operations.'),
    ('FIN', 'Finance', 'Financial management, accounting and reporting.'),
    ('OPS', 'Operations', 'Business operations and service delivery.');


-- ============================================================
-- 2. DESIGNATIONS
-- ============================================================

INSERT INTO designation (
    designation_code,
    designation_name,
    description,
    department_id
)
SELECT
    x.designation_code,
    x.designation_name,
    x.description,
    d.department_id
FROM (
         SELECT
             'ENG' AS department_code,
             'SOFTWARE_DEVELOPER' AS designation_code,
             'Software Developer' AS designation_name,
             'Responsible for software development and implementation.' AS description

         UNION ALL SELECT 'ENG', 'QA_ENGINEER', 'QA Engineer',
                          'Responsible for software testing and quality assurance.'

         UNION ALL SELECT 'ENG', 'TECHNICAL_LEAD', 'Technical Lead',
                          'Responsible for technical direction and team guidance.'

         UNION ALL SELECT 'ENG', 'ENGINEERING_MANAGER', 'Engineering Manager',
                          'Responsible for engineering team and delivery management.'

         UNION ALL SELECT 'HR', 'HR_EXECUTIVE', 'HR Executive',
                          'Responsible for day-to-day human resources activities.'

         UNION ALL SELECT 'HR', 'HR_MANAGER', 'HR Manager',
                          'Responsible for human resources strategy and management.'

         UNION ALL SELECT 'HR', 'TALENT_ACQUISITION_SPECIALIST',
                          'Talent Acquisition Specialist',
                          'Responsible for recruitment and talent acquisition.'

         UNION ALL SELECT 'FIN', 'ACCOUNTANT', 'Accountant',
                          'Responsible for accounting and financial records.'

         UNION ALL SELECT 'FIN', 'FINANCIAL_ANALYST', 'Financial Analyst',
                          'Responsible for financial analysis and reporting.'

         UNION ALL SELECT 'FIN', 'FINANCE_MANAGER', 'Finance Manager',
                          'Responsible for finance operations and financial oversight.'

         UNION ALL SELECT 'OPS', 'OPERATIONS_EXECUTIVE', 'Operations Executive',
                          'Responsible for day-to-day operational activities.'

         UNION ALL SELECT 'OPS', 'OPERATIONS_ANALYST', 'Operations Analyst',
                          'Responsible for operational analysis and process improvement.'

         UNION ALL SELECT 'OPS', 'OPERATIONS_MANAGER', 'Operations Manager',
                          'Responsible for operational performance and team management.'
     ) AS x
         JOIN department d
              ON d.department_code = x.department_code;


-- ============================================================
-- 3. KPI CATEGORIES
-- ============================================================

INSERT INTO kpi_category (
    department_id,
    category_code,
    category_name,
    description
)
SELECT
    d.department_id,
    x.category_code,
    x.category_name,
    x.description
FROM (
         SELECT
             'ENG' AS department_code,
             'TECHNICAL_DELIVERY' AS category_code,
             'Technical Delivery' AS category_name,
             'Measures delivery of assigned technical work.' AS description

         UNION ALL SELECT 'ENG', 'CODE_QUALITY', 'Code Quality',
                          'Measures software quality and engineering standards.'

         UNION ALL SELECT 'ENG', 'PROBLEM_SOLVING', 'Problem Solving',
                          'Measures technical investigation and solution effectiveness.'

         UNION ALL SELECT 'ENG', 'COLLABORATION', 'Collaboration',
                          'Measures teamwork and communication.'

         UNION ALL SELECT 'HR', 'RECRUITMENT_EFFECTIVENESS',
                          'Recruitment Effectiveness',
                          'Measures recruitment outcomes and candidate experience.'

         UNION ALL SELECT 'HR', 'EMPLOYEE_ENGAGEMENT', 'Employee Engagement',
                          'Measures employee engagement and feedback activities.'

         UNION ALL SELECT 'HR', 'HR_OPERATIONS', 'HR Operations',
                          'Measures efficiency and accuracy of HR processes.'

         UNION ALL SELECT 'HR', 'COMPLIANCE', 'Compliance',
                          'Measures HR policy and statutory compliance.'

         UNION ALL SELECT 'FIN', 'FINANCIAL_ACCURACY', 'Financial Accuracy',
                          'Measures accuracy and integrity of financial records.'

         UNION ALL SELECT 'FIN', 'REPORTING_ANALYSIS', 'Reporting & Analysis',
                          'Measures financial reporting and analytical quality.'

         UNION ALL SELECT 'FIN', 'PROCESS_EFFICIENCY', 'Process Efficiency',
                          'Measures efficiency of finance processes.'

         UNION ALL SELECT 'FIN', 'COMPLIANCE', 'Compliance',
                          'Measures financial and regulatory compliance.'

         UNION ALL SELECT 'OPS', 'OPERATIONAL_EFFICIENCY',
                          'Operational Efficiency',
                          'Measures operational effectiveness and resource utilisation.'

         UNION ALL SELECT 'OPS', 'PROCESS_QUALITY', 'Process Quality',
                          'Measures operational process accuracy and consistency.'

         UNION ALL SELECT 'OPS', 'PRODUCTIVITY', 'Productivity',
                          'Measures work output and workload management.'

         UNION ALL SELECT 'OPS', 'CUSTOMER_SERVICE', 'Customer Service',
                          'Measures customer experience and service quality.'
     ) AS x
         JOIN department d
              ON d.department_code = x.department_code;


-- ============================================================
-- 4. KPIs
-- ============================================================

INSERT INTO kpi (
    category_id,
    kpi_code,
    kpi_name,
    description
)
SELECT
    kc.category_id,
    x.kpi_code,
    x.kpi_name,
    x.description
FROM (
         -- --------------------------------------------------------
         -- ENGINEERING: TECHNICAL DELIVERY
         -- --------------------------------------------------------

         SELECT
             'ENG' AS department_code,
             'TECHNICAL_DELIVERY' AS category_code,
             'FEATURE_DELIVERY' AS kpi_code,
             'Feature Delivery' AS kpi_name,
             'Completion of assigned features against agreed requirements.' AS description

         UNION ALL SELECT 'ENG', 'TECHNICAL_DELIVERY', 'DELIVERY_TIMELINESS',
                          'Delivery Timeliness',
                          'Completion of work within agreed timelines.'

         UNION ALL SELECT 'ENG', 'TECHNICAL_DELIVERY', 'REQUIREMENT_FULFILMENT',
                          'Requirement Fulfilment',
                          'Completeness of delivered work against requirements.'

         UNION ALL SELECT 'ENG', 'TECHNICAL_DELIVERY', 'SPRINT_COMMITMENT_ACHIEVEMENT',
                          'Sprint Commitment Achievement',
                          'Completion of committed sprint work.'


         -- --------------------------------------------------------
         -- ENGINEERING: CODE QUALITY
         -- --------------------------------------------------------

         UNION ALL SELECT 'ENG', 'CODE_QUALITY', 'CODE_REVIEW_QUALITY',
                          'Code Review Quality',
                          'Quality and usefulness of submitted code reviews.'

         UNION ALL SELECT 'ENG', 'CODE_QUALITY', 'DEFECT_RATE',
                          'Defect Rate',
                          'Defects identified in delivered code.'

         UNION ALL SELECT 'ENG', 'CODE_QUALITY', 'CODING_STANDARDS_COMPLIANCE',
                          'Coding Standards Compliance',
                          'Adherence to agreed coding conventions.'

         UNION ALL SELECT 'ENG', 'CODE_QUALITY', 'TECHNICAL_DOCUMENTATION',
                          'Technical Documentation',
                          'Accuracy and completeness of technical documentation.'


         -- --------------------------------------------------------
         -- ENGINEERING: PROBLEM SOLVING
         -- --------------------------------------------------------

         UNION ALL SELECT 'ENG', 'PROBLEM_SOLVING', 'ROOT_CAUSE_ANALYSIS',
                          'Root Cause Analysis',
                          'Ability to identify underlying causes of issues.'

         UNION ALL SELECT 'ENG', 'PROBLEM_SOLVING', 'ISSUE_RESOLUTION_EFFECTIVENESS',
                          'Issue Resolution Effectiveness',
                          'Effectiveness of solutions provided.'

         UNION ALL SELECT 'ENG', 'PROBLEM_SOLVING', 'TROUBLESHOOTING_EFFICIENCY',
                          'Troubleshooting Efficiency',
                          'Ability to investigate and resolve technical issues.'

         UNION ALL SELECT 'ENG', 'PROBLEM_SOLVING', 'TECHNICAL_DECISION_MAKING',
                          'Technical Decision Making',
                          'Quality of technical decisions based on evidence.'


         -- --------------------------------------------------------
         -- ENGINEERING: COLLABORATION
         -- --------------------------------------------------------

         UNION ALL SELECT 'ENG', 'COLLABORATION', 'TEAM_COLLABORATION',
                          'Team Collaboration',
                          'Contribution to shared team objectives.'

         UNION ALL SELECT 'ENG', 'COLLABORATION', 'KNOWLEDGE_SHARING',
                          'Knowledge Sharing',
                          'Sharing useful technical knowledge with colleagues.'

         UNION ALL SELECT 'ENG', 'COLLABORATION', 'CROSS_TEAM_COORDINATION',
                          'Cross-team Coordination',
                          'Coordination with dependent teams.'

         UNION ALL SELECT 'ENG', 'COLLABORATION', 'COMMUNICATION_EFFECTIVENESS',
                          'Communication Effectiveness',
                          'Clarity and timeliness of work-related communication.'


         -- --------------------------------------------------------
         -- HR: RECRUITMENT EFFECTIVENESS
         -- --------------------------------------------------------

         UNION ALL SELECT 'HR', 'RECRUITMENT_EFFECTIVENESS', 'TIME_TO_FILL',
                          'Time to Fill',
                          'Time taken to fill approved vacancies.'

         UNION ALL SELECT 'HR', 'RECRUITMENT_EFFECTIVENESS', 'HIRING_QUALITY',
                          'Hiring Quality',
                          'Suitability and performance of new hires.'

         UNION ALL SELECT 'HR', 'RECRUITMENT_EFFECTIVENESS', 'RECRUITMENT_TARGET_ACHIEVEMENT',
                          'Recruitment Target Achievement',
                          'Achievement of agreed recruitment targets.'

         UNION ALL SELECT 'HR', 'RECRUITMENT_EFFECTIVENESS', 'CANDIDATE_EXPERIENCE',
                          'Candidate Experience',
                          'Quality of communication and candidate experience.'


         -- --------------------------------------------------------
         -- HR: EMPLOYEE ENGAGEMENT
         -- --------------------------------------------------------

         UNION ALL SELECT 'HR', 'EMPLOYEE_ENGAGEMENT', 'EMPLOYEE_GRIEVANCE_RESOLUTION',
                          'Employee Grievance Resolution',
                          'Timely and effective grievance resolution.'

         UNION ALL SELECT 'HR', 'EMPLOYEE_ENGAGEMENT', 'ENGAGEMENT_EFFECTIVENESS',
                          'Engagement Initiative Effectiveness',
                          'Outcomes of employee engagement initiatives.'

         UNION ALL SELECT 'HR', 'EMPLOYEE_ENGAGEMENT', 'EMPLOYEE_FEEDBACK_MANAGEMENT',
                          'Employee Feedback Management',
                          'Collection and follow-up of employee feedback.'

         UNION ALL SELECT 'HR', 'EMPLOYEE_ENGAGEMENT', 'EMPLOYEE_RETENTION_SUPPORT',
                          'Employee Retention Support',
                          'Contribution to employee retention initiatives.'


         -- --------------------------------------------------------
         -- HR: HR OPERATIONS
         -- --------------------------------------------------------

         UNION ALL SELECT 'HR', 'HR_OPERATIONS', 'HR_REQUEST_RESOLUTION',
                          'HR Request Resolution',
                          'Timely resolution of employee HR requests.'

         UNION ALL SELECT 'HR', 'HR_OPERATIONS', 'EMPLOYEE_RECORDS_ACCURACY',
                          'Employee Records Accuracy',
                          'Accuracy and completeness of employee records.'

         UNION ALL SELECT 'HR', 'HR_OPERATIONS', 'ONBOARDING_EFFECTIVENESS',
                          'Onboarding Effectiveness',
                          'Completion and quality of onboarding processes.'

         UNION ALL SELECT 'HR', 'HR_OPERATIONS', 'HR_PROCESS_TIMELINESS',
                          'HR Process Timeliness',
                          'Timely completion of recurring HR activities.'


         -- --------------------------------------------------------
         -- HR: COMPLIANCE
         -- --------------------------------------------------------

         UNION ALL SELECT 'HR', 'COMPLIANCE', 'POLICY_COMPLIANCE',
                          'Policy Compliance',
                          'Adherence to organisational HR policies.'

         UNION ALL SELECT 'HR', 'COMPLIANCE', 'STATUTORY_COMPLIANCE',
                          'Statutory Compliance',
                          'Completion of applicable statutory obligations.'

         UNION ALL SELECT 'HR', 'COMPLIANCE', 'HR_DOCUMENTATION_COMPLIANCE',
                          'HR Documentation Compliance',
                          'Accuracy and availability of required documentation.'

         UNION ALL SELECT 'HR', 'COMPLIANCE', 'AUDIT_READINESS',
                          'Audit Readiness',
                          'Preparedness and responsiveness during HR audits.'


         -- --------------------------------------------------------
         -- FINANCE: FINANCIAL ACCURACY
         -- --------------------------------------------------------

         UNION ALL SELECT 'FIN', 'FINANCIAL_ACCURACY', 'TRANSACTION_ACCURACY',
                          'Transaction Accuracy',
                          'Accuracy of recorded financial transactions.'

         UNION ALL SELECT 'FIN', 'FINANCIAL_ACCURACY', 'RECONCILIATION_ACCURACY',
                          'Reconciliation Accuracy',
                          'Accuracy of account and balance reconciliations.'

         UNION ALL SELECT 'FIN', 'FINANCIAL_ACCURACY', 'INVOICE_PROCESSING_ACCURACY',
                          'Invoice Processing Accuracy',
                          'Correctness of invoice processing.'

         UNION ALL SELECT 'FIN', 'FINANCIAL_ACCURACY', 'FINANCIAL_DATA_INTEGRITY',
                          'Financial Data Integrity',
                          'Consistency and reliability of financial records.'


         -- --------------------------------------------------------
         -- FINANCE: REPORTING & ANALYSIS
         -- --------------------------------------------------------

         UNION ALL SELECT 'FIN', 'REPORTING_ANALYSIS', 'REPORTING_TIMELINESS',
                          'Reporting Timeliness',
                          'Submission of financial reports within deadlines.'

         UNION ALL SELECT 'FIN', 'REPORTING_ANALYSIS', 'REPORTING_ACCURACY',
                          'Reporting Accuracy',
                          'Accuracy and completeness of financial reports.'

         UNION ALL SELECT 'FIN', 'REPORTING_ANALYSIS', 'FINANCIAL_ANALYSIS_QUALITY',
                          'Financial Analysis Quality',
                          'Usefulness of financial insights and analysis.'

         UNION ALL SELECT 'FIN', 'REPORTING_ANALYSIS', 'BUDGET_VARIANCE_ANALYSIS',
                          'Budget Variance Analysis',
                          'Identification and explanation of budget variances.'


         -- --------------------------------------------------------
         -- FINANCE: PROCESS EFFICIENCY
         -- --------------------------------------------------------

         UNION ALL SELECT 'FIN', 'PROCESS_EFFICIENCY', 'PAYMENT_PROCESSING_TIMELINESS',
                          'Payment Processing Timeliness',
                          'Processing payments within agreed timelines.'

         UNION ALL SELECT 'FIN', 'PROCESS_EFFICIENCY', 'MONTH_END_CLOSING_EFFICIENCY',
                          'Month-end Closing Efficiency',
                          'Completion of month-end closing activities.'

         UNION ALL SELECT 'FIN', 'PROCESS_EFFICIENCY', 'PROCESS_IMPROVEMENT',
                          'Process Improvement',
                          'Improvements to financial workflows.'

         UNION ALL SELECT 'FIN', 'PROCESS_EFFICIENCY', 'FINANCIAL_REQUEST_RESOLUTION',
                          'Financial Request Resolution',
                          'Timely handling of finance-related requests.'


         -- --------------------------------------------------------
         -- FINANCE: COMPLIANCE
         -- --------------------------------------------------------

         UNION ALL SELECT 'FIN', 'COMPLIANCE', 'TAX_COMPLIANCE',
                          'Tax Compliance',
                          'Accuracy and timeliness of applicable tax obligations.'

         UNION ALL SELECT 'FIN', 'COMPLIANCE', 'FINANCIAL_POLICY_COMPLIANCE',
                          'Financial Policy Compliance',
                          'Adherence to internal financial policies.'

         UNION ALL SELECT 'FIN', 'COMPLIANCE', 'AUDIT_DOCUMENTATION_QUALITY',
                          'Audit Documentation Quality',
                          'Completeness and accuracy of audit evidence.'

         UNION ALL SELECT 'FIN', 'COMPLIANCE', 'REGULATORY_REPORTING',
                          'Regulatory Reporting Compliance',
                          'Timely and accurate regulatory submissions.'


         -- --------------------------------------------------------
         -- OPERATIONS: OPERATIONAL EFFICIENCY
         -- --------------------------------------------------------

         UNION ALL SELECT 'OPS', 'OPERATIONAL_EFFICIENCY', 'TASK_COMPLETION_TIMELINESS',
                          'Task Completion Timeliness',
                          'Completion of assigned operational tasks on time.'

         UNION ALL SELECT 'OPS', 'OPERATIONAL_EFFICIENCY', 'RESOURCE_UTILISATION',
                          'Resource Utilisation',
                          'Effective use of available resources.'

         UNION ALL SELECT 'OPS', 'OPERATIONAL_EFFICIENCY', 'OPERATIONAL_TARGET_ACHIEVEMENT',
                          'Operational Target Achievement',
                          'Achievement of agreed operational targets.'

         UNION ALL SELECT 'OPS', 'OPERATIONAL_EFFICIENCY', 'WORKFLOW_EFFICIENCY',
                          'Workflow Efficiency',
                          'Effectiveness of day-to-day workflows.'


         -- --------------------------------------------------------
         -- OPERATIONS: PROCESS QUALITY
         -- --------------------------------------------------------

         UNION ALL SELECT 'OPS', 'PROCESS_QUALITY', 'PROCESS_ACCURACY',
                          'Process Accuracy',
                          'Accuracy of completed operational processes.'

         UNION ALL SELECT 'OPS', 'PROCESS_QUALITY', 'SOP_COMPLIANCE',
                          'Standard Operating Procedure Compliance',
                          'Adherence to documented procedures.'

         UNION ALL SELECT 'OPS', 'PROCESS_QUALITY', 'ERROR_REDUCTION',
                          'Error Reduction',
                          'Reduction of avoidable operational errors.'

         UNION ALL SELECT 'OPS', 'PROCESS_QUALITY', 'PROCESS_IMPROVEMENT',
                          'Process Improvement',
                          'Contribution to improving operational processes.'


         -- --------------------------------------------------------
         -- OPERATIONS: PRODUCTIVITY
         -- --------------------------------------------------------

         UNION ALL SELECT 'OPS', 'PRODUCTIVITY', 'WORK_OUTPUT_ACHIEVEMENT',
                          'Work Output Achievement',
                          'Completion of agreed work output.'

         UNION ALL SELECT 'OPS', 'PRODUCTIVITY', 'WORKLOAD_MANAGEMENT',
                          'Workload Management',
                          'Effective management of assigned workload.'

         UNION ALL SELECT 'OPS', 'PRODUCTIVITY', 'TASK_PRIORITISATION',
                          'Task Prioritisation',
                          'Ability to prioritise work appropriately.'

         UNION ALL SELECT 'OPS', 'PRODUCTIVITY', 'PRODUCTIVITY_CONSISTENCY',
                          'Productivity Consistency',
                          'Consistency in delivering expected outputs.'


         -- --------------------------------------------------------
         -- OPERATIONS: CUSTOMER SERVICE
         -- --------------------------------------------------------

         UNION ALL SELECT 'OPS', 'CUSTOMER_SERVICE', 'CUSTOMER_QUERY_RESOLUTION',
                          'Customer Query Resolution',
                          'Effectiveness of resolving customer queries.'

         UNION ALL SELECT 'OPS', 'CUSTOMER_SERVICE', 'RESPONSE_TIMELINESS',
                          'Response Timeliness',
                          'Timeliness of responses to customer requests.'

         UNION ALL SELECT 'OPS', 'CUSTOMER_SERVICE', 'CUSTOMER_SATISFACTION',
                          'Customer Satisfaction',
                          'Feedback and satisfaction outcomes.'

         UNION ALL SELECT 'OPS', 'CUSTOMER_SERVICE', 'SERVICE_QUALITY',
                          'Service Quality',
                          'Quality and consistency of customer service.'

     ) AS x
         JOIN department d
              ON d.department_code = x.department_code
         JOIN kpi_category kc
              ON kc.department_id = d.department_id
                  AND kc.category_code = x.category_code;


-- ============================================================
-- 5. DESIGNATION-CATEGORY MAPPINGS
--
-- Weightages are stored here.
-- Each designation's category weightages must total 100%.
-- ============================================================

INSERT INTO designation_category (
    designation_id,
    department_id,
    category_id,
    weightage
)
SELECT
    des.designation_id,
    des.department_id,
    kc.category_id,
    x.weightage
FROM (
         -- ENGINEERING

         SELECT
             'SOFTWARE_DEVELOPER' AS designation_code,
             'TECHNICAL_DELIVERY' AS category_code,
             35.00 AS weightage

         UNION ALL SELECT 'SOFTWARE_DEVELOPER', 'CODE_QUALITY', 30.00
         UNION ALL SELECT 'SOFTWARE_DEVELOPER', 'PROBLEM_SOLVING', 20.00
         UNION ALL SELECT 'SOFTWARE_DEVELOPER', 'COLLABORATION', 15.00

         UNION ALL SELECT 'QA_ENGINEER', 'TECHNICAL_DELIVERY', 25.00
         UNION ALL SELECT 'QA_ENGINEER', 'CODE_QUALITY', 35.00
         UNION ALL SELECT 'QA_ENGINEER', 'PROBLEM_SOLVING', 25.00
         UNION ALL SELECT 'QA_ENGINEER', 'COLLABORATION', 15.00

         UNION ALL SELECT 'TECHNICAL_LEAD', 'TECHNICAL_DELIVERY', 30.00
         UNION ALL SELECT 'TECHNICAL_LEAD', 'CODE_QUALITY', 20.00
         UNION ALL SELECT 'TECHNICAL_LEAD', 'PROBLEM_SOLVING', 25.00
         UNION ALL SELECT 'TECHNICAL_LEAD', 'COLLABORATION', 25.00

         UNION ALL SELECT 'ENGINEERING_MANAGER', 'TECHNICAL_DELIVERY', 30.00
         UNION ALL SELECT 'ENGINEERING_MANAGER', 'CODE_QUALITY', 15.00
         UNION ALL SELECT 'ENGINEERING_MANAGER', 'PROBLEM_SOLVING', 20.00
         UNION ALL SELECT 'ENGINEERING_MANAGER', 'COLLABORATION', 35.00


         -- HUMAN RESOURCES

         UNION ALL SELECT 'HR_EXECUTIVE', 'RECRUITMENT_EFFECTIVENESS', 20.00
         UNION ALL SELECT 'HR_EXECUTIVE', 'EMPLOYEE_ENGAGEMENT', 20.00
         UNION ALL SELECT 'HR_EXECUTIVE', 'HR_OPERATIONS', 35.00
         UNION ALL SELECT 'HR_EXECUTIVE', 'COMPLIANCE', 25.00

         UNION ALL SELECT 'HR_MANAGER', 'RECRUITMENT_EFFECTIVENESS', 25.00
         UNION ALL SELECT 'HR_MANAGER', 'EMPLOYEE_ENGAGEMENT', 30.00
         UNION ALL SELECT 'HR_MANAGER', 'HR_OPERATIONS', 20.00
         UNION ALL SELECT 'HR_MANAGER', 'COMPLIANCE', 25.00

         UNION ALL SELECT 'TALENT_ACQUISITION_SPECIALIST',
                          'RECRUITMENT_EFFECTIVENESS', 60.00
         UNION ALL SELECT 'TALENT_ACQUISITION_SPECIALIST',
                          'EMPLOYEE_ENGAGEMENT', 10.00
         UNION ALL SELECT 'TALENT_ACQUISITION_SPECIALIST',
                          'HR_OPERATIONS', 20.00
         UNION ALL SELECT 'TALENT_ACQUISITION_SPECIALIST',
                          'COMPLIANCE', 10.00


         -- FINANCE

         UNION ALL SELECT 'ACCOUNTANT', 'FINANCIAL_ACCURACY', 40.00
         UNION ALL SELECT 'ACCOUNTANT', 'REPORTING_ANALYSIS', 20.00
         UNION ALL SELECT 'ACCOUNTANT', 'PROCESS_EFFICIENCY', 20.00
         UNION ALL SELECT 'ACCOUNTANT', 'COMPLIANCE', 20.00

         UNION ALL SELECT 'FINANCIAL_ANALYST', 'FINANCIAL_ACCURACY', 25.00
         UNION ALL SELECT 'FINANCIAL_ANALYST', 'REPORTING_ANALYSIS', 40.00
         UNION ALL SELECT 'FINANCIAL_ANALYST', 'PROCESS_EFFICIENCY', 15.00
         UNION ALL SELECT 'FINANCIAL_ANALYST', 'COMPLIANCE', 20.00

         UNION ALL SELECT 'FINANCE_MANAGER', 'FINANCIAL_ACCURACY', 25.00
         UNION ALL SELECT 'FINANCE_MANAGER', 'REPORTING_ANALYSIS', 30.00
         UNION ALL SELECT 'FINANCE_MANAGER', 'PROCESS_EFFICIENCY', 20.00
         UNION ALL SELECT 'FINANCE_MANAGER', 'COMPLIANCE', 25.00


         -- OPERATIONS

         UNION ALL SELECT 'OPERATIONS_EXECUTIVE', 'OPERATIONAL_EFFICIENCY', 30.00
         UNION ALL SELECT 'OPERATIONS_EXECUTIVE', 'PROCESS_QUALITY', 30.00
         UNION ALL SELECT 'OPERATIONS_EXECUTIVE', 'PRODUCTIVITY', 25.00
         UNION ALL SELECT 'OPERATIONS_EXECUTIVE', 'CUSTOMER_SERVICE', 15.00

         UNION ALL SELECT 'OPERATIONS_ANALYST', 'OPERATIONAL_EFFICIENCY', 30.00
         UNION ALL SELECT 'OPERATIONS_ANALYST', 'PROCESS_QUALITY', 30.00
         UNION ALL SELECT 'OPERATIONS_ANALYST', 'PRODUCTIVITY', 25.00
         UNION ALL SELECT 'OPERATIONS_ANALYST', 'CUSTOMER_SERVICE', 15.00

         UNION ALL SELECT 'OPERATIONS_MANAGER', 'OPERATIONAL_EFFICIENCY', 30.00
         UNION ALL SELECT 'OPERATIONS_MANAGER', 'PROCESS_QUALITY', 25.00
         UNION ALL SELECT 'OPERATIONS_MANAGER', 'PRODUCTIVITY', 20.00
         UNION ALL SELECT 'OPERATIONS_MANAGER', 'CUSTOMER_SERVICE', 25.00

     ) AS x
         JOIN designation des
              ON des.designation_code = x.designation_code
         JOIN kpi_category kc
              ON kc.category_code = x.category_code
                  AND kc.department_id = des.department_id;


-- ============================================================
-- 6. DESIGNATION-KPI MAPPINGS
--
-- Every designation receives all four KPIs from each of its
-- four assigned categories.
--
-- 13 designations x 4 categories x 4 KPIs = 208 mappings.
-- ============================================================

INSERT INTO designation_kpi (
    designation_category_id,
    category_id,
    kpi_id,
    target_description
)
SELECT
    dc.designation_category_id,
    dc.category_id,
    k.kpi_id,
    'Initial target to be defined for this designation and performance cycle.'
FROM designation_category dc
         JOIN designation des
              ON des.designation_id = dc.designation_id
                  AND des.department_id = dc.department_id
         JOIN kpi_category kc
              ON kc.category_id = dc.category_id
                  AND kc.department_id = des.department_id
         JOIN kpi k
              ON k.category_id = kc.category_id;


-- ============================================================
-- END OF V8 MIGRATION
--
-- Verification queries are intentionally kept outside this
-- migration. Run them manually after Flyway has completed.
-- ============================================================
