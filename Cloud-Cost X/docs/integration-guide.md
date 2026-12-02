# Integration Guide

This guide covers connecting cloud providers to CloudCostX and importing billing data. Providers are seeded by `V2__seed_providers.sql` and consumed by provider adapters in `backend/src/main/java/com/cloudcostx/cloudaccount/adapter`.

## Supported Providers

| Provider | Code | Integration modes | Adapter |
| --- | --- | --- | --- |
| AWS | `AWS` | `CUR`, `COST_EXPLORER`, `CSV` | `AwsCostExplorerAdapter` |
| Azure | `AZURE` | `COST_MANAGEMENT_EXPORT`, `CSV` | `AzureCostAdapter` |
| GCP | `GCP` | `BILLING_EXPORT`, `CSV` | `GcpBillingAdapter` |

All adapters implement `CloudProviderAdapter` and exchange normalized billing rows with the ingestion service.

## Registering a Cloud Account

1. Authenticate and obtain an access token.
2. Select a tenant with the `X-Organization-Id` header.
3. Create the account:

```http
POST /api/v1/cloud-accounts
Authorization: Bearer <token>
X-Organization-Id: <uuid>
Content-Type: application/json

{
  "provider": "AWS",
  "accountIdentifier": "123456789012",
  "displayName": "Production AWS",
  "accountType": "PRODUCTION",
  "integrationMode": "CSV_IMPORT",
  "secretReference": "arn:aws:secretsmanager:us-east-1:123456789012:secret:cloudcostx",
  "credentialType": "ROLE",
  "externalId": "external-id",
  "scopeDescription": "Payer account, all linked accounts"
}
```

CloudCostX stores **credential references**, not raw secrets. Store actual credentials in your secret manager and register the reference string.

## Credential Handling

- `cloud_credential_references` holds `secret_reference`, `credential_type`, optional `external_id`, and `scope_description`.
- The unique constraint is `(cloud_account_id, secret_reference)`.
- Rotate credentials by registering a new reference and deactivating the old one.

## Provider Adapters

### AWS

`AwsCostExplorerAdapter` uses the AWS SDK v2 (`software.amazon.awssdk`, version 2.28.16) to pull Cost Explorer data. Configure AWS credentials through the standard SDK provider chain (environment, profile, or role). Store the resulting account identifier and secret reference with the account.

### Azure

`AzureCostAdapter` reads from a Cost Management export endpoint. Configure:

- `AZURE_COST_MANAGEMENT_ENDPOINT` — cost management API/export URL.
- `AZURE_API_TOKEN` — bearer token for the endpoint.

### GCP

`GcpBillingAdapter` reads a billing export. Configure:

- `GCP_BILLING_EXPORT_URI` — BigQuery/export URI.
- `GOOGLE_API_TOKEN` — access token for the export.

Adapters return normalized rows; the ingestion service maps them to `billing_records`.

## CSV Import

### Endpoint

```http
POST /api/v1/ingestion/import
Authorization: Bearer <token>
X-Organization-Id: <uuid>
Content-Type: multipart/form-data

file=<billing.csv>
accountId=<cloud-account-uuid>
dataMode=PROVIDER
```

### Required Columns

`CsvBillingParser` requires a date column. Accepted header names:

- `billing_date`
- `date`
- `usage_date`
- `day`

Additional recognized fields include service name, region, amount/cost, currency, usage quantity, usage unit, resource id, and description. Unknown columns are ignored.

### Data Modes

- `PROVIDER` (default) — provider-sourced data.
- Other modes supported by the ingestion service; the value is persisted on `billing_import_jobs` and `billing_records`.

### Import Result

The endpoint returns an `ImportJobDto`. Track status via `ImportJobStatus`:

`PENDING` → `PROCESSING` → `COMPLETED` / `PARTIAL` / `FAILED`.

Row counters: `total_rows`, `imported_rows`, `duplicate_rows`, `failed_rows`. Duplicates are detected by the `(organization_id, external_id)` unique constraint.

## Currency Normalization

`CurrencyService` converts amounts to USD using configured FX rates (`app.fx.*`, default USD). Supported currencies: `USD`, `EUR`, `GBP`, `INR`, `JPY`. Unsupported currencies raise an error, so verify the currency column in your billing export.

## Ingestion Pipeline

```mermaid
sequenceDiagram
    participant Client
    participant API as IngestionController
    participant Svc as BillingImportService
    participant Parser as CsvBillingParser
    participant FX as CurrencyService
    participant DB as PostgreSQL
    participant Kafka
    Client->>API: POST /v1/ingestion/import (file)
    API->>Svc: import(file, accountId, dataMode)
    Svc->>Parser: parse(rows)
    Parser-->>Svc: normalized rows
    Svc->>FX: toUsd(amount, currency)
    FX-->>Svc: amount_usd, exchange_rate
    Svc->>DB: persist billing_records + job counters
    Svc->>Kafka: publish ingestion event
    Svc-->>API: ImportJobDto
    API-->>Client: job status
```

## Idempotency

`billing_import_jobs.idempotency_key` and the `(organization_id, external_id)` constraint prevent duplicate billing rows. Re-importing the same file increments `duplicate_rows` rather than creating duplicates.

## Health Checks

Cloud account health is tracked via `last_health_check_at`, `health_message`, and `status`. Adapters expose a `HealthDto` describing connectivity and credential validity. Status values: `DISCONNECTED`, `CONNECTED`, `DEGRADED`, `ERROR`, `IMPORT_ONLY`.
