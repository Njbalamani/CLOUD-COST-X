# Demo Data

CloudCostX can seed a synthetic demo organization so you can explore the platform without connecting to live cloud providers. Seeding is controlled by `DemoDataSeeder`, which runs only when `app.demo-data` (or `DEMO_DATA`) is `true`.

## Enabling Demo Data

Set the property before startup, for example:

```
app.demo-data=true
```

or via environment variable `DEMO_DATA=true`. The test profile sets `app.demo-data: false`.

## Seeded Credentials

| Field | Value |
| --- | --- |
| Organization | `CloudCostX Demo Organization` |
| Organization slug | `cloudcostx-demo` |
| Email | `demo@cloudcostx.local` |
| Password | `Demo@12345` |
| Role | `ORG_ADMIN` |

All data is synthetic and clearly labeled (`source = SYNTHETIC`, `data_mode = DEMO`). It is **not** live cloud billing.

## What Gets Created

### Organization and Membership

- One organization with slug `cloudcostx-demo` and USD as the default currency.
- One demo user with an `ORG_ADMIN` membership.

### Organizational Structure

- Departments: `Engineering` (`ENG`), `Data Platform` (`DATA`).
- Projects:
  - `Atlas Platform` (`ATLAS`) under Engineering.
  - `Warehouse Modernization` (`WAREHOUSE`) under Data Platform.

### Cloud Accounts

Three synthetic accounts, all `IMPORT_ONLY` with `CSV_IMPORT` integration mode (no live provider connection):

- AWS — `demo-aws-000000000000`
- Azure — `demo-azure-subscription`
- GCP — `demo-gcp-project`

### Resources

Five inventory resources tagged with `environment=demo` and `data_mode=DEMO`, including:

- `demo-api-server` (AWS, RUNNING, utilization 12%)
- `demo-idle-worker` (AWS, IDLE, utilization 2%)
- `demo-log-bucket` (AWS storage)
- `demo-data-vm` (Azure, RUNNING, utilization 15%)
- `demo-gke-node` (GCP, RUNNING, utilization 18%)

### Billing Records

- **810** billing records total: 90 days × 3 providers × 3 services.
- USD amounts with exchange rate `1`.
- Each provider uses three services:

| Provider | Services | Region |
| --- | --- | --- |
| AWS | AmazonEC2, AmazonS3, AmazonRDS | `us-east-1` |
| Azure | Virtual Machines, Blob Storage, Azure SQL | `eastus` |
| GCP | Compute Engine, Cloud Storage, Cloud SQL | `us-central1` |

- Amounts follow a seasonal sine curve, with AWS base costs higher than Azure, which are higher than GCP.
- **Built-in anomaly**: for AWS `AmazonEC2`, the last four days (day index ≥ 86) are multiplied by `3.4`, producing a visible cost spike for anomaly detection.

### Budget

- One approved monthly organization budget named `Demo Organization Monthly Budget`.
- Amount is `1.2 ×` the total generated 90-day spend.
- Thresholds: `50,75,90,100`.
- Period: from 89 days ago through today.

### Allocation Rule

- `Demo AWS compute to Engineering`: matches provider `AWS` and allocates spend to the `Engineering` department (`priority` 100, active, no tag match).

### Saved Views

- `AWS resources` — private to the demo user, `RESOURCES`, `{"provider":"AWS"}`, default view.
- `Azure analytics` — shared with the organization, `ANALYTICS`, `{"provider":"AZURE"}`.
- `Approved budgets` — shared with the organization, `BUDGETS`, `{"status":"APPROVED"}`, default view.

### Report Schedule

- `Demo monthly FinOps report`: `MONTHLY_SPEND`, `CSV`, monthly on day 1, delivery channel `NOTIFICATION`, active, first run in 7 days.

## Idempotency

The seeder checks whether an organization with slug `cloudcostx-demo` already exists. If it does, seeding is skipped and a log message is emitted. To reseed from scratch, remove the demo organization (and its dependent data) and restart with demo data enabled.

## Suggested Walkthrough

1. Log in as `demo@cloudcostx.local` / `Demo@12345`.
2. Send `X-Organization-Id` with the demo organization's UUID (returned by `/v1/auth/me`).
3. View `GET /api/v1/analytics/summary` and `GET /api/v1/dashboard/executive`.
4. Run `POST /api/v1/anomalies/detect` to surface the AWS EC2 spike.
5. Run `POST /api/v1/forecasts/generate` to forecast the next period.
6. Review `GET /api/v1/budgets` and its consumption/alerts.
7. Generate recommendations with `POST /api/v1/optimizations/generate` (e.g. the idle worker).
8. Apply allocation rules with `POST /api/v1/allocations/apply` and review `GET /api/v1/allocations/summary`.
9. Create a chargeback statement with `GET /api/v1/chargeback/summary?groupBy=DEPARTMENT`.
10. Try the seeded saved views on the resources, analytics, and budgets pages, and run the seeded report schedule with `POST /api/v1/report-schedules/{id}/run-now`.
