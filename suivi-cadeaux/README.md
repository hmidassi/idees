# suivi-cadeaux

Outil de suivi de cadeaux avec suggestions IA poussées par mail, pour quatre utilisateurs aux
espaces étanches.
Conception : [`docs/designs/suivi-cadeaux.md`](../docs/designs/suivi-cadeaux.md), amendée par
[`docs/designs/suivi-cadeaux-multi-utilisateur.md`](../docs/designs/suivi-cadeaux-multi-utilisateur.md)
(décisions M1 à M12).

État : **étape 3 livrée** (plan révisé D18, `docs/designs/suivi-cadeaux.md`, « Liste de tâches
consolidée »). Spring Boot + Angular dans un seul build, image OCI, Flyway, environnement local
(PostgreSQL + Mailpit), module OpenTofu Scaleway, CI GitHub Actions.

- Connexion par lien magique (M3) ; compte opérateur créé au démarrage (M4).
- Domaine : personnes, occasions (annuelles ou uniques), cibles (une occasion pour une personne
  une année donnée), cadeaux et leurs statuts (Idée → À acheter → Prêt → Offert, ou Écarté ;
  retour d'un cran possible). Historique de ce qui a déjà été offert à chaque personne.
- Espaces étanches entre utilisateurs (M2) : toute ressource d'autrui répond 404, vérifié par
  `EtancheiteTest`, qui échoue si une route `/api` n'est pas couverte.
- L'endpoint `/internal/jobs/weekly-digest` est encore factice (mail « ping ») : le récap arrive
  à l'étape 4.
- Suggestions IA à la demande : bouton « Générer des idées » sur une cible (voir plus bas).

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
| `OPERATEUR_EMAIL` | oui | compte opérateur créé ou rapproché au démarrage (M4) |
| `OPERATEUR_NOM` | non | nom affiché si le compte opérateur est créé |
| `APP_PUBLIC_URL` | oui | URL publique (`https://hote`, sans barre finale) : base des liens magiques |
| `SESSION_COOKIE_SECURE` | non (`true`) | `false` seulement pour un essai en http hors `localhost` |
| `ANTHROPIC_API_KEY` | non | clé de l'API Claude ; absente, des idées d'exemple sont servies sans réseau |
| `IA_MODELE` | non (`claude-opus-5-6`) | modèle utilisé pour les suggestions |
| `IA_LIMITE_PAR_JOUR` | non (10) | générations à la demande par utilisateur et par jour |
| `ANTHROPIC_BASE_URL` | non | autre adresse d'API (tests, passerelle) |

L'application refuse de démarrer si `JOB_TOKEN`, `APP_PUBLIC_URL`, `OPERATEUR_EMAIL`,
`MAIL_FROM` ou `MAIL_TO` manque.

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

**Compte opérateur (M4)** : au démarrage, l'application crée ou rapproche le compte désigné
par `OPERATEUR_EMAIL` (nom affiché : `OPERATEUR_NOM`, par défaut la partie avant `@`). Si un
compte a cet email, il devient opérateur ; si la base n'a pas d'opérateur, il est créé ; si un
autre opérateur existe déjà, le démarrage est refusé (faute de frappe probable).

En local : `docker compose up --build`, ouvrir http://localhost:8080, saisir `moi@localhost`
(ou la valeur de `OPERATEUR_EMAIL`) et lire le lien dans Mailpit (http://localhost:8025).
Les autres comptes (M4, endpoints d'administration) restent à faire.

## API du domaine (session requise, CSRF par cookie)

| Route | Rôle |
|---|---|
| `GET /api/prochaines?jours=60` | cibles des N prochains jours (1 à 366), créées à la volée |
| `GET/POST /api/personnes`, `GET/PUT/DELETE /api/personnes/{id}` | fiches |
| `GET /api/personnes/{id}/suppression` | nombre de cadeaux qu'effacerait la suppression |
| `GET /api/personnes/{id}/cibles` | toutes les cibles d'une personne |
| `GET/POST /api/occasions`, `GET/PUT/DELETE /api/occasions/{id}` (+ `/suppression`) | occasions |
| `POST /api/occasions/{id}/personnes`, `DELETE …/personnes/{personneId}` | rattacher, retirer (désactive si historique) |
| `POST /api/cibles` | ouvrir une cible pour une année donnée (ex. saisir Noël 2026 après coup) |
| `GET /api/cibles/{id}`, `PUT /api/cibles/{id}/budget` | détail (cadeaux, historique, engagés), budget de l'année |
| `POST /api/cibles/{id}/cadeaux`, `PUT/DELETE /api/cadeaux/{id}`, `POST /api/cadeaux/{id}/statut` | cadeaux |
| `POST /api/cibles/{id}/suggestions` | générer 3 idées par l'IA (statut Idée, source IA) |

Erreurs au format RFC 9457 (`detail` lisible) : 400 saisie invalide, 404 absent ou à autrui,
409 transition de statut refusée ou personne retirée de l'occasion, 429 quota IA du jour atteint,
503 suggestions indisponibles.

## Suggestions IA (étape 3)

- **Port et adaptateurs** : le domaine ne connaît que `SuggestionPort`. `IaConfig` choisit
  `SuggestionsAnthropic` (SDK Java officiel) si `ANTHROPIC_API_KEY` est définie, sinon
  `SuggestionsFactices` ; le choix est journalisé au démarrage.
- **Ce qui part chez Anthropic (D7)** : type d'occasion, tranche d'âge, budget, notes, libellés
  des cadeaux offerts, prévus, proposés, et des 30 derniers écartés. Jamais le champ nom, ni
  une date, ni le libellé de l'occasion. Les notes et libellés partent tels quels.
- **Sortie structurée** : schéma JSON imposé, puis validation Java (3 idées, fourchette de prix
  cohérente). Réponse invalide : un réessai, puis 503.
- **Régénérer** ajoute 3 idées nouvelles ; celles déjà présentes sont conservées et exclues.
- **Coût** : chaque lot réussi est journalisé dans `generation` (modèle, jetons). Le quota compte
  toute demande, même en échec (table `compteur`, incrément atomique). Coût par utilisateur :

  ```sql
  select op.utilisateur_id, g.modele, count(*), sum(g.jetons_entree), sum(g.jetons_sortie)
  from generation g join cible c on c.id = g.cible_id
  join occasion_personne op on op.id = c.occasion_personne_id group by 1, 2;
  ```

## Développer

Prérequis : JDK 21 ou plus (avec `javac`), Maven, Docker ou Podman (pour Testcontainers et compose).
Avec Podman : `systemctl --user start podman.socket`, puis
`export DOCKER_HOST=unix:///run/user/$UID/podman/podman.sock TESTCONTAINERS_RYUK_DISABLED=true`.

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
- **Pas de création de compte invité** : seul le compte opérateur est créé (au démarrage) ;
  les endpoints d'administration (M4) restent à faire.
- **JDK 21** : le plan fixe JDK 25 (C7) pour le cache AOT de la mesure de démarrage à froid
  (M8) ; non fait ici.
- **Mail ping quotidien** : volontaire pendant T1 pour éprouver le cron ; T5 le remplace par
  le récap (envoi le dimanche, D8 et D16).
