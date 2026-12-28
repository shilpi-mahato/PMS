# PMS frontend

React, TypeScript, and Vite frontend for the Performance Management System.

## Available areas

- Role-aware dashboard, self-appraisal, reviewer evaluations, and extra KPI requests
- Cycle setup, launch readiness, reviewer assignments, progress, and deadlines
- KPI library, designation mapping, employee directory, reports, and notifications

## Architecture

- `src/App.tsx` mounts the hash-based router and global application styles.
- `src/routes/AppRouter.tsx` restores the session, applies route and authority
  checks, and declares the application routes.
- `src/components/layout/AppLayout.tsx` owns the authenticated shell,
  navigation, theme toggle, and account menu.
- `src/components/auth/AuthPages.tsx` contains sign-in, password-change,
  forbidden, and not-found screens.
- `src/pages/WorkspacePage.tsx` renders page headings, dashboard summaries, and
  the selected feature page.
- `src/pages/` contains feature modules for appraisals, cycles, KPIs,
  designation mappings, audit history, reports, employees, accounts, and
  notifications. `src/pages/WorkflowPages.tsx` remains a compatibility export
  point and loads shared workflow styles.
- `src/pages/shared/workflowShared.ts` contains shared workflow labels,
  formatting, permissions, and table sort accessors.
- `src/services/api.ts` provides shared HTTP, authentication-token, and error
  handling; resource services in `src/services/` own endpoint calls.
- `src/types/` contains domain response models and request DTOs shared between
  resource services and feature pages.

When adding a workflow page, put its implementation in the matching feature
folder, export it from `WorkflowPages.tsx`, and connect it through
`WorkspacePage.tsx` and the existing route/navigation configuration. Keep
authorization checks and API contracts unchanged.

## Local development

1. Copy `.env.example` to `.env.local` and adjust `VITE_PROXY_TARGET` if needed.
2. Start the Spring Boot backend.
3. From this directory, install dependencies and start Vite:

   ```sh
   npm install
   npm run dev
   ```

Vite proxies `/api` requests to the backend. Set `VITE_PROXY_TARGET` if the backend
uses a different local address. Set `VITE_API_URL` to the API's `/api/v1` base
when the proxy is not used. `VITE_API_BASE_URL` remains supported for existing
deployments.

The frontend keeps the bearer token in `sessionStorage` for the current browser
tab and removes it on sign-out or an unauthorized response. API authorization
remains enforced by the backend.

## Scripts

- `npm run dev` starts the local Vite server.
- `npm run build` and `npm run build:prod` type-check and create a production build.
- `npm run build:dev` creates a development-mode build.
- `npm test` runs the Vitest and Testing Library suite.
- `npm run lint` runs Oxlint.
- `npm run format:check` checks formatting; `npm run format` applies Prettier.

Create local test accounts through the HR User Accounts screen or use the
development seed data in the backend. Do not copy development credentials into
production configuration or commit passwords to this repository.
Deployment configuration verified.
