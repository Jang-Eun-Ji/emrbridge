resource "random_password" "db_emr" {
  length  = 24
  special = false
}

resource "random_password" "db_hapi" {
  length  = 24
  special = false
}

resource "random_password" "db_analytics" {
  length  = 24
  special = false
}

resource "random_password" "jwt" {
  length  = 48
  special = false
}

resource "google_secret_manager_secret" "db_emr_password" {
  secret_id = "emrbridge-db-emr-password"
  replication {
    auto {}
  }
}

resource "google_secret_manager_secret_version" "db_emr_password" {
  secret      = google_secret_manager_secret.db_emr_password.id
  secret_data = random_password.db_emr.result
}

resource "google_secret_manager_secret" "db_hapi_password" {
  secret_id = "emrbridge-db-hapi-password"
  replication {
    auto {}
  }
}

resource "google_secret_manager_secret_version" "db_hapi_password" {
  secret      = google_secret_manager_secret.db_hapi_password.id
  secret_data = random_password.db_hapi.result
}

resource "google_secret_manager_secret" "db_analytics_password" {
  secret_id = "emrbridge-db-analytics-password"
  replication {
    auto {}
  }
}

resource "google_secret_manager_secret_version" "db_analytics_password" {
  secret      = google_secret_manager_secret.db_analytics_password.id
  secret_data = random_password.db_analytics.result
}

resource "google_secret_manager_secret" "jwt_secret" {
  secret_id = "emrbridge-jwt-secret"
  replication {
    auto {}
  }
}

resource "google_secret_manager_secret_version" "jwt_secret" {
  secret      = google_secret_manager_secret.jwt_secret.id
  secret_data = random_password.jwt.result
}