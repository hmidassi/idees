#!/usr/bin/env bash
# Test de portabilité (critère de succès du design) : l'image démarre avec PostgreSQL + Mailpit
# et aucune variable propre à un cloud, le job répond et le mail « ping » arrive dans Mailpit.
set -euo pipefail
cd "$(dirname "$0")/.."

JETON="jeton-local-uniquement-pas-pour-la-prod"
export JOB_TOKEN="$JETON"

nettoyer() {
  if [[ "${GARDER:-0}" != "1" ]]; then docker compose down -v >/dev/null 2>&1 || true; fi
}
trap nettoyer EXIT

docker compose up --build -d

echo "Attente du démarrage de l'application…"
for _ in $(seq 1 90); do
  if curl -fs http://localhost:8080/actuator/health/readiness >/dev/null; then break; fi
  sleep 2
done
curl -fs http://localhost:8080/actuator/health/readiness >/dev/null \
  || { docker compose logs app; echo "ÉCHEC : l'application n'a pas démarré"; exit 1; }

code=$(curl -s -o /dev/null -w '%{http_code}' -X POST http://localhost:8080/internal/jobs/weekly-digest)
[[ "$code" == "401" ]] || { echo "ÉCHEC : sans jeton, attendu 401, reçu $code"; exit 1; }

code=$(curl -s -o /dev/null -w '%{http_code}' -X POST -H "X-Job-Token: $JETON" \
  http://localhost:8080/internal/jobs/weekly-digest)
[[ "$code" == "200" ]] || { docker compose logs app; echo "ÉCHEC : attendu 200, reçu $code"; exit 1; }

curl -fs http://localhost:8080/ | grep -q "<app-root>" \
  || { echo "ÉCHEC : le front Angular n'est pas servi"; exit 1; }

total=$(curl -fs "http://localhost:8025/api/v1/search?query=subject:ping" \
  | python3 -c 'import json,sys; print(len(json.load(sys.stdin)["messages"]))')
[[ "$total" -ge 1 ]] || { echo "ÉCHEC : aucun mail ping dans Mailpit"; exit 1; }

echo "OK : test de portabilité réussi (docker run + PostgreSQL + Mailpit, sans variable cloud)."
