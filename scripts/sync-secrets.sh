#!/usr/bin/env bash
# Pull DB/JWT secrets from Secret Manager and create/update the K8s Secret.
set -euo pipefail

PROJECT_ID="${PROJECT_ID:-emrbridge}"
NAMESPACE="${NAMESPACE:-emrbridge}"

echo "==> Ensuring namespace ${NAMESPACE}"
kubectl get ns "${NAMESPACE}" >/dev/null 2>&1 || kubectl apply -f "$(dirname "$0")/../k8s/namespace.yaml"

echo "==> Reading secrets from Secret Manager (project=${PROJECT_ID})"
DB_EMR=$(gcloud secrets versions access latest --secret=emrbridge-db-emr-password --project="${PROJECT_ID}")
DB_HAPI=$(gcloud secrets versions access latest --secret=emrbridge-db-hapi-password --project="${PROJECT_ID}")
DB_ANALYTICS=$(gcloud secrets versions access latest --secret=emrbridge-db-analytics-password --project="${PROJECT_ID}")
JWT=$(gcloud secrets versions access latest --secret=emrbridge-jwt-secret --project="${PROJECT_ID}")

echo "==> Creating/updating K8s secret emrbridge-secrets"
kubectl -n "${NAMESPACE}" create secret generic emrbridge-secrets \
  --from-literal=db-emr-password="${DB_EMR}" \
  --from-literal=db-hapi-password="${DB_HAPI}" \
  --from-literal=db-analytics-password="${DB_ANALYTICS}" \
  --from-literal=jwt-secret="${JWT}" \
  --dry-run=client -o yaml | kubectl apply -f -

echo "==> Done."