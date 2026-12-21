terraform {
  # 1.11 : write-only (password_wo) et ressources éphémères.
  required_version = ">= 1.11"

  required_providers {
    scaleway = {
      source  = "scaleway/scaleway"
      version = "~> 2.95"
    }
    random = {
      source  = "hashicorp/random"
      version = "~> 3.7"
    }
  }

  # État distant dans un bucket Object Storage Scaleway (créé par bootstrap/).
  # Le nom du bucket est passé par : tofu init -backend-config=backend.hcl
  # Identifiants : AWS_ACCESS_KEY_ID / AWS_SECRET_ACCESS_KEY = clés API Scaleway (tofu.sh).
  backend "s3" {
    key                         = "suivi-cadeaux/terraform.tfstate"
    region                      = "fr-par"
    endpoints                   = { s3 = "https://s3.fr-par.scw.cloud" }
    use_path_style              = true
    use_lockfile                = true
    skip_credentials_validation = true
    skip_region_validation      = true
    skip_requesting_account_id  = true
    skip_metadata_api_check     = true
    skip_s3_checksum            = true
  }

  # L'état contient des secrets (mot de passe applicatif de la base, jeton du job) :
  # il est chiffré côté client avant d'être envoyé au bucket. Sans la phrase de passe,
  # l'état est illisible, y compris pour Scaleway.
  encryption {
    key_provider "pbkdf2" "etat" {
      passphrase = var.state_passphrase
    }

    method "aes_gcm" "etat" {
      keys = key_provider.pbkdf2.etat
    }

    state {
      method   = method.aes_gcm.etat
      enforced = true
    }

    plan {
      method   = method.aes_gcm.etat
      enforced = true
    }
  }
}

provider "scaleway" {
  region     = var.region
  zone       = "${var.region}-1"
  project_id = var.project_id
  # Clés lues dans SCW_ACCESS_KEY et SCW_SECRET_KEY (voir tofu.sh).
}
