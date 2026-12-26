# État du projet et guide de test local

Point au **23 décembre 2026 au soir**. Plan de référence : `docs/designs/suivi-cadeaux.md`,
section « Liste de tâches consolidée (D18) ».

## Où on en est

### Branches et pull requests

| PR | Branche | État | Contenu |
|---|---|---|---|
| #6 | `claude/plan-local-first` | **fusionnée** | connexion par lien magique, plan révisé D18, compte opérateur au démarrage |
| #7 | `claude/domaine-crud` | **ouverte, à relire** | étape 2 : domaine, API, écrans Angular, test d'étanchéité, compose sous Podman, ce fichier |
| #4 | `claude/vibrant-knuth-cwzdk1` | ouverte, en attente | infra Scaleway (base en VPC, état OpenTofu chiffré, secrets KeePass) : à reprendre à l'étape 5, **ne pas fusionner telle quelle** (elle part d'une ancienne version du plan) |

### Étapes du plan (D18 : les fonctionnalités d'abord en local, le déploiement ensuite)

| Étape | Contenu | État |
|---|---|---|
| 1. Socle local | build unique, compose PostgreSQL + Mailpit, lien magique, opérateur au démarrage | ✅ fait (#6) |
| 2. Domaine et CRUD | personnes, occasions, cibles, cadeaux, écrans, étanchéité entre utilisateurs | ✅ fait (#7, à fusionner) |
| 3. Suggestions IA | `SuggestionPort`, adaptateur Anthropic, adaptateur factice sans clé, bouton « Générer » | ⏭ prochaine |
| 4. Récap | job quotidien, mail du dimanche, date simulée `HORLOGE_FORCEE`, cron dans compose | à faire |
| 5. Déploiement Scaleway | infra de #4, cron réel, JDK 25, démarrage à froid, limite 5 liens/h, clé Anthropic, SPF/DKIM/DMARC | à faire, **avant le 7 février** |

**Point de contrôle le 24 janvier 2027** : si l'étape 5 n'a pas commencé, on gèle les
fonctionnalités et on déploie.

### Ce que l'application sait faire aujourd'hui

- **Connexion** par lien magique (aucun mot de passe). Le compte opérateur (`OPERATEUR_EMAIL`)
  est créé au premier démarrage.
- **Personnes** : nom, tranche d'âge, budget habituel, notes libres (avec avertissement : elles
  partiront vers l'IA à l'étape 3, sans le nom).
- **Occasions** : anniversaire, Noël, Saint-Valentin ou personnalisée ; chaque année ou une seule
  fois (ex. crémaillère). On y rattache des personnes, avec un budget facultatif par personne.
- **Prochaines occasions** : les échéances des 30 jours à un an, avec le nombre de jours restants,
  le budget et un badge « à préparer » (rien d'acheté ni d'offert).
- **Cadeaux d'une occasion pour une personne et une année** (une « cible ») : ajout d'idées,
  statuts Idée → À acheter → Prêt → Offert (ou Écarté), un cran à la fois, retour possible ;
  budget de l'année ; ce qui a déjà été offert à cette personne et ce qui est prévu ailleurs.
- **Saisie après coup** d'une année passée (ex. Noël 2026), depuis la fiche d'une personne.
- **Espaces étanches** : un utilisateur ne voit jamais les données d'un autre (404).

Pas encore là : suggestions IA, mail récapitulatif (l'endpoint du job envoie encore un mail
« ping »), création de comptes invités (M4), page de confidentialité (M7).

### Décisions prises aujourd'hui

- **D18** : fonctionnalités d'abord en local, déploiement Scaleway maintenu avant le 7 février.
- Base de code : la branche `kind-lovelace` (lien magique), pas `vibrant-knuth`.
- Adaptateur IA : écrit dès l'étape 3 ; un adaptateur factice sert tant que la clé Anthropic
  n'existe pas.
- **29 février** : tombe le 28 février les années non bissextiles (R3-12).
- **Flyway conservé** (pas de Liquibase) : verrou PostgreSQL libéré automatiquement, mieux adapté
  au serverless.
- Statuts stockés sans accents (`IDEE`, `A_ACHETER`, `PRET`, `OFFERT`, `ECARTE`).

### Points ouverts

- Relire et fusionner #7.
- Créer une clé Anthropic avant le test réel de l'étape 3 (l'adaptateur factice suffit d'ici là).
- Un compte désactivé n'est contrôlé que par `/api/moi`, pas par chaque requête : à faire avec M4,
  avant toute invitation.
- Points des revues encore ouverts : `TODOS.md` (règle de changement d'email), remarques
  mineures listées dans les deux documents de conception.

## Tester l'application en local

### Prérequis (déjà en place sur ce poste)

- Podman + `podman-compose` (ou Docker + `docker compose`).
- Pour les tests Java : JDK 21 ou plus **avec `javac`** (`java-25-openjdk-devel`), Maven.
- Pour le front en rechargement à chaud seulement : Node 24 (`sudo dnf install nodejs24`).
  Le build Maven télécharge son propre Node, il n'en a pas besoin.

### 1. Lancer l'application complète

```bash
cd suivi-cadeaux
podman-compose up --build        # ou : docker compose up --build
```

- Application : http://localhost:8080
- Mails reçus (Mailpit) : http://localhost:8025

Le premier build prend quelques minutes (Maven, npm, images).

### 2. Se connecter

1. Sur http://localhost:8080, saisir **`moi@localhost`** (valeur de `OPERATEUR_EMAIL` dans
   `docker-compose.yml`) et demander le lien.
2. Ouvrir http://localhost:8025, cliquer le lien du mail, puis **« Me connecter »** sur la page de
   confirmation (un simple clic sur le lien ne connecte pas : c'est voulu, pour les scanners de
   liens des messageries).
3. La session dure 30 jours glissants.

### 3. Parcours de test conseillé

1. **Personnes** → ajouter « Papa » (budget 40) et « Mamie ». Ouvrir Papa, remplir les notes.
2. **Occasions** → ajouter « Noël » (type Noël, date 25/12/2000, chaque année) et
   « Anniversaire de Papa » (date de naissance réelle). Dans chaque occasion, ajouter les personnes.
3. **Prochaines** → Noël 2026 apparaît (J-2 le 23 décembre) ; passer l'horizon à « un an » pour
   voir l'anniversaire.
4. Cliquer une échéance → ajouter deux idées ; faire avancer l'une jusqu'à « Offert » (un cran
   à la fois) ; essayer de revenir en arrière (`← Prêt`) ; écarter l'autre.
5. Ouvrir une **autre** occasion de Papa : la colonne « Déjà offert à Papa » montre le cadeau
   offert à Noël.
6. **Retirer** Papa de Noël (page de l'occasion) : il disparaît des prochaines échéances, mais
   son cadeau offert reste dans son historique. Le **rajouter** : tout revient.
7. Sur la fiche de Papa, **ouvrir une année passée** (ex. Noël 2025) pour saisir un cadeau déjà
   offert.
8. **Supprimer** Mamie : la confirmation annonce le nombre de cadeaux effacés.

### 4. Déclencher le job (encore un mail « ping »)

```bash
curl -X POST -H "X-Job-Token: jeton-local-uniquement-pas-pour-la-prod" \
  http://localhost:8080/internal/jobs/weekly-digest
# 200 : mail « [suivi-cadeaux] ping » visible dans Mailpit · 401 sans jeton
```

### 5. Repartir d'une base vide

```bash
podman-compose down -v           # -v supprime le volume PostgreSQL
podman-compose up --build
```

### 6. Lancer les tests automatiques

```bash
cd suivi-cadeaux
systemctl --user start podman.socket          # une fois par session (Podman seulement)
export DOCKER_HOST=unix:///run/user/$UID/podman/podman.sock TESTCONTAINERS_RYUK_DISABLED=true
mvn verify                                     # front + 59 tests (PostgreSQL via Testcontainers)
mvn -Dskip.frontend verify                     # plus rapide : Java seul
```

Tests à connaître :
- `domaine/DomaineTest` : parcours fonctionnels (cibles à la volée, transitions, historique,
  budgets, retrait et réactivation d'un lien, suppressions).
- `domaine/EtancheiteTest` : un utilisateur ne peut rien lire ni modifier chez l'autre ; **échoue
  si une nouvelle route `/api` n'y est pas ajoutée**.
- `domaine/StatutCadeauTest` : table complète des transitions de statut.

### 7. Test de portabilité (critère de succès du plan)

```bash
cd suivi-cadeaux
./scripts/test-portabilite.sh      # docker compose, sinon podman-compose
```

Il construit l'image, démarre PostgreSQL + Mailpit + l'appli sans aucune variable propre à un
cloud, vérifie le job, le front et la demande de lien, puis arrête tout (`GARDER=1` pour garder
les conteneurs).

### 8. Travailler sur le front avec rechargement à chaud

```bash
# terminal 1 : l'appli (ou podman-compose up)
# terminal 2 :
cd suivi-cadeaux/frontend && npm install && npm start    # http://localhost:4200, /api → :8080
```

### Dépannage

| Symptôme | Cause probable |
|---|---|
| `short-name resolution enforced` | image sans registre sous Podman : les noms doivent commencer par `docker.io/` |
| `release version 21 not supported` | JDK sans `javac` : installer `java-25-openjdk-devel` |
| Tests : `Could not find a valid Docker environment` | socket Podman non démarré ou `DOCKER_HOST` absent (voir §6) |
| Démarrage refusé « OPERATEUR_EMAIL … ne correspond à aucun compte » | la base contient déjà un autre opérateur : corriger la variable ou `down -v` |
| Port 8080 déjà pris | une autre instance tourne (`podman ps`, puis `podman stop …`) |

## Reprendre demain

1. Relire et fusionner **#7**.
2. Demander l'**étape 3** (suggestions IA) : nouvelle branche depuis `main`, migration `V6`,
   adaptateur factice par défaut.
