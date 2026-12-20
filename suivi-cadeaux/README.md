# suivi-cadeaux

Outil de suivi de cadeaux avec suggestions IA poussées par mail, pour quatre utilisateurs aux
espaces étanches.
Conception : [`docs/designs/suivi-cadeaux.md`](../docs/designs/suivi-cadeaux.md), amendée par
[`docs/designs/suivi-cadeaux-multi-utilisateur.md`](../docs/designs/suivi-cadeaux-multi-utilisateur.md)
(décisions M1 à M12).

État : **squelette déployable + T1 multi-utilisateur (connexion par lien magique)**.
Spring Boot + Angular dans un seul build, image OCI, Flyway, environnement local
(PostgreSQL + Mailpit), module OpenTofu Scaleway, CI GitHub Actions.

- L'endpoint `/internal/jobs/weekly-digest` est encore factice : il envoie un mail « ping »
  qui prouve la chaîne complète cron → conteneur → PostgreSQL → SMTP.
- Modèle d'identité (M1) : tables `utilisateur` et `identite`, indépendantes du fournisseur
  de connexion.
- Connexion par lien magique (M3) : voir plus bas.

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
| `APP_PUBLIC_URL` | oui | URL publique (`https://hote`, sans barre finale) : base des liens magiques |
| `SESSION_COOKIE_SECURE` | non (`true`) | `false` seulement pour un essai en http hors `localhost` |

L'application refuse de démarrer si `JOB_TOKEN`, `APP_PUBLIC_URL`, `MAIL_FROM` ou `MAIL_TO`
manque.

## Connexion par lien magique (T1, M3)

1. L'utilisateur saisit son email sur la page d'accueil (`POST /api/auth/lien-magique`).
2. Si le compte existe et est actif, il reçoit un mail avec un lien
   `APP_PUBLIC_URL/login/ott?token=…`, valable 15 minutes, à usage unique. Sinon : même
   réponse (202), **aucun mail, aucun jeton stocké**.
3. Le lien ouvre une page de confirmation ; le bouton envoie le jeton par POST. Un GET ne
   connecte jamais (les scanners de liens des messageries ouvrent les liens).
4. La session (Spring Session JDBC, 30 jours glissants) est en base : elle survit au
   passage à zéro du conteneur. Le nom de principal est l'**id** de l'utilisateur.

Points qui comptent :

- Le lien est construit sur `APP_PUBLIC_URL`, jamais sur l'en-tête `Host`.
- Les jetons sont dans la table `one_time_tokens` (`JdbcOneTimeTokenService`).
- Tout `/api/**` exige une session, sauf `/api/info` et la demande de lien. `/internal/**` est
  exempté de CSRF et protégé par son jeton.

**Créer un compte avant T3 et les endpoints d'administration (M4)** : il n'existe encore aucun
moyen applicatif. En attendant, en SQL (l'email doit être en minuscules) :

```sql
insert into utilisateur (email, nom_affiche, operateur) values ('moi@exemple.fr', 'Moi', true);
insert into identite (utilisateur_id, fournisseur, sujet)
  select id, 'EMAIL', email from utilisateur where email = 'moi@exemple.fr';
```

En local : `docker compose exec db psql -U cadeaux cadeaux`, puis ouvrir http://localhost:8080,
saisir l'email et lire le mail dans Mailpit (http://localhost:8025).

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

- **Base exposée publiquement** (D12) : endpoint public, TLS imposé par `sslmode=require`,
  mot de passe aléatoire de 32 caractères. `require` chiffre mais ne vérifie pas le
  certificat du serveur. Durcissement possible : réseau privé VPC entre conteneur et base,
  ou `sslmode=verify-full` avec le certificat de l'instance.
- **État OpenTofu local** : il contient les mots de passe et le jeton. Ne jamais le committer ;
  passer à un backend S3 (Object Storage Scaleway) si la CI doit déployer.
- **Pas de limite de demandes de lien** (5 par email et par heure, tâche T2) ni de compteur de
  liens non envoyés (C-T3) : tant qu'ils manquent, ne pas ouvrir l'application à d'autres.
- **Pas de création de compte par l'application** : compte opérateur au démarrage (T3) et
  endpoints d'administration (M4) restent à faire ; voir « Créer un compte » ci-dessus.
- **JDK 21** : le plan fixe JDK 25 (C7) pour le cache AOT de la mesure de démarrage à froid
  (M8) ; non fait ici.
- **Mail ping quotidien** : volontaire pendant T1 pour éprouver le cron ; T5 le remplace par
  le récap (envoi le dimanche, D8 et D16).
