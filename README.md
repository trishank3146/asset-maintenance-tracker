# Asset Maintenance Tracker

![CI](https://github.com/trishank3146/asset-maintenance-tracker/actions/workflows/ci.yml/badge.svg)

A full-stack **asset and work-order management** application, the core of a maintenance (CMMS) system. Facility teams register assets such as HVAC units, generators and elevators, plan preventive maintenance, and manage repair work orders through a controlled lifecycle. A dashboard shows overdue work, mean time to repair, and the assets that fail most often.

**Tech stack:** Java 21 · Spring Boot 3 (Web, Data JPA, Validation, Actuator) · Vue.js 3 · PostgreSQL 16 · Flyway · JUnit 5 · Mockito · Testcontainers · Vitest · Docker · OpenShift / Kubernetes · GitHub Actions

## Features

- **Assets:** create, update, retire, reactivate and delete, with unique tags. Search and filter by type, status and text.
- **Work orders:** preventive, corrective and inspection work with Critical, High, Medium and Low priority. The due date defaults from the priority.
- **Lifecycle as a state machine:** OPEN → IN_PROGRESS → COMPLETED, with cancellation and "back to queue". Invalid moves are rejected, and the API tells the UI which actions are allowed next.
- **Business rules:**
  - An urgent corrective job puts its asset UNDER_MAINTENANCE, and the asset goes back to ACTIVE when the last urgent job closes.
  - Retired assets get no new work.
  - Assets with open work can't be retired.
  - Assets with work history can't be deleted.
- **Work queue:** open work first, then by urgency and nearest due date, with an overdue filter.
- **Dashboard:**
  - counts by status and priority
  - overdue work orders
  - **mean time to repair (MTTR)**
  - the top assets by repair count, which are candidates for replacement
- **Validation and errors:** Bean Validation on every request, and consistent JSON errors (400 with field messages, 404, 409 for broken business rules, clean 500).
- **Observability:** Spring Boot Actuator health (liveness and readiness), info, metrics and a **Prometheus** endpoint.
- **Accessible Vue UI:** labels, keyboard navigation, ARIA roles and live messages, and WCAG AA colour contrast.

## Architecture

```
Vue.js 3 SPA (Vite)  ──/api──►  Spring Boot REST API  ──JPA/Hibernate──►  PostgreSQL 16
   AssetsPanel                     AssetController                         assets
   WorkOrdersPanel                 WorkOrderController ─► WorkOrderService  work_orders
   SummaryCards                    ReportController   ─► native SQL         (Flyway migrations)
                                   Actuator (/actuator/health, /prometheus)
```

Packages are organised **by feature** (`asset`, `workorder`, `report`, `common`), each with its controller → service → repository layers. DTOs are Java **records**, so entities are never exposed directly.

## REST API

| Method | Endpoint | Description |
|---|---|---|
| GET | `/api/assets?type=&status=&search=` | List assets with filters |
| GET | `/api/assets/{id}` | One asset, with its open work-order count |
| POST | `/api/assets` | Create an asset → 201 |
| PUT | `/api/assets/{id}` | Update, retire or reactivate |
| DELETE | `/api/assets/{id}` | Delete (only if it has no work history) → 204 |
| GET | `/api/work-orders?status=&priority=&assetId=&overdue=` | Work queue |
| GET | `/api/work-orders/{id}` | One work order |
| POST | `/api/work-orders` | Create → 201 |
| PATCH | `/api/work-orders/{id}/status` | Move to a new status, optionally assigning a technician |
| GET | `/api/reports/summary` | Dashboard figures |
| GET | `/actuator/health`, `/actuator/health/liveness`, `/actuator/health/readiness`, `/actuator/prometheus` | Operations |

## Database

`backend/src/main/resources/db/migration` holds the PostgreSQL schema, applied by **Flyway**. Hibernate only validates it (`ddl-auto=validate`).

- `assets` and `work_orders`, with a foreign key (no cascade, so history is kept), CHECK constraints for every enum and for "completed after created", and indexes for the queue filters.
- The reports use JPQL `GROUP BY` and **PostgreSQL native queries**. MTTR uses `EXTRACT(EPOCH FROM ...)`, and the top assets use `JOIN ... GROUP BY ... ORDER BY ... LIMIT`.

## Testing

```bash
cd backend && mvn verify       # JUnit 5 unit + integration tests (needs Docker for Testcontainers)
cd frontend && npm test        # Vitest unit tests
```

- **Unit tests** (JUnit 5, Mockito, fixed `Clock`):
  - the state machine (`WorkOrderStatusTest`, parameterised)
  - work-order rules (`WorkOrderServiceTest`)
  - asset rules (`AssetServiceTest`)
- **Integration tests** (`ApiIntegrationTest`): the full Spring Boot app with **MockMvc** against a **real PostgreSQL 16 in Docker (Testcontainers)**, including Flyway migrations. They cover:
  - every endpoint
  - validation and error responses
  - the full work-order lifecycle
  - business rules
  - reports
  - Actuator probes
- **Frontend unit tests** (Vitest): due-date labels, status actions and query building.
- **GitHub Actions CI** runs all of the above and builds both Docker images on every push.

User stories and their acceptance criteria, mapped to these tests, are in [`docs/USER_STORIES.md`](docs/USER_STORIES.md).

## Run it

**Everything with Docker:**

```bash
docker compose up --build      # PostgreSQL + Spring Boot (with demo data) + Vue → http://localhost:3000
```

**For development:**

```bash
# 1. PostgreSQL
docker run -d --name pg -e POSTGRES_DB=assettracker -e POSTGRES_USER=assettracker \
  -e POSTGRES_PASSWORD=assettracker -p 5432:5432 postgres:16-alpine

# 2. Backend (Java 21 + Maven)
cd backend
SPRING_PROFILES_ACTIVE=demo mvn spring-boot:run          # http://localhost:8080

# 3. Frontend (Node 20)
cd frontend && npm install && npm run dev                  # http://localhost:5173
```

## Deploying to OpenShift

The `openshift/` folder contains:
- **Deployments** with **rolling updates** (zero unavailable pods), resource requests and limits, and **readiness and liveness probes** on Actuator
- **Services**
- an HTTPS **Route**
- a **ConfigMap** for settings, and a **Secret** for the database password

Both images run as **non-root** with group-0 permissions, as OpenShift requires.

```bash
oc new-project asset-tracker
oc new-app postgresql-persistent -p POSTGRESQL_USER=assettracker \
  -p POSTGRESQL_PASSWORD='<password>' -p POSTGRESQL_DATABASE=assettracker
oc create secret generic asset-tracker-db --from-literal=DB_PASSWORD='<password>'
oc apply -f openshift/configmap.yaml
# build and push the images to the OpenShift registry (oc new-build / oc start-build), then:
oc apply -f openshift/backend.yaml -f openshift/frontend.yaml
oc get route asset-tracker
```

## Project structure

```
asset-maintenance-tracker/
├── backend/
│   ├── pom.xml
│   ├── Dockerfile
│   └── src/
│       ├── main/java/com/trishank/assettracker/
│       │   ├── asset/       # Asset entity, repository, specifications, service, controller, DTOs
│       │   ├── workorder/   # WorkOrder entity, status state machine, rules, controller, DTOs
│       │   ├── report/      # dashboard queries
│       │   ├── common/      # error handling
│       │   └── config/      # Clock bean
│       ├── main/resources/  # application.properties, Flyway migrations, demo data
│       └── test/java/...    # JUnit unit + integration tests
├── frontend/                # Vue 3 + Vite SPA, Vitest tests, Dockerfile, nginx config
├── openshift/               # Deployment, Service, Route, ConfigMap, Secret
├── docs/USER_STORIES.md
├── docker-compose.yml
└── .github/workflows/ci.yml
```

## Possible improvements

- Spring Security with OAuth2 / JWT and roles (manager, technician).
- Scheduled preventive maintenance that creates recurring work orders automatically.
- Publish work-order events to Kafka for other systems (event-driven).
- Pagination for large asset lists.

## Author

**Segu Gopi Trishank**, B.Tech Computer Science, KL University (2027)
GitHub: [trishank3146](https://github.com/trishank3146) · Email: segugopi@gmail.com
