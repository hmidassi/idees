variable "state_passphrase" {
  description = "Phrase de passe du chiffrement de l'état (stockée dans KeePass, injectée par tofu.sh)."
  type        = string
  sensitive   = true

  validation {
    condition     = length(var.state_passphrase) >= 32
    error_message = "La phrase de passe de l'état doit faire au moins 32 caractères."
  }
}

variable "project_id" {
  description = "ID du projet Scaleway (non secret)."
  type        = string
}

variable "region" {
  description = "Région Scaleway."
  type        = string
  default     = "fr-par"
}

variable "prefixe" {
  description = "Préfixe des noms de ressources."
  type        = string
  default     = "suivi-cadeaux"
}

variable "registry_namespace" {
  description = "Nom du namespace du Container Registry (unique dans toute la région Scaleway)."
  type        = string
}

variable "image_tag" {
  description = "Tag de l'image à déployer (SHA du commit poussé par la CI)."
  type        = string
}

variable "cron_schedule" {
  description = "Planification du job quotidien (fuseau Europe/Paris, D8)."
  type        = string
  default     = "0 7 * * *"
}

variable "smtp_host" {
  description = "Serveur SMTP (tout fournisseur : Scaleway TEM, Brevo, Infomaniak…)."
  type        = string
}

variable "smtp_port" {
  description = "Port SMTP (587 avec STARTTLS)."
  type        = number
  default     = 587
}

variable "smtp_user" {
  description = "Identifiant SMTP."
  type        = string
  sensitive   = true
}

variable "smtp_password" {
  description = "Mot de passe SMTP."
  type        = string
  sensitive   = true
}

variable "mail_from" {
  description = "Expéditeur des mails (domaine vérifié chez le fournisseur SMTP)."
  type        = string
}

variable "mail_to" {
  description = "Destinataire des mails (le propriétaire)."
  type        = string
}

variable "db_node_type" {
  description = "Gabarit de l'instance PostgreSQL managée."
  type        = string
  default     = "DB-DEV-S"
}
