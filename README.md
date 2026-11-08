# EMR Bridge

A full-stack healthcare data pipeline that imports synthetic EMR data, converts it to **HL7 FHIR R4** via **Apache Kafka**, loads a star-schema analytics warehouse, and exposes clinical insights through an Angular dashboard.

This is a portfolio project that demonstrates healthcare interoperability (FHIR-based data exchange), event-driven integration with Kafka, multi-database backend design, and modern full-stack engineering, with a focus on scenarios relevant to hospital analytics.

> **Data disclaimer:** All patient records in this repository come from [Synthea](https://synthetichealth.github.io/synthea/) and are entirely synthetic. The repository contains **no real protected health information (PHI/PII)**.

---

## Overview

<img width="1710" height="948" alt="Screenshot 2026-11-04 at 7 12 42 PM" src="https://github.com/user-attachments/assets/49631be0-513a-4786-84b6-4f6473015deb" />
<img width="1710" height="946" alt="Screenshot 2026-11-04 at 7 14 46 PM" src="https://github.com/user-attachments/assets/e65f7877-93f8-465c-b1a9-dbaa3660d715" />

Healthcare systems rarely share a single schema. EMR Bridge models a realistic data path with an **event-driven FHIR lane**:

1. **Ingest** multi-table Synthea CSV files into a relational EMR database.
2. **Publish** Kafka events (`emr.<resourceType>.created`) after EMR rows are committed — for all clinical resource types below.
3. **Convert** (consumer) EMR entities to **FHIR R4** JSON → `fhir.resource.converted`.
4. **Persist** (consumer) resources to HAPI FHIR → `fhir.resource.persisted`  
   (missing Patient / Encounter / Organization parents are ensured on HAPI first).
5. **Record** conversion/load history (`conversion_history`) + pipeline stage status in Analytics.
6. **Extract and load** Patient/Encounter/Condition into an analytics star schema (optional ETL).
7. **Visualize** dashboards, patient lists, condition analysis, and pipeline status in an Angular UI.




**Kafka-published EMR resource types:**

| EMR / Kafka type | FHIR resource |
| --- | --- |
| Organization | Organization |
| Practitioner | Practitioner |
| Patient | Patient |
| Encounter | Encounter |
| Condition | Condition |
| Observation | Observation |
| Medication | MedicationRequest |
| Procedure | Procedure |
| Allergy | AllergyIntolerance |
| Immunization | Immunization |
| Careplan | CarePlan |

Topic naming: `emr.<typename>.created` (e.g. `emr.observation.created`).

```text
Synthea CSV → EMR Postgres
                → Kafka emr.<resourceType>.created
                → FHIR convert consumer → fhir.resource.converted
                → HAPI persist consumer (ensures missing parents)
                → fhir.resource.persisted → conversion_history + pipeline_stage
                → (optional) Analytics ETL → Angular UI
```

Don't need to call the sync FHIR upload API after EMR import for these resources — Kafka consumers handle convert → HAPI persist → history automatically.

---

## Screenshots

<img width="1710" alt="EMR Bridge dashboard" src="https://github.com/user-attachments/assets/ac38d8f9-db51-4a19-9149-71d24451261d" />

| Route | Purpose |
| --- | --- |
| Backend | Java 21, Spring Boot, Spring Data JPA, Spring Security (JWT), Spring Batch, Spring Kafka, Flyway, OpenCSV |
| FHIR | HAPI FHIR client, FHIR R4, HAPI FHIR server (Docker) |
| Messaging | Apache Kafka (KRaft, `apache/kafka` image) |
| Databases | PostgreSQL × 3 (EMR, FHIR store, Analytics) |
| Frontend | Angular, Angular Material, ECharts |
| Infra | Docker Compose |

---

## System architecture

```mermaid
flowchart LR
  CSV[Synthea CSV] --> EMR[(EMR DB)]
  EMR -->|emr.*.created| K1[Kafka]
  K1 --> CONV[FHIR convert consumer]
  CONV -->|fhir.resource.converted| K2[Kafka]
  K2 --> PERS[HAPI persist consumer]
  PERS --> HAPI[HAPI FHIR Server]
  PERS -->|fhir.resource.persisted| K3[Kafka]
  K3 --> HIST[History consumer]
  HIST --> AN[(Analytics DB)]
  HAPI --> ETL[Analytics ETL]
  ETL --> AN
  AN --> API[Spring REST API]
  API --> UI[Angular dashboard]
```

**Kafka pipeline (Producer / Consumer / Topic):**

| Piece | Role in this project |
| --- | --- |
| Broker | Docker service `kafka` on port `9092` |
| Producer | `EmrResourceEventPublisher` — publishes after EMR TX commit |
| Topics (ingress) | `emr.organization.created`, `emr.practitioner.created`, `emr.patient.created`, … |
| Topics (pipeline) | `fhir.resource.converted`, `fhir.resource.persisted` |
| Convert consumer | EMR id → FHIR R4 JSON |
| Persist consumer | Conditional create on HAPI; ensures Patient/Encounter/Organization if missing |
| History consumer | Writes `conversion_history` / updates `pipeline_stage` |

**Conversion status** (`conversion_history`): `CREATED` → `CONVERTED` → `PERSISTED` (or `FAILED`).

**Analytics model (star schema):** fact table for visits, with dimensions for patient, disease, region, time (and hospital where applicable).

**Backend modules:**

- `feature/emr` — CSV import into operational EMR tables; publishes Kafka events for all clinical types after commit  
- `feature/fhir` — domain → FHIR R4 converters (used by Kafka convert consumer) & optional sync upload APIs  
- `feature/kafka` — topics, producer, convert / persist / history consumers  
- `feature/analytics` — FHIR extract → star schema ETL, conversion history, pipeline status  
- `feature/auth` — JWT login, role-based access (admin vs hospital-scoped users)

---

## Features

- Event-driven EMR → FHIR → HAPI path with Spring Kafka (no manual FHIR upload required after import)  
- Parent dependency ensure on persist (e.g. Encounter-only arrival still upserts Patient on HAPI)  
- Per-resource conversion history (`GET /api/analytics/conversion-history`)  
- Multi-database Flyway migrations (EMR + Analytics)  
- Re-runnable CSV import; optional sync FHIR bulk upload still available  
- Consistent identifiers across FHIR resources for reference resolution  
- Analytics dashboard: demographics, regions, monthly visits, top conditions  
- Patient list / detail and condition analysis views  
- Pipeline status screen for EMR → FHIR → Analytics stages  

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

```text
emrbridge/
├── backend/                 Spring Boot API, Kafka consumers, ETL
│   └── src/main/resources/
│       ├── csv/             Synthea sample data (synthetic)
│       └── db/migration/    Flyway scripts (emr / analytics)
├── frontend/                Angular SPA
├── docker-compose.yml       Postgres ×3 + HAPI FHIR + Kafka
└── README.md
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

1. Import Synthea CSV into the EMR DB:  
   `POST /api/emr/import/import/all`  
   — after commit, all clinical types are published to `emr.<type>.created`
2. Consumers automatically: convert → ensure parents on HAPI if needed → persist → write history
3. Inspect history / status:  
   - `GET /api/analytics/conversion-history`  
   - Pipeline UI (`/pipeline`)
4. (Optional) Re-publish everything already in EMR:  
   `POST /api/emr/pipeline/publish-clinical`
5. (Optional) Legacy sync bulk FHIR upload:  
   `POST /api/fhir/upload/all`
6. Run analytics ETL:  
   `POST /api/analytics/etl/run`
7. Explore the Dashboard, Patients, Conditions, and Pipeline screens in the UI.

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

## Useful API endpoints

| Method | Path | Purpose |
| --- | --- | --- |
| `POST` | `/api/emr/import/import/all` | Import Synthea CSV → EMR + queue Kafka events |
| `POST` | `/api/emr/pipeline/publish-clinical` | Re-publish all EMR clinical rows to Kafka |
| `POST` | `/api/emr/pipeline/publish-patients` | Re-publish patients only |
| `POST` | `/api/emr/pipeline/publish-encounters` | Re-publish encounters only |
| `POST` | `/api/emr/pipeline/publish-conditions` | Re-publish conditions only |
| `GET` | `/api/analytics/conversion-history` | Recent Kafka convert/persist history |
| `GET` | `/api/analytics/pipeline` | Coarse EMR / FHIR / Analytics stage status |
| `POST` | `/api/fhir/upload/all` | Optional sync (non-Kafka) FHIR upload |
| `POST` | `/api/analytics/etl/run` | HAPI → Analytics star-schema ETL |

---

## Screens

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
