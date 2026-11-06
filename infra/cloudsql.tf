resource "google_sql_database_instance" "postgres" {
  name             = "emrbridge-pg"
  database_version = "POSTGRES_16"
  region           = var.region

  deletion_protection = var.deletion_protection

  settings {
    # ENTERPRISE_PLUS 기본값이 되면 db-custom-* 티어를 쓸 수 없음
    edition           = "ENTERPRISE"
    tier              = var.db_tier
    availability_type = "ZONAL" # 1차: 비-HA (비용 절감). 나중에 REGIONAL로 이중화 가능
    disk_size         = var.db_disk_size_gb
    disk_type         = "PD_SSD"
    disk_autoresize   = true

    ip_configuration {
      ipv4_enabled                                  = false # Public IP 끄기
      private_network                               = google_compute_network.vpc.id
      enable_private_path_for_google_cloud_services = true
    }

    backup_configuration {
      enabled                        = true
      start_time                     = "18:00" # UTC → KST 03:00
      point_in_time_recovery_enabled = true
    }

    maintenance_window {
      day          = 7 # Sunday
      hour         = 19
      update_track = "stable"
    }
  }

  depends_on = [google_service_networking_connection.private_vpc]
}

# --- Databases (기존 docker-compose의 3개 DB를 1 인스턴스에 통합) ---
resource "google_sql_database" "emr" {
  name     = "emrbridge"
  instance = google_sql_database_instance.postgres.name
}

resource "google_sql_database" "hapi" {
  name     = "hapi"
  instance = google_sql_database_instance.postgres.name
}

resource "google_sql_database" "analytics" {
  name     = "analytics"
  instance = google_sql_database_instance.postgres.name
}

# --- Users ---
resource "google_sql_user" "emr" {
  name     = "emrbridge"
  instance = google_sql_database_instance.postgres.name
  password = random_password.db_emr.result
}

resource "google_sql_user" "hapi" {
  name     = "hapi"
  instance = google_sql_database_instance.postgres.name
  password = random_password.db_hapi.result
}

resource "google_sql_user" "analytics" {
  name     = "analytics"
  instance = google_sql_database_instance.postgres.name
  password = random_password.db_analytics.result
}