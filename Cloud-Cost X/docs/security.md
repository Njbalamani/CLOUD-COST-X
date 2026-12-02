# Security

CloudCostX uses stateless JWT authentication, rotating refresh tokens, tenant scoping, method-level permissions, CORS, and rate limiting. This document reflects the current security configuration.

## Authentication

- **Access tokens**: signed JWTs carrying `userId`, `orgId`, `roles`, and `superAdmin` claims. Sent as `Authorization: Bearer <token>`.
- **Refresh tokens**: opaque tokens stored hashed in `refresh_tokens` with rotation (`replaced_by_hash`) and revocation (`revoked_at`). Refresh rotates the token.
- **Login**: `POST /api/v1/auth/login` with email and password. Passwords are hashed with BCrypt.
- **Account lockout**: `users.failed_login_attempts` and `locked_until` support lockout after repeated failures.
- **Token TTLs**: configurable; the test profile uses 30-minute access tokens and 7-day refresh tokens. `.env.example` shows 15-minute access tokens and 7-day refresh tokens for local setup.

### JWT Filter

`JwtAuthenticationFilter` runs per request, validates the token, and populates the security context with an `AuthenticatedUser` record:

```java
AuthenticatedUser(userId, email, organizationId, roles, superAdmin)
```

Invalid or expired tokens do not authenticate the request; protected endpoints then return `401`.

## Tenant Isolation

- Tenant selection is via the `X-Organization-Id` header (UUID).
- `TenantService.resolve` verifies that the caller is an active member of the organization.
- Super admins (`super_admin = TRUE`) bypass the membership check.
- Non-members receive `403`. All tenant-scoped queries are filtered by `organization_id`.

## Authorization (RBAC)

Method-level `@PreAuthorize` checks require a `Permission`. Platform roles map to permissions via `RolePermissions`.

### Roles

`SUPER_ADMIN`, `ORG_ADMIN`, `FINOPS_MANAGER`, `CLOUD_ARCHITECT`, `FINANCE_ANALYST`, `DEVOPS_ENGINEER`, `DEPARTMENT_MANAGER`, `AUDITOR`, `VIEWER`.

`SUPER_ADMIN` receives every permission.

### Permission Matrix

| Permission | ORG_ADMIN | FINOPS_MGR | CLOUD_ARCH | FINANCE_ANALYST | DEVOPS | DEPT_MGR | AUDITOR | VIEWER |
| --- | :-: | :-: | :-: | :-: | :-: | :-: | :-: | :-: |
| ORG_READ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| ORG_WRITE | ✓ | | | | | | | |
| USER_READ | ✓ | ✓ | ✓ | | | ✓ | ✓ | |
| USER_WRITE | ✓ | | | | | | | |
| ACCOUNT_READ | ✓ | ✓ | ✓ | ✓ | ✓ | | ✓ | ✓ |
| ACCOUNT_WRITE | ✓ | ✓ | ✓ | | | | | |
| RESOURCE_READ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| RESOURCE_WRITE | ✓ | ✓ | ✓ | | ✓ | | | |
| COST_READ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| COST_WRITE | ✓ | ✓ | | ✓ | | | | |
| BUDGET_READ | ✓ | ✓ | | ✓ | | ✓ | ✓ | ✓ |
| BUDGET_WRITE | ✓ | ✓ | | ✓ | | ✓ | | |
| BUDGET_APPROVE | ✓ | ✓ | | | | | | |
| ANOMALY_READ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| ANOMALY_WRITE | ✓ | ✓ | | | | | | |
| FORECAST_READ | ✓ | ✓ | ✓ | ✓ | | ✓ | ✓ | ✓ |
| FORECAST_WRITE | ✓ | ✓ | | ✓ | | | | |
| RECOMMENDATION_READ | ✓ | ✓ | ✓ | | ✓ | | ✓ | ✓ |
| RECOMMENDATION_APPROVE | ✓ | ✓ | | | | | | |
| REPORT_READ | ✓ | ✓ | ✓ | ✓ | | ✓ | ✓ | ✓ |
| REPORT_WRITE | ✓ | ✓ | | ✓ | | | | |
| NOTIFICATION_READ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | | ✓ |
| AUDIT_READ | ✓ | | | | | | ✓ | |
| SETTINGS_WRITE | ✓ | | | | | | | |
| ALLOCATION_READ | Y | Y | Y | Y | Y | Y | Y | Y |
| ALLOCATION_WRITE | Y | Y | Y | Y | | | | |
| CHARGEBACK_READ | Y | Y | Y | Y | | Y | Y | Y |
| CHARGEBACK_WRITE | Y | Y | | Y | | | | |
| EXPORT_READ | Y | Y | Y | Y | Y | Y | Y | Y |
| EXPORT_WRITE | Y | Y | | Y | | | | |
| SAVED_VIEW_READ | Y | Y | Y | Y | Y | Y | Y | Y |
| SAVED_VIEW_WRITE | Y | Y | Y | Y | Y | Y | | |
| REPORT_SCHEDULE_READ | Y | Y | | Y | | Y | Y | |
| REPORT_SCHEDULE_WRITE | Y | Y | | Y | | | | |

## Rate Limiting

`RateLimitFilter` applies a per-IP, per-minute limit configured by `app.rate-limit.max-requests-per-minute` (test profile uses `10000`). Exceeding the limit returns `429 Too Many Requests` with a `Retry-After` header. The `/auth/` paths are excluded from rate limiting.

## CORS

CORS origins are configured by `app.cors-origins` (e.g. `http://localhost:3000` in `.env.example`). Only the configured origins are allowed.

## Password and Credential Handling

- Passwords are hashed with `BCryptPasswordEncoder`.
- Cloud provider credentials are stored as **references** (`cloud_credential_references.secret_reference`), not raw secrets. Keep actual secrets in a secret manager.
- Never commit real secrets; `.env.example` contains placeholders only.

## Audit Logging

Security-relevant actions are recorded in `audit_logs` with `organization_id`, `user_id`, `user_email`, `action`, `entity_type`, `entity_id`, `details`, and `ip_address`. Audit data is exposed read-only through `GET /api/v1/audit/logs` and `/export.csv` (`AUDIT_READ`).

## Real-Time Channel

STOMP over SockJS is available at `/ws`. Allowed origins follow the WebSocket configuration in `application.yml`. Broker destinations: `/topic`, `/queue`; application prefixes: `/app`, `/user`.

## Production Checklist

- Replace the development JWT secret with a 32+ byte secret from a secret manager.
- Set `app.demo-data` to `false`.
- Use HTTPS and a restrictive `app.cors-origins`.
- Store provider credentials in a secret manager and register only references.
- Disable unused Actuator endpoints or protect them at the network edge.
