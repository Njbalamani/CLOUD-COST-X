# API Reference

Base URL: `http://localhost:8080/api` (context path `/api`). All controller routes are under `/v1`.

## Conventions

- **Authentication**: `Authorization: Bearer <accessToken>`.
- **Tenant selection**: `X-Organization-Id: <uuid>` header. Required for tenant-scoped operations unless the caller is a super admin.
- **Permissions**: enforced with method-level `@PreAuthorize`; the required `Permission` is listed per endpoint.
- **Errors**: standard `ErrorResponse`.
- **Pagination**: list endpoints may return `PageResponse`.

### ErrorResponse

```json
{
  "timestamp": "2026-01-01T12:00:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Human readable message",
  "path": "/api/v1/..."
}
```

### PageResponse

```json
{
  "content": [],
  "page": 0,
  "size": 20,
  "totalElements": 0,
  "totalPages": 0
}
```

## Auth (`/v1/auth`)

| Method | Path | Permission | Description |
| --- | --- | --- | --- |
| POST | `/login` | public | Authenticate and return tokens |
| POST | `/refresh` | public | Rotate refresh token |
| POST | `/logout` | authenticated | Revoke refresh token |
| GET | `/me` | authenticated | Current user and organizations |
| POST | `/register` | public | Register organization + admin |

`LoginRequest`: `{ "email", "password" }`.

`AuthResponse`:

```json
{
  "accessToken": "…",
  "refreshToken": "…",
  "tokenType": "Bearer",
  "expiresIn": 3600,
  "user": { "id": "uuid", "email": "…", "fullName": "…", "superAdmin": false },
  "organizations": [],
  "activeOrganizationId": "uuid"
}
```

## Users (`/v1/organizations/{orgId}/users`)

| Method | Path | Permission |
| --- | --- | --- |
| GET | `/` | `USER_READ` |
| POST | `/` | `USER_WRITE` |
| PATCH | `/{userId}/role` | `USER_WRITE` |
| PATCH | `/{userId}/active` | `USER_WRITE` |

## Organization (`/v1/organizations`)

| Method | Path | Permission |
| --- | --- | --- |
| GET | `/` | authenticated |
| GET | `/{orgId}` | `ORG_READ` |
| PUT | `/{orgId}` | `ORG_WRITE` |
| GET/POST | `/{orgId}/departments` | `ORG_READ` / `ORG_WRITE` |
| GET/POST | `/{orgId}/cost-centers` | `ORG_READ` / `ORG_WRITE` |
| GET/POST | `/{orgId}/projects` | `ORG_READ` / `ORG_WRITE` |
| GET/POST | `/{orgId}/teams` | `ORG_READ` / `ORG_WRITE` |
| GET/POST | `/{orgId}/invitations` | `USER_READ` / `USER_WRITE` |

Organization update includes name, description, and `defaultCurrency`.

## Cloud Accounts (`/v1/cloud-accounts`)

| Method | Path | Permission |
| --- | --- | --- |
| GET | `/` | `ACCOUNT_READ` |
| GET | `/providers` | `ACCOUNT_READ` |
| POST | `/` | `ACCOUNT_WRITE` |
| GET | `/{accountId}` | `ACCOUNT_READ` |

`GET /providers` returns the supported provider catalog (`code`, `displayName`, `capabilities`, `active`) so clients can build provider pickers from server state instead of hardcoding the list.

`RegisterRequest`:

```json
{
  "provider": "AWS",
  "accountIdentifier": "123456789012",
  "displayName": "Production AWS",
  "accountType": "PRODUCTION",
  "integrationMode": "CSV_IMPORT",
  "secretReference": "arn:aws:secretsmanager:…",
  "credentialType": "ROLE",
  "externalId": "external-id",
  "scopeDescription": "All accounts in payer"
}
```

`AccountDto` and `HealthDto` describe status, last health check, and health messages. Providers: `AWS`, `AZURE`, `GCP`. Account status: `DISCONNECTED`, `CONNECTED`, `DEGRADED`, `ERROR`, `IMPORT_ONLY`.

## Ingestion (`/v1/ingestion`)

| Method | Path | Permission |
| --- | --- | --- |
| POST | `/import` | `COST_WRITE` |

Multipart form fields: `file` (CSV), `accountId` (UUID), `dataMode` (`PROVIDER` default). Returns an import job.

`ImportJobDto` includes `status` (`PENDING`, `PROCESSING`, `COMPLETED`, `PARTIAL`, `FAILED`), row counts, and timestamps.

CSV files must contain a date column (`billing_date`, `date`, `usage_date`, or `day`) plus service/region/cost columns recognized by `CsvBillingParser`.

## Analytics (`/v1/analytics`)

| Method | Path | Permission |
| --- | --- | --- |
| GET | `/summary` | `COST_READ` |
| GET | `/breakdown/{dimension}` | `COST_READ` |

Query filters: `from`, `to`, `provider`, `region`, `serviceName`, `projectId`, `departmentId`, `costCenterId`.

