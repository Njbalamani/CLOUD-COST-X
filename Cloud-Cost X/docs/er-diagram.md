# Entity-Relationship Diagram

The schema is created by Flyway migrations in `backend/src/main/resources/db/migration`. `V1__initial_schema.sql` defines the core tables, `V2__seed_providers.sql` seeds cloud providers, `V3__import_job_payload.sql` adds import payload columns, and `V4__allocation_chargeback_exports_saved_views.sql` adds allocation rules, chargeback statements, report schedules, data exports, and saved views. JPA runs with `ddl-auto: validate`, so the entities must match the migrated schema.

## Core Relationships

```mermaid
erDiagram
    ORGANIZATIONS ||--o{ ORGANIZATION_MEMBERSHIPS : has
    USERS ||--o{ ORGANIZATION_MEMBERSHIPS : joins
    ORGANIZATIONS ||--o{ DEPARTMENTS : owns
    ORGANIZATIONS ||--o{ COST_CENTERS : owns
    ORGANIZATIONS ||--o{ PROJECTS : owns
    DEPARTMENTS ||--o{ COST_CENTERS : groups
    DEPARTMENTS ||--o{ PROJECTS : groups
    COST_CENTERS ||--o{ PROJECTS : funds
    ORGANIZATIONS ||--o{ TEAMS : owns
    USERS ||--o{ TEAMS : leads
    TEAMS ||--o{ TEAM_MEMBERS : has
    USERS ||--o{ TEAM_MEMBERS : member
    ORGANIZATIONS ||--o{ INVITATIONS : issues

    ORGANIZATIONS ||--o{ CLOUD_ACCOUNTS : owns
    CLOUD_PROVIDERS ||--o{ CLOUD_ACCOUNTS : provided_by
    CLOUD_ACCOUNTS ||--o{ CLOUD_CREDENTIAL_REFERENCES : stores
    CLOUD_ACCOUNTS ||--o{ CLOUD_RESOURCES : contains
    CLOUD_RESOURCES ||--o{ RESOURCE_TAGS : tagged
    CLOUD_RESOURCES ||--o{ RESOURCE_HISTORY : tracks

    CLOUD_ACCOUNTS ||--o{ BILLING_IMPORT_JOBS : imports
    BILLING_IMPORT_JOBS ||--o{ BILLING_RECORDS : produces
    BILLING_RECORDS ||--o{ COST_ALLOCATIONS : allocated

    ORGANIZATIONS ||--o{ BUDGETS : defines
    BUDGETS ||--o{ BUDGET_ALLOCATIONS : splits
    BUDGETS ||--o{ BUDGET_ALERTS : triggers

    ORGANIZATIONS ||--o{ COST_ANOMALIES : detects
    ORGANIZATIONS ||--o{ COST_FORECASTS : forecasts
    ORGANIZATIONS ||--o{ OPTIMIZATION_RECOMMENDATIONS : recommends
    OPTIMIZATION_RECOMMENDATIONS ||--o{ OPTIMIZATION_APPROVALS : approved_by
    ORGANIZATIONS ||--o{ FINANCIAL_REPORTS : generates
    ORGANIZATIONS ||--o{ REPORT_SCHEDULES : schedules
    ORGANIZATIONS ||--o{ NOTIFICATIONS : notifies

    ORGANIZATIONS ||--o{ ALLOCATION_RULES : defines
    ORGANIZATIONS ||--o{ CHARGEBACK_STATEMENTS : issues
    ORGANIZATIONS ||--o{ DATA_EXPORTS : exports
    ORGANIZATIONS ||--o{ SAVED_VIEWS : saves

    USERS ||--o{ REFRESH_TOKENS : holds
    USERS ||--o{ AUDIT_LOGS : acts
```

## Table Reference

### Identity and Organization

