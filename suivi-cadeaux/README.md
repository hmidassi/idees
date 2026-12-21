# suivi-cadeaux

Outil personnel de suivi de cadeaux avec suggestions IA poussées par mail.
Conception : [`docs/designs/suivi-cadeaux.md`](../docs/designs/suivi-cadeaux.md).

État : **T1, squelette déployable**. Spring Boot + Angular dans un seul build, image OCI,
Flyway, environnement local (PostgreSQL + Mailpit), module OpenTofu Scaleway, CI GitHub
Actions. L'endpoint `/internal/jobs/weekly-digest` est factice : il envoie un mail « ping »
qui prouve la chaîne complète cron → conteneur → PostgreSQL → SMTP.

## Structure

```
pom.xml                  build unique (Maven + frontend-maven-plugin)
frontend/                Angular, compilé dans target/classes/static
src/main/java/...        Spring Boot (API + job interne)
src/main/resources/db/migration   migrations Flyway
Dockerfile               image OCI portable
docker-compose.yml       PostgreSQL + Mailpit + appli, en local
scripts/test-portabilite.sh       critère de succès « docker run sans variable cloud »
infra/                   module OpenTofu Scaleway (un seul module, D2)
```

## Configuration (variables d'environnement)

Aucune n'est propre à un hébergeur.

| Variable | Obligatoire | Rôle |
|---|---|---|
| `PORT` | non (8080) | port d'écoute HTTP |
| `DB_URL` | oui | URL JDBC PostgreSQL, ex. `jdbc:postgresql://hote:5432/base?sslmode=require` |
| `DB_USER`, `DB_PASSWORD` | oui | identifiants PostgreSQL |
| `SMTP_HOST` | oui | serveur SMTP |
| `SMTP_PORT` | non (587) | port SMTP |
| `SMTP_USER`, `SMTP_PASSWORD` | selon fournisseur | identifiants SMTP |
| `SMTP_AUTH`, `SMTP_STARTTLS` | non (`true`) | à mettre à `false` pour Mailpit |
| `MAIL_FROM`, `MAIL_TO` | oui | expéditeur et destinataire |
| `JOB_TOKEN` | oui (≥ 32 car.) | jeton attendu dans l'en-tête `X-Job-Token` du job |

L'application refuse de démarrer si `JOB_TOKEN`, `MAIL_FROM` ou `MAIL_TO` manque.

## Développer

Prérequis : JDK 21, Maven, Docker (pour Testcontainers et compose).

```bash
mvn verify                       # build Angular + Java + tests (Testcontainers + GreenMail)
docker compose up --build        # UI http://localhost:8080, mails http://localhost:8025
./scripts/test-portabilite.sh    # test de portabilité de bout en bout
```

Sans Docker, les tests acceptent une base existante :
`TEST_DB_URL=jdbc:postgresql://localhost:5432/test TEST_DB_USER=… TEST_DB_PASSWORD=… mvn verify`.

Front seul avec rechargement : `cd frontend && npm start` (proxy `/api` vers `localhost:8080`).

Déclencher le job à la main :

```bash
curl -X POST -H "X-Job-Token: $JOB_TOKEN" http://localhost:8080/internal/jobs/weekly-digest
# 200 mail accepté · 401 jeton absent ou faux · 502 SMTP en échec
```

## Déployer sur Scaleway (première fois)

Prérequis : OpenTofu ≥ 1.10, un projet Scaleway, une clé API (`SCW_ACCESS_KEY`,
`SCW_SECRET_KEY`, `SCW_DEFAULT_PROJECT_ID` exportées), un fournisseur SMTP avec un domaine
expéditeur vérifié (Scaleway Transactional Email ou autre).

1. `cd infra && cp terraform.tfvars.example terraform.tfvars`, puis compléter.
2. `tofu init`, puis committer le `.terraform.lock.hcl` généré.
3. Créer d'abord le registre (le conteneur a besoin d'une image pour exister) :
   `tofu apply -target=scaleway_registry_namespace.main`
4. Pousser une image, au choix :
   - par la CI : définir dans GitHub le secret `SCW_SECRET_KEY` et la variable
     `SCW_REGISTRY_NAMESPACE`, puis pousser sur `main` ; l'image est taguée avec le SHA ;
   - à la main : `docker login rg.fr-par.scw.cloud -u nologin -p "$SCW_SECRET_KEY"`, puis
     `docker build -t rg.fr-par.scw.cloud/<namespace>/suivi-cadeaux:<tag> . && docker push …`.
5. Mettre `image_tag` à ce tag, puis `tofu apply`.
6. Vérifier :
   ```bash
   curl -X POST -H "X-Job-Token: $(tofu output -raw job_token)" \
     "$(tofu output -raw url_application)/internal/jobs/weekly-digest"
   ```
   Un mail « [suivi-cadeaux] ping » doit arriver. Le lendemain à 7 h (Europe/Paris), le
   trigger CRON doit en envoyer un autre sans intervention.

Déploiements suivants : `tofu apply -var image_tag=<sha>`.

## Limites connues de T1

- **Base privée** : aucun endpoint public, accessible seulement depuis le conteneur via un
  VPC (deux réseaux privés routés, recommandation Scaleway contre les erreurs de connexion
  transitoires). `sslmode=require` chiffre sans vérifier le certificat, ce qui reste
  acceptable à l'intérieur du VPC. Conséquence : pas d'accès direct depuis ton poste ;
  pour inspecter la base, passer par un bastion ou ouvrir temporairement l'exposition.
- **État OpenTofu local** : il contient les mots de passe et le jeton. Ne jamais le committer ;
  passer à un backend S3 (Object Storage Scaleway) si la CI doit déployer.
- **UI sans authentification** : elle n'expose encore rien ; le login arrive avec T2.
- **Mail ping quotidien** : volontaire pendant T1 pour éprouver le cron ; T5 le remplace par
  le récap (envoi le dimanche, D8 et D16).
