# Cloud-Cost X

Enterprise cloud cost intelligence and FinOps management platform.

Cloud-Cost X unifies billing ingestion, cost analytics, anomaly detection, forecasting, budgets, cost allocation, chargeback, exports, optimization, reporting, and governance in one multi-tenant application. The backend is Spring Boot 3.3.5 on Java 21; the frontend is React 18 with TypeScript and Vite.

## Table of Contents

- [Why Cloud-Cost X](#why-cloud-cost-x)
- [Capability Map](#capability-map)
- [Architecture](#architecture)
- [Runtime Flow](#runtime-flow)
- [Technology Stack](#technology-stack)
- [Requirements](#requirements)
- [Installation and Commands](#installation-and-commands)
- [Configuration](#configuration)
- [Demo Data](#demo-data)
- [Verification](#verification)
- [Project Structure](#project-structure)
- [Documentation](#documentation)
- [License](#license)

## Why Cloud-Cost X

Finance and engineering teams need one place to answer:

- Where is cloud spend going?
- Which teams, projects, departments, and cost centers own it?
- What changed unexpectedly?
- What will next month cost?
- Which savings opportunities should be approved?
- Who received the latest chargeback statement or scheduled report?

Cloud-Cost X provides the data model, APIs, workflows, and UI to answer those questions with organization-scoped access control.

## Capability Map

```mermaid
flowchart LR
    subgraph INGEST[Data Ingestion]
        CSV[CSV Import]
        ADP[Provider Adapters]
        NORM[Currency Normalization]
    end

    subgraph INTELLIGENCE[Cost Intelligence]
        DASH[Executive Dashboard]
        ANA[Analytics]
        ANO[Anomaly Detection]
        FRC[Forecasting]
        OPT[Optimization]
    end

    subgraph CONTROL[Financial Control]
        BUD[Budgets and Alerts]
        ALL[Allocation Rules]
        CHB[Chargeback / Showback]
        REP[Reports]
    end

    subgraph OPS[FinOps Operations]
        SCH[Scheduled Reports]
        EXP[Export Center]
        SAV[Saved Views]
        NOT[Notifications]
    end

    CSV --> NORM
    ADP --> NORM
    NORM --> DASH
    NORM --> ANA
    NORM --> ANO
    NORM --> FRC
    NORM --> OPT
    NORM --> ALL
    ALL --> CHB
    BUD --> NOT
    SCH --> REP
    EXP --> REP
    SAV --> ANA
```

```mermaid
pie showData
    title Platform Capability Areas
    "Cost visibility" : 5
    "Financial governance" : 5
    "FinOps operations" : 4
    "Platform services" : 4
```

## Architecture

```mermaid
flowchart LR
    U[Web User] --> FE[React + Vite Frontend]
    FE -->|REST /api/v1| API[Spring Boot API]
    API -->|JWT + tenant header| SEC[Security and RBAC]
    SEC --> SVC[Feature Services]
    SVC --> DB[(PostgreSQL)]
    SVC --> KF[(Kafka)]
    SVC --> RD[(Redis)]
    SVC --> OUT[SMTP]
    SVC --> CLOUD[AWS / Azure / GCP]
    SVC --> WS[STOMP WebSocket]
    WS --> FE
    PR[Prometheus] -->|scrape actuator| API
    GF[Grafana] --> PR
```

The backend uses feature packages under `com.cloudcostx`, each with controllers, services, repositories, domain entities, and DTOs. Flyway manages schema migrations, JPA auditing records changes, Spring Scheduling runs budget and report jobs, and Spring Async handles background work.

## Runtime Flow

```mermaid
sequenceDiagram
    participant User
    participant Frontend
    participant API
    participant Security
    participant Service
    participant Database

    User->>Frontend: Sign in or select organization
    Frontend->>API: POST /api/v1/auth/login
    API->>Security: Validate credentials and issue JWT
    Security-->>API: Access and refresh tokens
    API-->>Frontend: Token response
    Frontend->>API: Request with Bearer token and X-Organization-Id
    API->>Security: Authenticate, resolve tenant, check permission
    Security->>Database: Verify organization membership
    API->>Service: Execute requested operation
    Service->>Database: Read or write tenant-scoped records
    Service-->>API: DTO response
    API-->>Frontend: JSON result
```

```mermaid
flowchart TB
    START[Billing Data] --> PARSE[Parse and Normalize]
    PARSE --> STORE[(Billing Records)]
    STORE --> METRICS[Aggregate Cost Metrics]
    METRICS --> VIEW[Dashboard and Analytics]
    METRICS --> DETECT[Anomaly Detection]
    METRICS --> FORECAST[Forecast Generation]
    METRICS --> ALLOCATE[Allocation Rules]
    ALLOCATE --> CHARGEBACK[Chargeback Statements]
    DETECT --> ALERTS[Notifications]
    FORECAST --> VIEW
    CHARGEBACK --> EXPORT[CSV / JSON / XLS Exports]
```

## Technology Stack

| Layer | Technology |
| --- | --- |
| Backend | Java 21, Spring Boot 3.3.5, Spring Security, Spring Data JPA, Flyway, Kafka, Redis, WebSocket, Actuator |
| Frontend | React 18, TypeScript, Vite 5, Axios, React Router, Recharts |
| Database | PostgreSQL 16 in Docker; H2 file database in the `local` profile |
| Observability | Prometheus, Grafana, Spring Boot Actuator |
| Packaging | Maven wrapper, npm scripts, Dockerfiles, Docker Compose |
| Testing | JUnit 5, Spring Boot Test, H2 in-memory test profile |

## Requirements

| Requirement | Version | Needed For |
| --- | --- | --- |
| Java JDK | 21 | Backend build and runtime |
| Node.js | 18+ | Frontend build and dev server |
| npm | Bundled with Node.js | Frontend dependencies and scripts |
| Docker + Compose | Current stable release | Full multi-service local stack |
| PostgreSQL | 16 | Production-style profile |
| Redis | 7 | Cache/session helper service |
| Kafka | 3.7 | Asynchronous ingestion events |

The Maven wrapper is included, so a separate Maven installation is not required.

## Installation and Commands

### 1. Clone and enter the project

```powershell
git clone https://github.com/Njbalamani/CLOUD-COST-X.git
cd "CLOUD-COST-X/Cloud-Cost X"
```

```bash
git clone https://github.com/Njbalamani/CLOUD-COST-X.git
cd "CLOUD-COST-X/Cloud-Cost X"
```

### 2. Install frontend dependencies

```powershell
cd frontend
npm install
cd ..
```

```bash
cd frontend
npm install
cd ..
```

### 3. Run tests and builds

```powershell
# Backend tests
cd backend
.\mvnw.cmd -B test
cd ..

# Frontend production build
cd frontend
npm run build
cd ..
```

```bash
# Backend tests
cd backend
./mvnw -B test
cd ..

# Frontend production build
cd frontend
npm run build
cd ..
```

### 4A. Run the full stack with Docker Compose

```powershell
copy .env.example .env
docker compose -f infrastructure\docker-compose.yml --env-file .env up --build
```

```bash
cp .env.example .env
docker compose -f infrastructure/docker-compose.yml --env-file .env up --build
```

Services:

| Service | URL |
| --- | --- |
| Frontend | http://localhost:3000 |
| Backend API and Actuator | http://localhost:8080/api |
| Prometheus | http://localhost:9090 |
| Grafana | http://localhost:3001 |

Stop the stack:

```powershell
docker compose -f infrastructure\docker-compose.yml down
```

### 4B. Run locally without Docker

The `local` profile uses a file-based H2 database in PostgreSQL compatibility mode and does not require Kafka or Redis health dependencies.

```powershell
cd backend
$env:SPRING_PROFILES_ACTIVE = 'local'
$env:DEMO_DATA = 'true'
.\mvnw.cmd -B -DskipTests spring-boot:run
```

```bash
cd backend
SPRING_PROFILES_ACTIVE=local DEMO_DATA=true ./mvnw -B -DskipTests spring-boot:run
```

In a second terminal, start the frontend dev server:

```powershell
cd frontend
npm run dev
```

```bash
cd frontend
npm run dev
```

The Vite dev server runs at http://localhost:5173 and proxies `/api` to http://localhost:8080. Backend health check: http://localhost:8080/api/actuator/health.

## Configuration

Copy `.env.example` to `.env` for Docker Compose and replace all example secrets before any shared deployment.

| Variable | Purpose | Example |
| --- | --- | --- |
| `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` | Database credentials | `cloudcostx` / `cloudcostx` / `change_me_postgres` |
| `JWT_SECRET` | JWT signing secret; use 32+ characters | replace before deployment |
| `JWT_ACCESS_TTL_MINUTES`, `JWT_REFRESH_TTL_DAYS` | Token lifetimes | `15`, `7` |
| `APP_CORS_ORIGINS` | Allowed browser origins | `http://localhost:3000` |
| `SPRING_PROFILES_ACTIVE` | Spring profile | `dev` or `local` |
| `DEMO_DATA` | Seed synthetic demo organization | `false` in production |
| `SPRING_MAIL_HOST`, `SPRING_MAIL_PORT` | SMTP for scheduled reports | optional |
| `MAIL_FROM` | Scheduled report sender | `no-reply@cloudcostx.local` |
| `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`, `AWS_REGION` | AWS adapter | optional |
| `AZURE_TENANT_ID`, `AZURE_CLIENT_ID`, `AZURE_CLIENT_SECRET` | Azure adapter | optional |
| `GCP_PROJECT_ID`, `GCP_CREDENTIALS_PATH` | GCP adapter | optional |

Never commit `.env`, real credentials, or provider tokens. Application secrets should come from a secret manager in production.

## Demo Data

Set `DEMO_DATA=true` before starting the backend in the `local` profile. The seeder creates a synthetic organization with:

- User: `demo@cloudcostx.local`
- Password: `Demo@12345`
- Synthetic cloud accounts, resources, billing records, budgets, anomalies, forecasts, optimizations, dashboards, and saved views

Demo records are marked as synthetic and are not intended for production use.

## Verification

The current source has been verified with:

```text
Backend:  24 tests, 0 failures, 0 errors
Frontend: tsc -b && vite build succeeded
```

Run them with the commands in [Run tests and builds](#3-run-tests-and-builds).

## Project Structure

```text
Cloud-Cost X/
├── backend/                 Spring Boot application
│   ├── src/main/java/       Feature packages, security, configuration
│   ├── src/main/resources/  Application profiles and migrations
│   └── src/test/java/       API, tenant isolation, and mailer tests
├── frontend/                React application
│   ├── src/components/      Layout, state, icons, saved views
│   ├── src/pages/           Dashboard and feature pages
│   └── src/styles/          Design system and responsive styles
├── docs/                    Architecture, API, security, and guides
├── infrastructure/          Dockerfiles, Compose, Prometheus, Grafana
├── .env.example             Environment template
└── README.md                This guide
```

## Documentation

- [Architecture](docs/architecture.md)
- [Entity relationship diagram](docs/er-diagram.md)
- [API reference](docs/api-reference.md)
- [Integration guide](docs/integration-guide.md)
- [Security](docs/security.md)
- [User guide](docs/user-guide.md)
- [Deployment](docs/deployment.md)
- [Demo data](docs/demo-data.md)
- [Testing](docs/testing.md)

## License

MIT. Copyright (c) 2026 N J Bala Manikantan. See [LICENSE](../LICENSE).
