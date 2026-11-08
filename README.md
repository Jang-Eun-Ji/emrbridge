# EMRBridge

**Healthcare Data Integration & Analytics Platform**

EMRBridge is a cloud-native healthcare data platform that integrates synthetic Electronic Medical Record (EMR) data with **HL7 FHIR R4**, processes clinical resources through an event-driven Kafka pipeline, and transforms healthcare data into an analytics warehouse.

The platform is built with Java, Spring Boot, Apache Kafka, PostgreSQL, and Angular, and deployed on **Google Cloud Platform using GKE Autopilot**.

> **Data Privacy:** All patient records are generated using [Synthea](https://synthetichealth.github.io/synthea/). This project uses synthetic data only and contains no real patient information or protected health information (PHI).

---

## Overview

<!-- Add application screenshots here -->

![Dashboard](https://github.com/user-attachments/assets/49631be0-513a-4786-84b6-4f6473015deb)

![Patient Analytics](https://github.com/user-attachments/assets/e65f7877-93f8-465c-b1a9-dbaa3660d715)

### Key Features

- **EMR Integration:** Import multi-table synthetic EMR data into PostgreSQL.
- **Event-Driven Processing:** Publish clinical resource events through Apache Kafka.
- **FHIR Interoperability:** Convert EMR entities into HL7 FHIR R4 resources and persist them in HAPI FHIR.
- **Data Warehouse:** Transform clinical data into a PostgreSQL star-schema analytics model.
- **Healthcare Analytics:** Explore patient demographics, disease distribution, regional statistics, and encounter trends.
- **Pipeline Monitoring:** Track resource conversion history and processing stages.
- **Secure Access:** JWT authentication with administrator and hospital-scoped user roles.

---

## System Architecture

### 1. Data Pipeline

The platform uses an event-driven architecture to process clinical resources asynchronously.

```mermaid
flowchart TD
    A["Synthea CSV"] --> B["EMR PostgreSQL"]
    B --> C["Spring Kafka Producer"]
    C --> D["Kafka: EMR Events"]
    D --> E["FHIR Conversion Consumer"]
    E --> F["Kafka: Converted Resources"]
    F --> G["FHIR Persistence Consumer"]
    G --> H["HAPI FHIR R4"]
    G --> I["Kafka: Persisted Events"]

    I --> J["Conversion History & Pipeline Status"]
    H --> K["Analytics ETL"]
    K --> L["Analytics PostgreSQL"]
    J --> L
    L --> M["Angular Dashboard"]
```

**Processing workflow:**

1. **Ingestion:** Import Synthea CSV files into the EMR PostgreSQL database.
2. **Event Publishing:** Publish Kafka events after EMR database transactions are committed.
3. **FHIR Conversion:** Convert EMR entities into HL7 FHIR R4 JSON resources.
4. **FHIR Persistence:** Persist converted resources to HAPI FHIR. Missing parent resources, such as Patient, Encounter, and Organization, are ensured before persistence.
5. **Pipeline Tracking:** Record conversion history and processing status in the Analytics PostgreSQL database.
6. **Analytics ETL:** Extract Patient, Encounter, Condition, and Organization resources from HAPI FHIR. Organization data is used to populate the hospital dimension.
7. **Visualization:** Present healthcare analytics and pipeline status through the Angular dashboard.

### 2. Kafka Event Processing

Apache Kafka coordinates asynchronous communication between EMR ingestion, FHIR conversion, and persistence services.

| Component | Responsibility |
|---|---|
| Producer | `EmrResourceEventPublisher` publishes events after transaction commit |
| EMR Topics | `emr.<resourceType>.created` |
| Conversion Consumer | Converts EMR entities into FHIR R4 resources |
| Converted Topic | `fhir.resource.converted` |
| Persistence Consumer | Persists resources to HAPI FHIR |
| Persisted Topic | `fhir.resource.persisted` |
| History Consumer | Records conversion history and updates pipeline stages |

**Supported clinical resource types:**

| EMR Resource | FHIR Resource |
|---|---|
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

Topic naming convention: `emr.<resourceType>.created`  
Example: `emr.careplan.created`

**Conversion status tracking:**

`CREATED` → `CONVERTED` → `PERSISTED`

Failed processing is recorded as `FAILED`.

### 3. Analytics Data Model

The analytics database follows a **star-schema architecture** to support analytical queries.

- **Fact:** Patient encounters and visits
- **Dimensions:** Patient, disease, region, time, and hospital
- **Hospital Dimension:** Populated using Organization resources extracted from HAPI FHIR.

The dashboard provides:

- Monthly encounter trends
- Patient demographics by age and gender
- Disease distribution and top conditions
- Regional healthcare statistics
- Patient search and detail views
- EMR-to-FHIR-to-Analytics pipeline status

---

## Cloud Infrastructure & Deployment

The platform is deployed on Google Cloud Platform using Terraform, Docker, Kubernetes, and GitHub Actions.

### 1. GCP Infrastructure

| Component | Implementation |
|---|---|
| Cloud Provider | Google Cloud Platform |
| Kubernetes | GKE Autopilot |
| Infrastructure as Code | Terraform |
| Container Registry | Artifact Registry |
| Database | Cloud SQL for PostgreSQL 16 |
| Secrets Management | Google Secret Manager |
| Networking | VPC, subnet, and private service connection for Cloud SQL |
| IAM | GitHub Actions authentication through Workload Identity Federation |

**GCP Resources:**

| Resource | Configuration |
|---|---|
| GKE Autopilot | `emrbridge` cluster |
| Cloud SQL | PostgreSQL 16 with three databases: `emrbridge`, `hapi`, and `analytics` |
| Artifact Registry | Docker image repository |
| Secret Manager | Database credentials and JWT secret |

### 2. Kubernetes Workloads

Application services and supporting components run inside GKE Autopilot.

| Workload | Implementation |
|---|---|
| Frontend | Angular application served by Nginx |
| Backend | Spring Boot application |
| FHIR Server | HAPI FHIR R4 |
| Message Broker | Self-hosted Apache Kafka (single-broker KRaft deployment) |
| Ingress | Google Cloud Ingress |
| Configuration | Kubernetes manifests managed with Kustomize |

Kafka runs as a self-hosted workload within GKE rather than as a Google-managed Kafka service.

### 3. CI/CD Pipeline

```mermaid
flowchart TD
    A["GitHub Push to main"] --> B["GitHub Actions"]
    B --> C["Authenticate with GCP via WIF"]
    C --> D["Build Docker Images"]
    D --> E["Push Images to Artifact Registry"]
    E --> F["Synchronize Secrets"]
    F --> G["Apply Kubernetes Manifests"]
    G --> H["Deploy to GKE Autopilot"]
    H --> I["Roll Out SHA-tagged Images"]
```

**Deployment process:**

1. GitHub Actions is triggered by a push to `main` or a manual workflow dispatch.
2. Authenticate to GCP using Workload Identity Federation without storing long-lived service account keys.
3. Build and push Docker images to Artifact Registry.
4. Synchronize application secrets from Secret Manager to Kubernetes Secrets.
5. Apply Kubernetes resources using Kustomize.
6. Deploy updated application images to GKE Autopilot.

**Deployment configuration:**

- Terraform configuration: `infra/`
- Kubernetes manifests: `k8s/`
- CI/CD workflow: `.github/workflows/deploy.yml`

---

## Technology Stack

| Category | Technologies |
|---|---|
| Backend | Java 21, Spring Boot, Spring Data JPA, Spring Batch, Spring Kafka, Flyway |
| Frontend | Angular, Angular Material, ECharts |
| Healthcare Interoperability | HL7 FHIR R4, HAPI FHIR |
| Database | PostgreSQL 16, Google Cloud SQL |
| Messaging | Apache Kafka (KRaft, self-hosted on GKE) |
| Containerization | Docker |
| Orchestration | Kubernetes, GKE Autopilot |
| Infrastructure as Code | Terraform |
| CI/CD | GitHub Actions |
| Cloud | Google Cloud Platform |
| Registry | Google Artifact Registry |
| Secrets Management | Google Secret Manager |
| Authentication | JWT, Workload Identity Federation |

---

## Getting Started

### Prerequisites

- Docker and Docker Compose
- Java 21
- Node.js 22+

### 1. Start Infrastructure

```bash
docker compose up -d emr-db fhir-db analytics-db hapi-fhir kafka
```

| Service | Local Port |
|---|---:|
| EMR PostgreSQL | 5432 |
| FHIR PostgreSQL | 5433 |
| Analytics PostgreSQL | 5434 |
| HAPI FHIR | 8081 |
| Kafka | 9092 |

### 2. Run Backend

```bash
cd backend
./gradlew bootRun
```

- Backend API: `http://localhost:8080`
- Swagger UI: `http://localhost:8080/swagger-ui.html`

### 3. Run Frontend

```bash
cd frontend
npm install
npm start
```

- Frontend: `http://localhost:4200`

The frontend proxies `/api` requests to the backend.

### 4. Run the Data Pipeline

Import synthetic EMR data:

```http
POST /api/emr/import/import/all
```

After the EMR transaction commits, Kafka consumers automatically process the events:

`EMR → Kafka → FHIR Conversion → HAPI FHIR Persistence`

Run the analytics ETL:

```http
POST /api/analytics/etl/run
```

Explore the Dashboard, Patients, Conditions, and Pipeline screens.

---

## API Endpoints

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/emr/import/import/all` | Import Synthea CSV data and publish Kafka events |
| POST | `/api/emr/pipeline/publish-clinical` | Republish all clinical EMR resources |
| GET | `/api/analytics/conversion-history` | Retrieve FHIR conversion and persistence history |
| GET | `/api/analytics/pipeline` | Retrieve pipeline stage status |
| POST | `/api/fhir/upload/all` | Optional synchronous FHIR bulk upload |
| POST | `/api/analytics/etl/run` | Execute HAPI FHIR to Analytics ETL |

---

## Project Structure

```text
emrbridge/
├── backend/
│   └── src/main/resources/
│       ├── csv/                  # Synthetic Synthea data
│       └── db/migration/         # Flyway migrations
├── frontend/                     # Angular application
├── infra/                        # Terraform infrastructure
├── k8s/                          # Kubernetes manifests (Kustomize)
├── scripts/                      # Build, deploy, and import scripts
├── .github/
│   └── workflows/
│       └── deploy.yml            # CI/CD workflow
├── docker-compose.yml
└── README.md
```

---

## Security & Privacy

- **Synthetic Data:** All patient records are generated by Synthea. No real patient data is used.
- **Secrets Management:** Production credentials are managed through Google Secret Manager and synchronized to Kubernetes Secrets.
- **Secure CI/CD Authentication:** GitHub Actions uses Workload Identity Federation instead of long-lived service account JSON keys.
- **Access Control:** JWT authentication and role-based access control distinguish administrators from hospital-scoped users.
