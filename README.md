# Cloud-Cost X

Enterprise cloud cost intelligence and FinOps management platform.

Cloud-Cost X is a multi-tenant application for ingesting billing data, analyzing cloud spend, detecting anomalies, forecasting costs, governing budgets, allocating spend, generating chargeback statements, and delivering scheduled reports. This repository is the project home; the complete application is maintained in [`Cloud-Cost X/`](Cloud-Cost%20X/README.md).

## Repository Layout

| Path | Purpose |
| --- | --- |
| [`Cloud-Cost X/`](Cloud-Cost%20X/README.md) | Full Spring Boot backend, React frontend, documentation, and deployment assets |
| [`LICENSE`](LICENSE) | MIT license, copyright N J Bala Manikantan |
| [`Cloud-Cost X/docs`](Cloud-Cost%20X/docs) | Architecture, ER diagram, API reference, security, integration, deployment, testing, and user guides |

## Highlights

- Multi-tenant JWT authentication with organization-scoped requests and RBAC permissions
- Billing CSV imports, cloud provider adapters, and normalized cost records
- Executive dashboard, cost analytics, saved views, and interactive Recharts visualizations
- Budgets, alerts, anomaly detection, forecasts, and optimization recommendations
- Cost allocation rules, chargeback/showback statements, exports, and scheduled reports
- Docker Compose stack with PostgreSQL, Redis, Kafka, Prometheus, and Grafana
- Local H2 profile for running the API and frontend without container infrastructure

## Architecture at a Glance

```mermaid
flowchart LR
    U[FinOps User] --> FE[React + Vite Frontend]
    FE -->|JWT + X-Organization-Id| API[Spring Boot REST API]
    API --> DB[(PostgreSQL + Flyway)]
    API --> KF[(Kafka)]
    API --> RD[(Redis)]
    API --> WS[STOMP WebSocket]
    WS --> FE
    API --> EXT[AWS / Azure / GCP Cost APIs]
    API --> MAIL[SMTP for Scheduled Reports]
    PR[Prometheus] -->|scrape| API
    GF[Grafana] --> PR
```

## Delivery Flow

```mermaid
flowchart TB
    SRC[Source in Cloud-Cost X] --> TEST[Backend Tests + Frontend Build]
    TEST --> IMG[Docker Images]
    IMG --> STACK[Docker Compose Stack]
    STACK --> HEALTH[Actuator Health Checks]
    HEALTH --> APP[Application Available]
```

## Quick Start

Requirements: Java 21, Node.js 18+, npm, and optionally Docker with Compose. The Maven wrapper supplies Maven.

```powershell
# From the repository root
cd "Cloud-Cost X"

# Backend verification
cd backend
.\mvnw.cmd -B test
cd ..

# Frontend verification
cd frontend
npm install
npm run build
cd ..

# Full local stack (requires Docker)
docker compose -f infrastructure\docker-compose.yml --env-file .env.example up --build
```

For a no-Docker local run and additional commands, see the [project README](Cloud-Cost%20X/README.md) and [deployment guide](Cloud-Cost%20X/docs/deployment.md).

## Demo Access

When demo data is enabled, sign in with `demo@cloudcostx.local` / `Demo@12345`. Demo data is synthetic and intended only for local evaluation.

## Documentation

- [Project README](Cloud-Cost%20X/README.md)
- [Architecture](Cloud-Cost%20X/docs/architecture.md)
- [Entity relationship diagram](Cloud-Cost%20X/docs/er-diagram.md)
- [API reference](Cloud-Cost%20X/docs/api-reference.md)
- [Integration guide](Cloud-Cost%20X/docs/integration-guide.md)
- [Security](Cloud-Cost%20X/docs/security.md)
- [User guide](Cloud-Cost%20X/docs/user-guide.md)
- [Deployment](Cloud-Cost%20X/docs/deployment.md)
- [Demo data](Cloud-Cost%20X/docs/demo-data.md)
- [Testing](Cloud-Cost%20X/docs/testing.md)

## License

MIT. Copyright (c) 2026 N J Bala Manikantan. See [LICENSE](LICENSE).
