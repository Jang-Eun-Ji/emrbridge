#!/usr/bin/env bash
# Run long CSV import inside the cluster (bypasses Ingress/LB timeout).
set -euo pipefail

NAMESPACE="${NAMESPACE:-emrbridge}"

echo "==> Starting EMR CSV import via in-cluster curl (may take a long time)..."
kubectl -n "${NAMESPACE}" delete pod curl-emr-import --ignore-not-found --wait=true 2>/dev/null || true

kubectl -n "${NAMESPACE}" run curl-emr-import \
  --image=curlimages/curl:8.12.1 \
  --restart=Never \
  --command -- \
  curl -sS -m 3600 -X POST "http://backend:8080/api/emr/import/import/all"

echo "==> Waiting for job pod..."
kubectl -n "${NAMESPACE}" wait --for=condition=Ready pod/curl-emr-import --timeout=60s || true

# Stream logs until pod completes
kubectl -n "${NAMESPACE}" logs -f pod/curl-emr-import || true

PHASE=$(kubectl -n "${NAMESPACE}" get pod curl-emr-import -o jsonpath='{.status.phase}' 2>/dev/null || echo Unknown)
echo
echo "==> Pod phase: ${PHASE}"
if [[ "${PHASE}" == "Succeeded" ]]; then
  echo "Import finished. Next: wait for Kafka→FHIR, then:"
  echo "  kubectl -n ${NAMESPACE} run curl-etl --rm -it --restart=Never --image=curlimages/curl:8.12.1 -- curl -sS -m 3600 -X POST http://backend:8080/api/analytics/etl/run"
else
  echo "Check backend logs: kubectl -n ${NAMESPACE} logs -l app=backend --tail=100"
fi
