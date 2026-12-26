#!/usr/bin/env bash
# Test de portabilité (critère de succès du design) : l'image démarre avec PostgreSQL + Mailpit
# et aucune variable propre à un cloud, le job répond et le mail « ping » arrive dans Mailpit.
set -euo pipefail
cd "$(dirname "$0")/.."

# Docker Compose si présent, sinon podman-compose (même fichier docker-compose.yml).
if docker compose version >/dev/null 2>&1; then
  COMPOSE=(docker compose)
elif command -v podman-compose >/dev/null 2>&1; then
  COMPOSE=(podman-compose)
else
  echo "ÉCHEC : ni « docker compose » ni « podman-compose » n'est installé" >&2
  exit 1
fi
echo "Moteur : ${COMPOSE[*]}"

JETON="jeton-local-uniquement-pas-pour-la-prod"
export JOB_TOKEN="$JETON"

nettoyer() {
  if [[ "${GARDER:-0}" != "1" ]]; then "${COMPOSE[@]}" down -v >/dev/null 2>&1 || true; fi
}
trap nettoyer EXIT

"${COMPOSE[@]}" up --build -d

echo "Attente du démarrage de l'application…"
for _ in $(seq 1 90); do
  if curl -fs http://localhost:8080/actuator/health/readiness >/dev/null; then break; fi
  sleep 2
done
curl -fs http://localhost:8080/actuator/health/readiness >/dev/null \
  || { "${COMPOSE[@]}" logs app; echo "ÉCHEC : l'application n'a pas démarré"; exit 1; }

code=$(curl -s -o /dev/null -w '%{http_code}' -X POST http://localhost:8080/internal/jobs/weekly-digest)
[[ "$code" == "401" ]] || { echo "ÉCHEC : sans jeton, attendu 401, reçu $code"; exit 1; }

code=$(curl -s -o /dev/null -w '%{http_code}' -X POST -H "X-Job-Token: $JETON" \
  http://localhost:8080/internal/jobs/weekly-digest)
[[ "$code" == "200" ]] || { "${COMPOSE[@]}" logs app; echo "ÉCHEC : attendu 200, reçu $code"; exit 1; }

curl -fs http://localhost:8080/ | grep -q "<app-root>" \
  || { echo "ÉCHEC : le front Angular n'est pas servi"; exit 1; }

# Connexion par lien magique (T1) : l'API exige une session, et la demande de lien répond 202
# sans rien révéler (email inconnu ici : aucun mail, aucun jeton).
code=$(curl -s -o /dev/null -w '%{http_code}' http://localhost:8080/api/moi)
[[ "$code" == "401" ]] || { echo "ÉCHEC : /api/moi sans session, attendu 401, reçu $code"; exit 1; }

jar=$(mktemp)
curl -fs -c "$jar" http://localhost:8080/api/info >/dev/null
xsrf=$(awk '$6 == "XSRF-TOKEN" { print $7 }' "$jar")
code=$(curl -s -o /dev/null -w '%{http_code}' -b "$jar" -H "X-XSRF-TOKEN: $xsrf" \
  -H 'Content-Type: application/json' -d '{"email":"inconnu@exemple.test"}' \
  http://localhost:8080/api/auth/lien-magique)
rm -f "$jar"
[[ "$code" == "202" ]] || { "${COMPOSE[@]}" logs app; echo "ÉCHEC : demande de lien, attendu 202, reçu $code"; exit 1; }

total=$(curl -fs "http://localhost:8025/api/v1/search?query=subject:ping" \
  | python3 -c 'import json,sys; print(len(json.load(sys.stdin)["messages"]))')
[[ "$total" -ge 1 ]] || { echo "ÉCHEC : aucun mail ping dans Mailpit"; exit 1; }

echo "OK : test de portabilité réussi (docker run + PostgreSQL + Mailpit, sans variable cloud)."
