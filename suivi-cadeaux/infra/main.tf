# Première cible d'hébergement (D12) : Scaleway Serverless Containers + PostgreSQL managé
# + trigger CRON. Un seul module (D2) : la portabilité est garantie par le test docker run,
# pas par des modules multi-hébergeurs.

locals {
  image   = "${scaleway_registry_namespace.main.endpoint}/suivi-cadeaux:${var.image_tag}"
  db_name = "suivi_cadeaux"
}

# --- Registre d'images -------------------------------------------------------

resource "scaleway_registry_namespace" "main" {
  name      = var.registry_namespace
  is_public = false
}

# --- PostgreSQL managé (endpoint public, TLS obligatoire côté client) --------

resource "random_password" "db_admin" {
  length           = 32
  min_upper        = 2
  min_lower        = 2
  min_numeric      = 2
  min_special      = 2
  override_special = "-_!%"
}

resource "random_password" "db_app" {
  length           = 32
  min_upper        = 2
  min_lower        = 2
  min_numeric      = 2
  min_special      = 2
  override_special = "-_!%"
}

resource "scaleway_rdb_instance" "main" {
  name               = "${var.prefixe}-db"
  node_type          = var.db_node_type
  engine             = "PostgreSQL-16"
  is_ha_cluster      = false
  disable_backup     = false
  encryption_at_rest = true
  public_exposition  = true # D12 : endpoint public en TLS (voir README, durcissement)
  user_name          = "admin_cadeaux"
  password           = random_password.db_admin.result
}

resource "scaleway_rdb_database" "main" {
  instance_id = scaleway_rdb_instance.main.id
  name        = local.db_name
}

# Utilisateur applicatif distinct de l'admin ; "all" car Flyway crée les tables.
resource "scaleway_rdb_user" "app" {
  instance_id = scaleway_rdb_instance.main.id
  name        = "app_cadeaux"
  password    = random_password.db_app.result
  is_admin    = false
}

resource "scaleway_rdb_privilege" "app" {
  instance_id   = scaleway_rdb_instance.main.id
  user_name     = scaleway_rdb_user.app.name
  database_name = scaleway_rdb_database.main.name
  permission    = "all"
}

# --- Conteneur serverless ----------------------------------------------------

resource "random_password" "job_token" {
  length  = 48
  special = false
}

resource "scaleway_container_namespace" "main" {
  name = var.prefixe
}

resource "scaleway_container" "app" {
  name         = var.prefixe
  namespace_id = scaleway_container_namespace.main.id
  image        = local.image
  port         = 8080
  privacy      = "public" # l'API exige une session (lien magique) ; le job, un jeton.

  cpu_limit          = 1000
  memory_limit_bytes = 1024 * 1024 * 1024
  min_scale          = 0   # scale-to-zero
  max_scale          = 1   # 4 utilisateurs : une instance suffit, les sessions sont en base
  timeout            = 900 # délai de requête de 15 min (D8)

  https_connections_only = true

  # APP_PUBLIC_URL : base des liens magiques, jamais déduite de l'en-tête Host (M3).
  environment_variables = {
    DB_URL         = "jdbc:postgresql://${scaleway_rdb_instance.main.public_endpoint["hostname"]}:${scaleway_rdb_instance.main.public_endpoint["port"]}/${local.db_name}?sslmode=require"
    DB_USER        = scaleway_rdb_user.app.name
    SMTP_HOST      = var.smtp_host
    SMTP_PORT      = tostring(var.smtp_port)
    MAIL_FROM      = var.mail_from
    MAIL_TO        = var.mail_to
    APP_PUBLIC_URL = var.public_url
    # Compte opérateur créé ou rapproché au démarrage (M4) : le propriétaire.
    OPERATEUR_EMAIL = var.mail_to
  }

  secret_environment_variables = {
    DB_PASSWORD   = random_password.db_app.result
    SMTP_USER     = var.smtp_user
    SMTP_PASSWORD = var.smtp_password
    JOB_TOKEN     = random_password.job_token.result
  }

  startup_probe {
    http {
      path = "/actuator/health/readiness"
    }
    failure_threshold = 30
    interval          = "2s"
    timeout           = "2s"
  }

  liveness_probe {
    http {
      path = "/actuator/health/liveness"
    }
    failure_threshold = 3
    interval          = "30s"
    timeout           = "5s"
  }

  depends_on = [scaleway_rdb_privilege.app]
}

# --- Déclencheur quotidien ---------------------------------------------------

resource "scaleway_container_trigger" "job_quotidien" {
  container_id = scaleway_container.app.id
  name         = "${var.prefixe}-job-quotidien"

  destination_config {
    http_path   = "/internal/jobs/weekly-digest"
    http_method = "post"
  }

  cron {
    schedule = var.cron_schedule
    timezone = "Europe/Paris"
    body     = "{}"
    headers = {
      "Content-Type" = "application/json"
      "X-Job-Token"  = random_password.job_token.result
    }
  }
}
