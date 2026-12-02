# User Guide

CloudCostX is a multi-tenant FinOps platform for tracking cloud spend, managing budgets, detecting anomalies, forecasting costs, and approving optimization recommendations. This guide describes the intended workflows based on the API and data model.

The React/Vite frontend includes pages for the executive dashboard, analytics, resources, budgets, anomalies, forecasts, optimizations, allocations, chargeback, schedules, exports, saved views, and notifications. Every workflow below is also available through the REST API.

## Getting Started

### Sign In

1. Obtain an access token from `POST /api/v1/auth/login` with your email and password.
2. Use the returned `accessToken` as a bearer token on subsequent calls.
3. Select your organization by sending `X-Organization-Id: <uuid>` on tenant-scoped requests.

If the platform is running with `DEMO_DATA=true`, a synthetic demo environment is available:

- Email: `demo@cloudcostx.local`
- Password: `Demo@12345`
- Organization slug: `cloudcostx-demo`

See `demo-data.md` for details.

### Roles

Your role determines what you can do. Roles include Organization Admin, FinOps Manager, Cloud Architect, Finance Analyst, DevOps Engineer, Department Manager, Auditor, and Viewer. See `security.md` for the full permission matrix.

## Core Workflows

### 1. Set Up Your Organization

Organization Admins manage:

- **Departments** — logical cost groupings (e.g. Engineering, Data Platform).
- **Cost centers** — financial groupings, optionally tied to a department.
- **Projects** — workstreams mapped to departments/cost centers.
- **Teams** — groups of users with an optional lead.
- **Users and invitations** — invite teammates and assign roles.

### 2. Connect Cloud Accounts

1. Register a cloud account for AWS, Azure, or GCP (`POST /api/v1/cloud-accounts`).
2. Store credentials in your secret manager and register the reference.
3. Choose an integration mode: provider export (CUR, Cost Explorer, Cost Management export, Billing export) or CSV.

### 3. Import Billing Data

Upload a CSV with `POST /api/v1/ingestion/import`, specifying the target account. The file must include a date column (`billing_date`, `date`, `usage_date`, or `day`). Costs are normalized to USD. Duplicate rows are counted and skipped.

### 4. Analyze Spend

- **Summary and trends**: `GET /api/v1/analytics/summary` with optional date/provider/region filters.
- **Breakdowns**: `GET /api/v1/analytics/breakdown/{dimension}` to group by provider, service, region, project, department, or cost center.
- **Executive dashboard**: `GET /api/v1/dashboard/executive` for headline metrics.

### 5. Manage Budgets

1. Create a budget with a scope (organization, department, or project) and period (monthly, quarterly, annual).
2. Submit for approval; approvers move it to `APPROVED`.
3. Track consumption with `GET /api/v1/budgets/{id}/consumption`.
4. Review threshold alerts via `GET /api/v1/budgets/{id}/alerts`. A daily scheduler (06:00) evaluates thresholds and creates alerts.

### 6. Detect and Investigate Anomalies

1. Trigger detection with `POST /api/v1/anomalies/detect`.
2. Review anomalies with severity (low, medium, high, critical), expected vs actual spend, and deviation percentage.
3. Record investigation findings with `PATCH /api/v1/anomalies/{id}/investigation`.

### 7. Forecast Costs

1. Generate a forecast with `POST /api/v1/forecasts/generate`.
2. Review forecast amount, confidence bounds, and assumptions.
3. Record realized actuals with `PATCH /api/v1/forecasts/{id}/actual` to track accuracy.

### 8. Act on Optimization Recommendations

1. Generate recommendations (idle resources, underutilized compute, storage optimization, rightsizing, reserved capacity, and more).
2. Review estimated savings, confidence, and recommended action.
3. Approve or reject with `POST /api/v1/optimizations/{id}/decision`.

### 9. Generate Reports

Create CSV or PDF reports with `POST /api/v1/reports/generate`, then download with `GET /api/v1/reports/{id}/download`.

### 10. Allocate Spend and Produce Chargeback

1. Define allocation rules with `POST /api/v1/allocations/rules`, matching on tags, provider, or service and targeting a project, department, or cost center.
2. Apply rules to a date range with `POST /api/v1/allocations/apply` (`from`, `to`, `overwrite`).
3. Review tag coverage and allocation summaries with `GET /api/v1/allocations/tag-breakdown` and `GET /api/v1/allocations/summary`.
4. Generate a chargeback statement with `GET /api/v1/chargeback/summary` grouped by `DEPARTMENT`, `PROJECT`, or `COST_CENTER`.
5. Persist and issue a statement with `POST /api/v1/chargeback/statements` and `POST /api/v1/chargeback/statements/{id}/issue`; download its CSV from `/download`.

### 11. Schedule Reports

1. Create or edit a recurring schedule with `POST /api/v1/report-schedules` or `PUT /api/v1/report-schedules/{id}` (type, format, frequency, recipients, delivery channel). `EMAIL` schedules require valid recipient addresses.
2. Run it immediately with `POST /api/v1/report-schedules/{id}/run-now`.
3. The hourly scheduler executes due schedules. `EMAIL` delivery attaches the report and sends it through SMTP when `SPRING_MAIL_HOST` is configured; otherwise the schedule records that mail is not configured. An in-app notification is created either way.

### 12. Export Data

Use the export center to download datasets without generating a report:

- `POST /api/v1/exports` with `dataset`, `format` (`CSV`, `JSON`, `XLS`), and optional filters.
- `GET /api/v1/exports` lists export history.
- `GET /api/v1/exports/{id}/download` returns the file.

Datasets include accounts, resources, billing, budgets, anomalies, forecasts, optimizations, allocations, chargeback, and reports.

### 13. Save Views and Filters

- Save a filter preset from the accounts, resources, analytics, budgets, anomalies, forecasts, or optimizations page, or with `POST /api/v1/saved-views`.
- Mark presets shared (visible to the organization) or private; one preset can be the default, which is applied automatically when the page opens.
- Load, update, set default, or delete via `/api/v1/saved-views`.

### 14. Track Notifications and Audit

- **Notifications**: cost anomalies, budget thresholds, import completion, provider failures, forecast readiness, and optimization recommendations.
- **Audit logs**: Admins and Auditors can view activity via `GET /api/v1/audit/logs`.

## Tips

- Always send `X-Organization-Id` on tenant-scoped calls; omitting it or using an organization you don't belong to returns `403`.
- Imported amounts are converted to USD; verify the `currency` column in your CSV.
- Use `GET /api/v1/resources` to review cloud inventory before deciding on optimization actions.
- Respect rate limits; the API returns `429` with `Retry-After` when exceeded.
