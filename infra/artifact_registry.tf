resource "google_artifact_registry_repository" "docker" {
  location      = var.region
  repository_id = "emrbridge"
  description   = "EMR Bridge container images (frontend, backend)"
  format        = "DOCKER"
}