`Summary` returns totals and `daily` points (`DailyPoint{date, amount}`). `BreakdownItem` returns grouped totals by the requested dimension (e.g. provider, service, region, project, department, cost center).

## Dashboard (`/v1/dashboard`)

| Method | Path | Permission |
| --- | --- | --- |
| GET | `/executive` | `COST_READ` |

`DashboardDto` aggregates headline metrics for the executive view.

## Budgets (`/v1/budgets`)

| Method | Path | Permission |
| --- | --- | --- |
| GET | `/` | `BUDGET_READ` |
| GET | `/{budgetId}` | `BUDGET_READ` |
| POST | `/` | `BUDGET_WRITE` |
| POST | `/{budgetId}/submit` | `BUDGET_WRITE` |
| POST | `/{budgetId}/approve` | `BUDGET_APPROVE` |
| GET | `/{budgetId}/consumption` | `BUDGET_READ` |
| GET | `/{budgetId}/alerts` | `BUDGET_READ` |

`BudgetRequest`: name, `scope` (`ORGANIZATION`/`DEPARTMENT`/`PROJECT`), `period` (`MONTHLY`/`QUARTERLY`/`ANNUAL`), amount, currency, period dates, thresholds, optional department/project, notes.

`BudgetDto`: budget fields plus `approvalStatus` (`DRAFT`, `PENDING`, `APPROVED`, `REJECTED`). `ConsumptionDto`: consumed vs budgeted and percentage. `AlertDto`: threshold, consumed amount, triggered/acknowledged timestamps.

## Anomalies (`/v1/anomalies`)

| Method | Path | Permission |
| --- | --- | --- |
| GET | `/` | `ANOMALY_READ` |
| POST | `/detect` | `ANOMALY_WRITE` |
| PATCH | `/{anomalyId}/investigation` | `ANOMALY_WRITE` |

`DetectionRequest` carries the detection window/parameters. `AnomalyDto`: `detectionDate`, `scopeType`, `scopeKey`, `provider`, `serviceName`, `region`, `expectedAmount`, `actualAmount`, `deviationPct`, `severity` (`LOW`/`MEDIUM`/`HIGH`/`CRITICAL`), `method`, `explanation`, `status`. `InvestigationRequest`: status and notes.

## Forecasts (`/v1/forecasts`)

| Method | Path | Permission |
| --- | --- | --- |
| GET | `/` | `FORECAST_READ` |
| POST | `/generate` | `FORECAST_WRITE` |
| PATCH | `/{forecastId}/actual` | `FORECAST_WRITE` |

`ForecastDto`: scope, period, forecast amount, lower/upper bounds, confidence level, method, assumptions, actual amount and error. `GenerateRequest` selects the scope/period. `ActualRequest` records the realized amount for accuracy tracking.

## Optimizations (`/v1/optimizations`)

| Method | Path | Permission |
| --- | --- | --- |
| GET | `/` | `RECOMMENDATION_READ` |
| POST | `/generate` | `RECOMMENDATION_READ` |
| POST | `/{recommendationId}/decision` | `RECOMMENDATION_APPROVE` |

`RecommendationType`: `IDLE_RESOURCE`, `UNDERUTILIZED_COMPUTE`, `STORAGE_OPTIMIZATION`, `RIGHTSIZING`, `BUDGET_OPTIMIZATION`, `ALLOCATION_IMPROVEMENT`, `RESERVED_CAPACITY_OPPORTUNITY`.

`RecommendationStatus`: `PENDING`, `APPROVED`, `REJECTED`, `IMPLEMENTED`, `EXPIRED`.

`DecisionRequest`: `decision` and `notes`.

## Reports (`/v1/reports`)

| Method | Path | Permission |
| --- | --- | --- |
| GET | `/` | `REPORT_READ` |
| POST | `/generate` | `REPORT_WRITE` |
| GET | `/{reportId}/download` | `REPORT_READ` |

Generate requests specify report type, title, period, and format (`CSV`/`PDF`). The download endpoint streams the generated file.

## Report Schedules (`/v1/report-schedules`)

| Method | Path | Permission |
| --- | --- | --- |
| GET | `/` | `REPORT_SCHEDULE_READ` |
| POST | `/` | `REPORT_SCHEDULE_WRITE` |
| PUT | `/{scheduleId}` | `REPORT_SCHEDULE_WRITE` |
| PATCH | `/{scheduleId}/toggle` | `REPORT_SCHEDULE_WRITE` |
| POST | `/{scheduleId}/run` | `REPORT_SCHEDULE_WRITE` |
| DELETE | `/{scheduleId}` | `REPORT_SCHEDULE_WRITE` |

`ScheduleRequest`: `name`, `reportType`, `format` (`CSV`/`PDF`), `frequency` (`DAILY`/`WEEKLY`/`MONTHLY`), `dayOfWeek` (1=Mon..7=Sun), `dayOfMonth` (1-28), `recipients` (comma separated), `deliveryChannel` (`NOTIFICATION`/`EMAIL`), `active`. `EMAIL` delivery requires at least one valid recipient address. The hourly worker executes active schedules whose `nextRunAt` has passed. `run` executes immediately and records `lastStatus`, `lastMessage`, and `lastReportId`. For `EMAIL`, the report is attached and sent via Spring Mail when `SPRING_MAIL_HOST` is configured; otherwise `lastMessage` records that mail is not configured.

