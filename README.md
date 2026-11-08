# EMR Bridge

A healthcare data platform that ingests synthetic EMR data, converts it to **HL7 FHIR R4** through an event-driven Kafka pipeline, loads a star-schema analytics warehouse, and exposes clinical insights in an Angular dashboard — deployed on **GKE Autopilot**.

> **Data disclaimer:** All patient records come from [Synthea](https://synthetichealth.github.io/synthea/) and are entirely synthetic. This repository contains **no real PHI/PII**.

---

## Links

| | |
| --- | --- |
| **Live demo** | [http://8.232.144.102](http://8.232.144.102) *(GCE Ingress IP; may be scaled down to control cost)* |
| **GitHub** | [github.com/Jang-Eun-Ji/emrbridge](https://github.com/Jang-Eun-Ji/emrbridge) |

---

## Screenshots

<img width="1710" alt="EMR Bridge dashboard" src="https://github.com/user-attachments/assets/ac38d8f9-db51-4a19-9149-71d24451261d" />

| Route | Purpose |
| --- | --- |
| `/dashboard` | Clinical statistics overview |
| `/patients`, `/patients/:id` | Patient search and detail |
| `/conditions` | Condition / disease analysis |
| `/pipeline` | End-to-end processing status |
| `/login` | JWT sign-in |

---

## System architecture

```mermaid
flowchart TB
  UI[Angular UI · nginx] -->|/api| API[Spring Boot]

  API --> EMR[(Cloud SQL · EMR)]
  API --> AN[(Cloud SQL · Analytics)]
  API --> HAPI[HAPI FHIR Server]
  HAPI --> HAPIDB[(Cloud SQL · HAPI)]

  API -->|publish| K[Kafka]
  K -->|convert · persist · history| API

  subgraph GKE["GKE Autopilot · asia-northeast3"]
    UI
    API
    HAPI
    K
  end

  subgraph GCP["GCP"]
    GKE
    SQL[(Cloud SQL Postgres 16)]
    AR[(Artifact Registry)]
    SM[(Secret Manager)]
  end

  EMR -.-> SQL
  AN -.-> SQL
  HAPIDB -.-> SQL
```

**Backend modules**

| Module | Role |
| --- | --- |
| `feature/emr` | Synthea CSV import; publishes `emr.<resource>.created` |
| `feature/fhir` | Domain → FHIR R4 converters & sync upload APIs |
| `feature/kafka` | Topics, producers, convert / persist / history consumers |
| `feature/analytics` | FHIR → star-schema ETL, conversion history, pipeline status |
| `feature/auth` | JWT login; admin vs hospital-scoped access |

---

## Features

- **Event-driven FHIR lane** — EMR writes publish to Kafka; consumers convert to FHIR R4, persist to HAPI, and record history
- **Multi-database design** — EMR, HAPI, and Analytics databases on one Cloud SQL instance (three local Postgres services in Docker Compose)
- **Analytics warehouse** — star schema (visits fact + patient / disease / region / time / hospital dimensions)
- **Clinical dashboards** — demographics, regions, monthly visits, top conditions, patient list/detail, pipeline status
- **JWT authentication** — role-based access (admin vs hospital-scoped users)
- **Long-running jobs on GKE** — GCE `BackendConfig` + nginx timeouts support CSV import and ETL beyond the default 30s Ingress limit
- **Production deploy path** — Terraform-provisioned GCP infra, keyless GitHub Actions → Artifact Registry → GKE rollout

---

## Tech stack

| Area | Technology |
| --- | --- |
| Backend | Java 21, Spring Boot, Spring Data JPA, Spring Batch, Spring Kafka, Flyway |
| Frontend | Angular, Angular Material, ECharts |
| Healthcare interoperability | HL7 FHIR R4, HAPI FHIR |
| Database | PostgreSQL 16, Cloud SQL |
| Messaging | Apache Kafka (KRaft) |
| Container | Docker |
| Orchestration | Kubernetes, GKE Autopilot |
| Infrastructure as Code | Terraform |
| CI/CD | GitHub Actions |
| Container registry | Artifact Registry |
| Cloud | Google Cloud Platform (`asia-northeast3`) |
| Secrets | Secret Manager |
| Authentication | JWT, Workload Identity Federation |

---

## Infrastructure & deployment

Provisioned with Terraform under `infra/`:

| Resource | Detail |
| --- | --- |
| GKE Autopilot | Cluster `emrbridge`, private nodes, public control plane |
| Cloud SQL | Postgres 16, private IP, databases `emrbridge` / `hapi` / `analytics` |
| Artifact Registry | `asia-northeast3-docker.pkg.dev/emrbridge/emrbridge` |
| Secret Manager | DB passwords + JWT secret → synced to K8s Secrets |
| Networking | VPC, subnet, Cloud SQL private service connection |
| IAM | GitHub Actions SA via Workload Identity Federation (no JSON keys) |

**In-cluster workloads** (`k8s/` via Kustomize): frontend (nginx), backend, HAPI FHIR, Kafka, GCE Ingress, and a `BackendConfig` with a 3600s timeout for long API calls.

**Deploy trigger:** push to `main` (or manual `workflow_dispatch`) runs `.github/workflows/deploy.yml` — WIF auth → build/push `linux/amd64` images → sync secrets → `kubectl apply -k` → roll out `:sha` tags.

Helper scripts:

```bash
./scripts/build-and-push.sh   # local image build → Artifact Registry
./scripts/sync-secrets.sh     # Secret Manager → K8s Secret
./scripts/run-import.sh       # trigger CSV import inside the cluster
```

---

## Getting started

### Prerequisites

- Docker & Docker Compose
- Java 21
- Node.js 22+ (see `frontend/.nvmrc`)

### 1. Start infrastructure

```bash
docker compose up -d emr-db fhir-db analytics-db hapi-fhir kafka
```

| Service | Host port |
| --- | --- |
| EMR Postgres | `5432` |
| FHIR Postgres | `5433` |
| Analytics Postgres | `5434` |
| HAPI FHIR | `8081` |
| Kafka | `9092` |

Local DB credentials are **development defaults only** (see `docker-compose.yml` / `application.yml`). Do not reuse them outside local demos.

### 2. Run the backend

```bash
cd backend
./gradlew bootRun
```

- API: `http://localhost:8080`
- OpenAPI UI: `http://localhost:8080/swagger-ui.html`

### 3. Run the frontend

```bash
cd frontend
nvm use   # optional
npm install
npm start
```

UI: `http://localhost:4200` — `/api` is proxied to the backend.

### Typical demo flow

1. Import Synthea CSV → EMR (`POST /api/emr/import/import/all`) — publishes `emr.<type>.created`
2. Consumers convert → persist to HAPI → write conversion history
3. Inspect history / Pipeline UI (`GET /api/analytics/conversion-history`)
4. (Optional) Re-publish: `POST /api/emr/pipeline/publish-clinical`
5. (Optional) Sync bulk FHIR upload: `POST /api/fhir/upload/all`
6. Run analytics ETL (`POST /api/analytics/etl/run`)
7. Explore Dashboard, Patients, Conditions, and Pipeline in the UI

### Repository layout

```text
emrbridge/
├── backend/          Spring Boot API, Kafka consumers, ETL
├── frontend/         Angular SPA (nginx in production image)
├── infra/            Terraform (GKE, Cloud SQL, AR, WIF, secrets)
├── k8s/              Kubernetes manifests (Kustomize)
├── scripts/          build-and-push, sync-secrets, run-import
├── docker-compose.yml
└── .github/workflows/deploy.yml
```

### Production environment

| Variable / secret | Source |
| --- | --- |
| DB URLs & Kafka / FHIR endpoints | `k8s/configmap.yaml` |
| DB passwords, JWT secret | Secret Manager → `scripts/sync-secrets.sh` |
| Spring profile | `SPRING_PROFILES_ACTIVE=prod` (`application-prod.yml`) |

GitHub Actions secrets (from Terraform outputs):

```bash
./scripts/print-github-secrets.sh
# GCP_SERVICE_ACCOUNT
# GCP_WORKLOAD_IDENTITY_PROVIDER
```

---

## Security & privacy

- **Synthetic data only** — Synthea-generated patients, encounters, and conditions
- **Local credentials** — Postgres passwords and the default JWT secret are for local development; override via env / Secret Manager in any non-local environment
- **No long-lived GCP keys in CI** — GitHub Actions authenticates with Workload Identity Federation
