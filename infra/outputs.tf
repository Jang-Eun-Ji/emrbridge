output "project_id" {
  value = var.project_id
}

output "region" {
  value = var.region
}

output "vpc_name" {
  value = google_compute_network.vpc.name
}

output "gke_cluster_name" {
  value = google_container_cluster.autopilot.name
}

output "gke_cluster_endpoint" {
  value     = google_container_cluster.autopilot.endpoint
  sensitive = true
}

output "artifact_registry" {
  value = "${var.region}-docker.pkg.dev/${var.project_id}/${google_artifact_registry_repository.docker.repository_id}"
}

output "cloud_sql_instance" {
  value = google_sql_database_instance.postgres.name
}

output "cloud_sql_private_ip" {
  value = google_sql_database_instance.postgres.private_ip_address
}

output "get_credentials_command" {
  value = "gcloud container clusters get-credentials ${google_container_cluster.autopilot.name} --region ${var.region} --project ${var.project_id}"
}

output "secret_ids" {
  value = {
    db_emr       = google_secret_manager_secret.db_emr_password.secret_id
    db_hapi      = google_secret_manager_secret.db_hapi_password.secret_id
    db_analytics = google_secret_manager_secret.db_analytics_password.secret_id
    jwt          = google_secret_manager_secret.jwt_secret.secret_id
  }
}

output "github_actions_service_account" {
  value = google_service_account.github_actions.email
}

output "github_workload_identity_provider" {
  value = google_iam_workload_identity_pool_provider.github.name
}