## Cost Allocation (`/v1/allocations`)

| Method | Path | Permission |
| --- | --- | --- |
| GET | `/rules` | `ALLOCATION_READ` |
| POST | `/rules` | `ALLOCATION_WRITE` |
| PUT | `/rules/{ruleId}` | `ALLOCATION_WRITE` |
| DELETE | `/rules/{ruleId}` | `ALLOCATION_WRITE` |
| POST | `/apply` | `ALLOCATION_WRITE` |
| GET | `/` | `ALLOCATION_READ` |
| GET | `/summary` | `ALLOCATION_READ` |
| GET | `/tag-breakdown?tagKey=environment` | `ALLOCATION_READ` |

Rules match on `tagKey`/`tagValue` (via resource tags), `provider`, and/or `serviceName`, and target a `projectId`, `departmentId`, and/or `costCenterId`. `POST /apply` accepts `from`, `to`, and `overwrite`; it updates billing dimensions and upserts `cost_allocations`.

## Chargeback (`/v1/chargeback`)

| Method | Path | Permission |
| --- | --- | --- |
| GET | `/summary?dimension=DEPARTMENT` | `CHARGEBACK_READ` |
| GET | `/statements` | `CHARGEBACK_READ` |
| POST | `/statements` | `CHARGEBACK_WRITE` |
| POST | `/statements/{statementId}/issue` | `CHARGEBACK_WRITE` |
| GET | `/statements/{statementId}/download` | `CHARGEBACK_READ` |

`dimension` is `DEPARTMENT`, `PROJECT`, or `COST_CENTER`. Statements are created as `DRAFT` with stored line items and can be issued (`ISSUED`) and downloaded as CSV.

## Export Center (`/v1/exports`)

| Method | Path | Permission |
| --- | --- | --- |
| GET | `/datasets` | `EXPORT_READ` |
| GET | `/` | `EXPORT_READ` |
| POST | `/` | `EXPORT_WRITE` |
| GET | `/{exportId}/download` | `EXPORT_READ` |

Datasets: `ACCOUNTS`, `RESOURCES`, `BILLING`, `BUDGETS`, `ANOMALIES`, `FORECASTS`, `OPTIMIZATIONS`, `ALLOCATIONS`, `CHARGEBACK`, `REPORTS`. Formats: `CSV`, `JSON`, `XLS` (SpreadsheetML 2003 XML). Optional `from`, `to`, and `provider` filters apply where relevant.

## Saved Views (`/v1/saved-views`)

| Method | Path | Permission |
| --- | --- | --- |
| GET | `/?resourceType=RESOURCES` | `SAVED_VIEW_READ` |
| POST | `/` | `SAVED_VIEW_WRITE` |
| PUT | `/{viewId}` | `SAVED_VIEW_WRITE` |
| POST | `/{viewId}/default` | `SAVED_VIEW_WRITE` |
| DELETE | `/{viewId}` | `SAVED_VIEW_WRITE` |

`SavedViewRequest`: `name`, `resourceType`, `filters` (JSON string), `shared`, `isDefault`. The frontend wires saved views for `ACCOUNTS`, `RESOURCES`, `ANALYTICS`, `BUDGETS`, `ANOMALIES`, `FORECASTS`, and `OPTIMIZATIONS`; the API accepts any resource type string. Users see their own views plus shared organization views; only owners can update/delete. Setting a default clears the prior default for the same user and resource type, and the frontend applies it when the page opens.

## Notifications (`/v1/notifications`)

| Method | Path | Permission |
| --- | --- | --- |
| GET | `/` | `NOTIFICATION_READ` |
| GET | `/mine` | authenticated |
| PATCH | `/{notificationId}/read` | `NOTIFICATION_READ` |

`NotificationType`: `BUDGET_THRESHOLD`, `COST_ANOMALY`, `IMPORT_COMPLETE`, `PROVIDER_FAILURE`, `FORECAST_READY`, `OPTIMIZATION_RECOMMENDATION`, `SYSTEM`.

## Inventory (`/v1/resources`)

| Method | Path | Permission |
| --- | --- | --- |
| GET | `/` | `RESOURCE_READ` |
| GET | `/{resourceId}` | `RESOURCE_READ` |

Returns cloud resource inventory with provider, type, region, status, and tags.

## Compliance (`/v1/compliance`)

| Method | Path | Permission |
| --- | --- | --- |
| GET | `/status` | `AUDIT_READ` |

Returns compliance status summary.

## Audit (`/v1/audit`)

| Method | Path | Permission |
| --- | --- | --- |
| GET | `/logs` | `AUDIT_READ` |
| GET | `/export.csv` | `AUDIT_READ` |

`LogDto`: timestamp, user, email, action, entity type/id, details, IP address.
