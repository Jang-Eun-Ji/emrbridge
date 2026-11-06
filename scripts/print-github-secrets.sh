#!/usr/bin/env bash
# Prints values to add as GitHub Actions secrets.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
export PATH="${HOME}/bin:${PATH}"
cd "${ROOT}/infra"
echo "Add these as GitHub repository secrets (Settings → Secrets and variables → Actions):"
echo
echo "Name: GCP_SERVICE_ACCOUNT"
echo "Value: $(terraform output -raw github_actions_service_account)"
echo
echo "Name: GCP_WORKLOAD_IDENTITY_PROVIDER"
echo "Value: $(terraform output -raw github_workload_identity_provider)"
echo
echo "Or after 'gh auth login':"
echo "  gh secret set GCP_SERVICE_ACCOUNT --body \"\$(cd infra && terraform output -raw github_actions_service_account)\""
echo "  gh secret set GCP_WORKLOAD_IDENTITY_PROVIDER --body \"\$(cd infra && terraform output -raw github_workload_identity_provider)\""
