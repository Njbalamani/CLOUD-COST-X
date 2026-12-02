# Deployment

Cloud-Cost X can run as a full Docker Compose stack or locally without containers by using the `local` Spring profile.

## Prerequisites

- **Java 21** for the backend build and runtime.
- **Node.js 18+** and npm for the frontend.
- **Docker with Compose** for the full stack.
- For a manual production-style run: PostgreSQL, Redis, and Kafka reachable at the configured addresses.

The Maven wrapper is committed under `backend/.mvn/wrapper`, so Maven does not need to be installed separately.

## Docker Compose Stack

The Compose file starts PostgreSQL, Redis, Kafka, the Spring Boot backend, the React frontend behind Nginx, Prometheus, and Grafana.

```powershell
copy .env.example .env
docker compose -f infrastructure\docker-compose.yml --env-file .env up --build
```

```bash
cp .env.example .env
docker compose -f infrastructure/docker-compose.yml --env-file .env up --build
```

| Service | URL |
| --- | --- |
| Frontend | http://localhost:3000 |
| Backend API and Actuator | http://localhost:8080/api |
| Prometheus | http://localhost:9090 |
| Grafana | http://localhost:3001 |

Stop and remove containers:

```bash
docker compose -f infrastructure/docker-compose.yml down
```

Use `down -v` to also remove persisted database and monitoring volumes.

## Local Run Without Docker

The `local` profile uses a file-based H2 database in PostgreSQL compatibility mode, disables external health dependencies, and seeds the provider catalog. No PostgreSQL, Redis, or Kafka service is required.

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
npm install
npm run dev
```

```bash
cd frontend
npm install
npm run dev
```

- Frontend: http://localhost:5173
- Backend: http://localhost:8080/api
- Health: http://localhost:8080/api/actuator/health
- H2 data file: `backend/.local/`

## Environment Variables

Copy `.env.example` to `.env` for Docker Compose. Replace every example secret before deployment.

| Variable | Purpose | Example |
| --- | --- | --- |
| `POSTGRES_DB` / `POSTGRES_USER` / `POSTGRES_PASSWORD` | Database | `cloudcostx` / `cloudcostx` / `change_me_postgres` |
| `POSTGRES_PORT` | Database port | `5432` |
| `REDIS_PORT` | Redis port | `6379` |
| `KAFKA_BOOTSTRAP_SERVERS` / `KAFKA_PORT` | Kafka | `kafka:9092` / `9092` |
| `BACKEND_PORT` / `FRONTEND_PORT` | Published app ports | `8080` / `3000` |
| `JWT_SECRET` | Signing key; 32+ characters | dev-only placeholder |
| `JWT_ACCESS_TTL_MINUTES` / `JWT_REFRESH_TTL_DAYS` | Token lifetimes | `15` / `7` |
| `APP_CORS_ORIGINS` | Allowed frontend origins | `http://localhost:3000` |
| `SPRING_PROFILES_ACTIVE` | Active Spring profile | `dev` or `local` |
| `DEMO_DATA` | Seed synthetic demo data | `false` in production |
| `SPRING_MAIL_HOST` / `SPRING_MAIL_PORT` | SMTP for scheduled report email | optional |
| `SPRING_MAIL_USERNAME` / `SPRING_MAIL_PASSWORD` | SMTP credentials | optional |
| `MAIL_FROM` | Scheduled report sender | `no-reply@cloudcostx.local` |
| `AWS_ACCESS_KEY_ID` / `AWS_SECRET_ACCESS_KEY` / `AWS_REGION` | AWS adapter | optional |
| `AZURE_TENANT_ID` / `AZURE_CLIENT_ID` / `AZURE_CLIENT_SECRET` | Azure adapter | optional |
| `GCP_PROJECT_ID` / `GCP_CREDENTIALS_PATH` | GCP adapter | optional |

Provider-specific adapter overrides:

- `AZURE_COST_MANAGEMENT_ENDPOINT`, `AZURE_API_TOKEN`
- `GCP_BILLING_EXPORT_URI`, `GOOGLE_API_TOKEN`

Never commit `.env`, real credentials, or provider tokens.

## Database

- The production-style backend profile uses PostgreSQL and validates the schema (`spring.jpa.hibernate.ddl-auto: validate`).
- Flyway runs automatically at startup.
- The `local` profile uses H2 with PostgreSQL compatibility and is intended for local development only.

## Build and Test

```powershell
cd backend
.\mvnw.cmd -B test
.\mvnw.cmd -B clean package
cd ..\frontend
npm install
npm run build
```

```bash
cd backend
./mvnw -B test
./mvnw -B clean package
cd ../frontend
npm install
npm run build
```

## Health and Observability

- Health: `/api/actuator/health`
- Metrics: `/api/actuator/metrics`
- Prometheus: `/api/actuator/prometheus`
- Grafana dashboards are provisioned under `infrastructure/grafana`.

## Production Notes

- Run behind HTTPS with a restrictive `APP_CORS_ORIGINS`.
- Supply secrets from a secret manager; store only credential references in CloudCostX.
- Use managed PostgreSQL, Kafka, and Redis instances.
- Keep `DEMO_DATA=false` outside local evaluation.
- Configure SMTP only when scheduled report email delivery is required.
