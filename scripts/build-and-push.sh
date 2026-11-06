#!/usr/bin/env bash
# Build frontend/backend images and push to Artifact Registry.
set -euo pipefail

PROJECT_ID="${PROJECT_ID:-emrbridge}"
REGION="${REGION:-asia-northeast3}"
REPO="${REGION}-docker.pkg.dev/${PROJECT_ID}/emrbridge"
TAG="${TAG:-$(git -C "$(dirname "$0")/.." rev-parse --short HEAD 2>/dev/null || echo latest)}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"

echo "==> Registry: ${REPO}"
echo "==> Tag: ${TAG}"

echo "==> Docker auth for Artifact Registry"
gcloud auth configure-docker "${REGION}-docker.pkg.dev" --quiet

# GKE Autopilot nodes are amd64. Apple Silicon Macs must cross-build.
PLATFORM="${PLATFORM:-linux/amd64}"

echo "==> Building backend (${PLATFORM})"
docker build --platform "${PLATFORM}" \
  -t "${REPO}/backend:${TAG}" -t "${REPO}/backend:latest" "${ROOT}/backend"

echo "==> Building frontend (${PLATFORM})"
docker build --platform "${PLATFORM}" \
  -t "${REPO}/frontend:${TAG}" -t "${REPO}/frontend:latest" "${ROOT}/frontend"

echo "==> Pushing images"
docker push "${REPO}/backend:${TAG}"
docker push "${REPO}/backend:latest"
docker push "${REPO}/frontend:${TAG}"
docker push "${REPO}/frontend:latest"

echo "==> Done."
echo "    backend:  ${REPO}/backend:${TAG}"
echo "    frontend: ${REPO}/frontend:${TAG}"