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

### Où sont les secrets

| Secret | Source de vérité | Côté Scaleway | État OpenTofu |
|---|---|---|---|
| Clés API Scaleway | KeePass | — | jamais |
| Identifiants SMTP | KeePass | variable secrète du conteneur | chiffré |
| Phrase de passe de l'état | KeePass | — | jamais |
| Mot de passe applicatif de la base | généré par OpenTofu | variable secrète du conteneur | chiffré |
| Jeton du job | généré par OpenTofu | variable secrète + en-tête du trigger CRON (lisible par qui a accès au projet) | chiffré |
| Mot de passe admin de la base | éphémère, en écriture seule | base seulement | jamais |

L'état est chiffré côté client (AES-GCM, clé dérivée par PBKDF2) avant d'être envoyé dans
un bucket Object Storage versionné. Scaleway Secret Manager n'est pas utilisé : les
variables secrètes des conteneurs ne s'y raccordent pas, la valeur finirait de toute façon
dans l'état.

### Prérequis

- OpenTofu ≥ 1.11 et KeePassXC (`keepassxc-cli`).
- Un projet Scaleway, une clé API, un fournisseur SMTP avec domaine expéditeur vérifié.
- Dans la base KeePass, un groupe `suivi-cadeaux` avec trois entrées :
  `scaleway-api` (UserName = access key, Password = secret key), `smtp` (identifiant et mot
  de passe SMTP) et `tofu-etat` (Password = phrase de passe d'au moins 32 caractères, à
  générer). **Perdre cette phrase de passe, c'est perdre l'état.**
- `export KEEPASS_DB=/chemin/vers/base.kdbx` (et `KEEPASS_KEYFILE` si besoin). Chaque appel
  à `./tofu.sh` demande le mot de passe KeePass une fois.

### Étapes (dans `infra/`)

1. `cp terraform.tfvars.example terraform.tfvars` puis compléter (aucun secret dedans), et
   copier `project_id` dans `bootstrap/terraform.tfvars` avec `bucket = "<nom unique>"`.
2. Bucket d'état : `./tofu.sh -chdir=bootstrap init && ./tofu.sh -chdir=bootstrap apply`.
3. `cp backend.hcl.example backend.hcl` (nom du bucket), puis
   `./tofu.sh init -backend-config=backend.hcl` et committer le `.terraform.lock.hcl` généré.
4. Créer d'abord le registre (le conteneur a besoin d'une image pour exister) :
   `./tofu.sh apply -target=scaleway_registry_namespace.main`
5. Pousser une image, au choix :
   - par la CI : définir dans GitHub le secret `SCW_SECRET_KEY` et la variable
     `SCW_REGISTRY_NAMESPACE`, puis pousser sur `main` ; l'image est taguée avec le SHA ;
   - à la main : `docker login rg.fr-par.scw.cloud -u nologin`, puis
     `docker build -t rg.fr-par.scw.cloud/<namespace>/suivi-cadeaux:<tag> . && docker push …`.
6. Mettre `image_tag` à ce tag, puis `./tofu.sh apply`.
7. Vérifier :
   ```bash
   ./tofu.sh output -raw url_application   # puis, avec le jeton :
   ./tofu.sh output -raw job_token
   curl -X POST -H "X-Job-Token: <jeton>" "<url>/internal/jobs/weekly-digest"
   ```
   Un mail « [suivi-cadeaux] ping » doit arriver. Le lendemain à 7 h (Europe/Paris), le
   trigger CRON doit en envoyer un autre sans intervention.

Déploiements suivants : `./tofu.sh apply -var image_tag=<sha>`.
Rotation du jeton du job : `./tofu.sh apply -replace=random_password.job_token`.

## Limites connues de T1

- **Base privée** : aucun endpoint public, accessible seulement depuis le conteneur via un
  VPC (deux réseaux privés routés, recommandation Scaleway contre les erreurs de connexion
  transitoires). `sslmode=require` chiffre sans vérifier le certificat, ce qui reste
  acceptable à l'intérieur du VPC. Conséquence : pas d'accès direct depuis ton poste ;
  pour inspecter la base, passer par un bastion ou ouvrir temporairement l'exposition.
- **Jeton du job lisible dans le trigger CRON** par toute personne ayant accès au projet
  Scaleway : acceptable tant que tu y es seul ; rotation par `-replace` (ci-dessus).
- **Script `tofu.sh` écrit pour KeePassXC** : avec KeePass 2 (Windows), il faut l'adapter
  (KPScript) ou migrer la base vers KeePassXC, qui lit le même format `.kdbx`.
- **UI sans authentification** : elle n'expose encore rien ; le login arrive avec T2.
- **Mail ping quotidien** : volontaire pendant T1 pour éprouver le cron ; T5 le remplace par
  le récap (envoi le dimanche, D8 et D16).
