terraform {
  required_version = ">= 1.10"

  required_providers {
    scaleway = {
      source  = "scaleway/scaleway"
      version = "~> 2.95"
    }
    random = {
      source  = "hashicorp/random"
      version = "~> 3.6"
    }
  }

  # État local (gitignoré) pour démarrer. Il contient des secrets (mots de passe, jeton) :
  # ne pas le committer. Passer à un backend S3 (Object Storage Scaleway) si plusieurs postes
  # ou la CI doivent l'appliquer.
}

provider "scaleway" {
  region = var.region
  zone   = "${var.region}-1"
  # Identifiants lus dans SCW_ACCESS_KEY, SCW_SECRET_KEY, SCW_DEFAULT_PROJECT_ID.
}
