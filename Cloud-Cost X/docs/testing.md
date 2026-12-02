# Testing

The backend test suite uses Spring Boot tests against an in-memory H2 database configured in PostgreSQL compatibility mode. API tests live under `backend/src/test/java/com/cloudcostx/api`; focused unit tests live alongside the code they exercise.

## Running Tests

From `backend/`:

```powershell
.\mvnw.cmd test
```

Run a single class:

```powershell
.\mvnw.cmd test -Dtest=AuthFlowTest
```

## Test Configuration

`src/test/resources/application-test.yml` overrides the runtime configuration:

- **Database**: H2 in-memory (`jdbc:h2:mem:cloudcostx-test;MODE=PostgreSQL`), `ddl-auto: create-drop`.
- **Flyway**: disabled (Hibernate creates the schema for tests).
- **Demo data**: disabled (`app.demo-data: false`).
- **Report scheduler**: disabled (`app.report-scheduler.enabled: false`) so cron execution does not run during tests.
- **Kafka**: listener auto-startup off, admin auto-create off, short producer timeouts (500 ms) so tests do not block on a broker.
- **Redis**: `localhost:6379` with a 200 ms timeout.
- **Context path**: `/api`.
- **Rate limiting**: `max-requests-per-minute: 10000` so tests are not throttled.
- **Anomaly detection**: `lookback-days: 14`, `sigma-threshold: 2.5`, `min-absolute-deviation: 10`, `min-percent-deviation: 40`.
- **Forecast**: `historical-months: 12`.
- **JWT**: a fixed test secret; 30-minute access tokens; 7-day refresh tokens.

## Test Classes

| Class | Area |
| --- | --- |
| `AbstractApiTest` | Shared test support (setup, HTTP client, fixtures) |
| `AuthFlowTest` | Login, token handling, and authentication flow |
| `TenantIsolationTest` | `X-Organization-Id` scoping and membership enforcement |
| `AnalyticsApiTest` | Summary and breakdown endpoints |
| `BudgetApiTest` | Budget creation, approval, consumption, alerts |
| `AnomalyAndForecastApiTest` | Anomaly detection and forecasting |
| `CloudAccountApiTest` | Cloud account registration and provider integration |
| `FeaturePackApiTest` | Allocation, chargeback, schedules, exports, and saved views |
| `FeaturePackIsolationTest` | Cross-tenant isolation and shared saved-view visibility |
| `ScheduledReportMailerTest` | Email attachment delivery for scheduled reports |

## Testing Strategy

- **Integration-style API tests**: classes drive the real HTTP layer and Spring context (MockMvc-style or `TestRestTemplate`-style through the shared base), exercising controllers, services, and repositories together.
- **Isolation**: each test uses a fresh in-memory schema (`create-drop`) so state does not leak.
- **No external dependencies**: Kafka and Redis are neutralized so the suite runs without infrastructure.

## Notes

- `testcontainers` (1.20.4) is declared in `pom.xml`, but the committed test profile uses H2. If you introduce Testcontainers-based tests, they will require a running Docker daemon.
- Keep provider credentials out of tests; use synthetic fixtures.
- When adding tests for tenant-scoped endpoints, always set `X-Organization-Id` and assert that cross-tenant access is rejected.

## Frontend

The frontend is verified by a production build (TypeScript compilation plus Vite bundling):

```powershell
npm.cmd run build
```

There is currently no frontend test runner configured.
