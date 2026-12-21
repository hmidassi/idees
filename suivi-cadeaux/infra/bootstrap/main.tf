# Amorçage, à appliquer une seule fois : crée le bucket qui héberge l'état chiffré du module
# principal. Son propre état est local (il ne contient aucun secret) et gitignoré.
#   ./tofu.sh -chdir=bootstrap init && ./tofu.sh -chdir=bootstrap apply

terraform {
  required_version = ">= 1.11"
  required_providers {
    scaleway = {
      source  = "scaleway/scaleway"
      version = "~> 2.95"
    }
  }
}

variable "project_id" {
  description = "ID du projet Scaleway."
  type        = string
}

variable "bucket" {
  description = "Nom du bucket d'état (unique dans toute la région)."
  type        = string
}

provider "scaleway" {
  region     = "fr-par"
  project_id = var.project_id
}

resource "scaleway_object_bucket" "etat" {
  name = var.bucket

  # Versionnement : un état écrasé ou corrompu reste récupérable.
  versioning {
    enabled = true
  }

  lifecycle {
    prevent_destroy = true
  }
}

output "backend_hcl" {
  description = "Contenu à mettre dans infra/backend.hcl."
  value       = "bucket = \"${scaleway_object_bucket.etat.name}\""
}
