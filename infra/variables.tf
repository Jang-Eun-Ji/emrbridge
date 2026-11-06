variable "project_id" {
  description = "GCP project ID"
  type        = string
}

variable "region" {
  description = "Primary region"
  type        = string
  default     = "asia-northeast3"
}

variable "cluster_name" {
  description = "GKE Autopilot cluster name"
  type        = string
  default     = "emrbridge"
}

variable "db_tier" {
  description = "Cloud SQL machine tier"
  type        = string
  default     = "db-custom-1-3840" # 1 vCPU, 3.75GB RAM
}

variable "db_disk_size_gb" {
  description = "Cloud SQL SSD disk size (GB)"
  type        = number
  default     = 20
}

variable "deletion_protection" {
  description = "Protect Cloud SQL / GKE from accidental destroy"
  type        = bool
  default     = false # 포트폴리오: 쉽게 정리 가능하도록 false
}