- **organizations**: tenant root. `slug` unique, `default_currency` (default `USD`), `active`.
- **users**: global user accounts. `email` unique, `password_hash`, `super_admin`, lockout fields (`failed_login_attempts`, `locked_until`).
- **organization_memberships**: links users to organizations with a `role`; unique on `(organization_id, user_id)`.
- **departments**: org-scoped, unique `(organization_id, code)`.
- **cost_centers**: org-scoped, optional `department_id`, unique `(organization_id, code)`.
- **projects**: org-scoped, optional `department_id` and `cost_center_id`, unique `(organization_id, code)`.
- **teams** / **team_members**: teams per org with a `lead_user_id`, membership unique on `(team_id, user_id)`.
- **invitations**: org-scoped invites with unique `token` and `expires_at`.
- **refresh_tokens**: `token_hash` unique, with revocation and rotation fields.
- **audit_logs**: append-only activity records with `organization_id`, `user_id`, `action`, `entity_type`, `entity_id`.

### Cloud Accounts and Resources

- **cloud_providers**: seeded reference table (`code` unique, `capabilities`).
- **cloud_accounts**: org-scoped account with `provider`, `account_identifier`, `status`, `integration_mode`; unique on `(organization_id, provider, account_identifier)`.
- **cloud_credential_references**: secret references (not raw secrets) per account; unique on `(cloud_account_id, secret_reference)`.
- **cloud_resources**: inventory keyed by `(organization_id, provider, provider_resource_id)`.
- **resource_tags**, **resource_history**: tags and change history.

### Billing

- **billing_import_jobs**: import metadata (`source`, `data_mode`, `status`, row counts, `idempotency_key`); V3 adds `payload`, `date_from`, `date_to`.
- **billing_records**: normalized cost rows. Unique on `(organization_id, external_id)`. Includes `amount`, `currency`, `amount_usd`, `exchange_rate`, allocation dimensions.
- **cost_allocations**: splits a billing record across project/department/cost center by `percentage`.

### Budgets

- **budgets**: `scope` (ORGANIZATION/DEPARTMENT/PROJECT), `period` (MONTHLY/QUARTERLY/ANNUAL), `amount`, `thresholds` (default `50,75,90,100`), `approval_status`.
- **budget_allocations**: budget splits by department/project/cost center.
- **budget_alerts**: threshold breaches with `consumed_amount`, `triggered_at`, `acknowledged_at`.

### Analytics Artifacts

- **cost_anomalies**: detected deviations with `scope_type`, `expected_amount`, `actual_amount`, `deviation_pct`, `severity`, `method`, `explanation`, `status`, `fingerprint`.
- **cost_forecasts**: period forecasts with `forecast_amount`, bounds, `confidence_level`, `method`, and optional `actual_amount` / `forecast_error_pct`.
- **optimization_recommendations**: recommendations with `type`, `estimated_savings`, `confidence`, `status`, `evidence`.
- **optimization_approvals**: decisions (`decision`, `notes`, `decided_at`).
- **financial_reports**: generated reports with `report_type`, `format`, `content`, `parameters`.
- **notifications**: per-org (optionally per-user) messages with `type`, `severity`, `read_at`.

### Allocation and Chargeback

- **allocation_rules**: org-scoped tag/provider/service matchers (`tag_key`, `tag_value`, `provider`, `service_name`) with a target (`project_id`, `department_id`, `cost_center_id`), `priority`, `active`, and `overwrite` behavior.
- **chargeback_statements**: per-org `period_start`/`period_end` statements grouped by `group_by` (`DEPARTMENT`, `PROJECT`, `COST_CENTER`) with `status` (`DRAFT`/`ISSUED`), totals, and stored `line_items` JSON.

### Workspace and Delivery

- **report_schedules**: recurring report definitions with `report_type`, `format`, `frequency` (`DAILY`/`WEEKLY`/`MONTHLY`), `recipients`, `delivery_channel`, `next_run_at`, `last_run_at`, and `active`.
- **data_exports**: export history with `dataset`, `format` (`CSV`/`JSON`/`XLS`), filters, `status`, row/byte counts, and content metadata.
- **saved_views**: user- or org-shared filter presets with `user_id`, `resource_type`, `filters` (JSON text), `shared`, and `is_default`; indexes on `(organization_id)` and `(organization_id, user_id)`.

## Notes

- `organization_id` is denormalized onto many tables (including some without a foreign key) to simplify tenant scoping.
- Enumerations are stored as `VARCHAR` columns rather than database enums.
- Monetary values use `NUMERIC(19,4)`; exchange rates use `NUMERIC(19,8)`.
