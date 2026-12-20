output "url_application" {
  description = "URL publique du conteneur."
  value       = scaleway_container.app.public_endpoint
}

output "registre" {
  description = "Endpoint du registre où la CI pousse l'image."
  value       = scaleway_registry_namespace.main.endpoint
}

output "job_token" {
  description = "Jeton du job interne, pour un déclenchement manuel (tofu output -raw job_token)."
  value       = random_password.job_token.result
  sensitive   = true
}
