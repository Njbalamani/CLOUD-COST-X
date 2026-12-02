# Architecture

CloudCostX is a multi-tenant FinOps control plane built as a Spring Boot backend with a React frontend. This document describes how the pieces fit together based on the current source tree.

## System Context

- **Backend**: Spring Boot 3.3.5 on Java 21 (`backend/`). REST API, JWT security, tenant resolution, billing ingestion, analytics, budgets, anomalies, forecasts, optimization, reporting, and notifications.
- **Frontend**: React + TypeScript + Vite (`frontend/`). Talks to the backend through `/api`.
- **Database**: PostgreSQL, schema managed by Flyway migrations.
- **Messaging**: Kafka (`kafka://localhost:9092` by default) for asynchronous billing ingestion events.
- **Cache/session helper**: Redis (`localhost:6379` by default).
- **Observability**: Spring Boot Actuator exposes `health`, `info`, `prometheus`, and `metrics`.

```mermaid
flowchart LR
    User[Web User] --> FE[React Frontend\nVite]
    FE -->|/api| BE[Spring Boot API]
    BE --> DB[(PostgreSQL)]
    BE --> KAFKA[(Kafka)]
    BE --> REDIS[(Redis)]
    BE -->|STOMP /ws| FE
    BE -->|Calls| AWS[AWS Cost Explorer]
    BE -->|Calls| AZURE[Azure Cost Management]
    BE -->|Calls| GCP[GCP Billing Export]
    PROM[Prometheus] -->|scrape /actuator/prometheus| BE
```

## Backend Layering

The backend follows a feature-package layout under `com.cloudcostx`. Each feature area contains `domain`, `repository`, `service`, `controller`, and `dto` types.

- **Security layer** (`com.cloudcostx.security`, `com.cloudcostx.config`): JWT authentication, tenant resolution, rate limiting, CORS, RBAC.
- **Identity** (`identity`): organizations, users, memberships, invitations, platform roles.
- **Organization** (`organization`): departments, cost centers, projects, teams.
- **Cloud accounts** (`cloudaccount`): provider registration, credential references, health checks, provider adapters.
- **Ingestion** (`ingestion`): billing import jobs, CSV parsing, Kafka publishing, currency normalization.
- **Analytics / Dashboard**: cost summaries, breakdowns, executive dashboard.
- **Budget**: budget lifecycle, approvals, consumption, alerts.
- **Anomaly / Forecast**: anomaly detection and cost forecasting.
- **Optimization**: savings recommendations and approval decisions.
- **Reporting**: CSV and PDF report generation.
- **Report scheduling** (`schedule`): recurring report definitions, run-now, and scheduled execution.
- **Allocation** (`allocation`): tag/provider/service rules that assign spend to projects, departments, and cost centers.
- **Chargeback** (`chargeback`): showback/chargeback statements grouped by department, project, or cost center.
- **Export center** (`export`): CSV, JSON, and SpreadsheetML exports across datasets.
- **Saved views** (`savedview`): per-user and shared filter presets for accounts, resources, analytics, budgets, anomalies, forecasts, and optimizations pages.
- **Notification**: user notifications.
- **Inventory**: cloud resource inventory.
- **Compliance / Audit** (`common`): compliance status and audit log access.

```mermaid
flowchart TB
    subgraph API[HTTP Layer]
        C[Controllers]
    end
    subgraph Domain[Application Layer]
        S[Services]
        SCH[Schedulers]
    end
    subgraph Data[Persistence]
        R[Repositories]
    end
    C --> S
    SCH --> S
    S --> R
    R --> DB[(PostgreSQL)]
    S --> KAFKA[(Kafka)]
```

## Request Lifecycle

1. Request hits the servlet container with the API context path `/api`.
2. `JwtAuthenticationFilter` validates the bearer token (if present) and populates the security context with an `AuthenticatedUser` (userId, email, organizationId, roles, superAdmin).
3. `RateLimitFilter` enforces a per-IP, per-minute request limit (skipped for `/auth/`).
4. `TenantService.resolve` reads the `X-Organization-Id` header and verifies membership (super admins bypass membership).
5. Controller method-level `@PreAuthorize` checks the required `Permission`.
6. The service executes the operation; repositories read/write PostgreSQL.
7. Responses use standard DTOs; errors use a shared `ErrorResponse` shape.

## Multi-Tenancy

- Every tenant-scoped table carries `organization_id`.
- The active tenant is selected with the `X-Organization-Id` header.
- `TenantService` rejects access unless the caller is a member of that organization or is a super admin.
- Platform super admins (`super_admin = TRUE`) are granted all permissions.

## Asynchronous Ingestion

Billing ingestion accepts CSV uploads (`POST /v1/ingestion/import`) and normalized provider pulls. Rows are parsed, normalized to USD via `CurrencyService`, persisted as `billing_records`, and ingestion events flow through Kafka.

## Scheduling

- `BudgetAlertScheduler` runs daily at 06:00 (`0 0 6 * * *`) to evaluate budget thresholds and emit alerts.
- `ReportScheduleScheduler` runs hourly (`0 0 * * * *`) to execute due report schedules. It can be disabled with `app.report-scheduler.enabled=false`.
- Scheduled report generation runs with a synthetic security context so tenant-scoped services work outside a request.
- The application enables JPA auditing, async execution, and scheduling (`@EnableJpaAuditing`, `@EnableAsync`, `@EnableScheduling`).

## Real-Time Updates

WebSocket support uses STOMP over SockJS at `/ws`, with broker destinations `/topic` and `/queue`, and application prefixes `/app` and `/user`.

## Configuration

Key settings from `application.yml`:

| Setting | Value |
| --- | --- |
| Server port | `8080` |
| Context path | `/api` |
| JPA ddl-auto | `validate` |
| Flyway | enabled |
| Kafka bootstrap | `localhost:9092` |
| Redis host/port | `localhost:6379` |
| Scheduled report email | Disabled unless `SPRING_MAIL_HOST` is set; sender via `MAIL_FROM` |
| Actuator endpoints | `health`, `info`, `prometheus`, `metrics` |

See `deployment.md` for environment variables and run instructions.
