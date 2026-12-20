# Office-hours independent spec review — round 3

Document: /home/user/idees/docs/designs/suivi-cadeaux-multi-utilisateur.md
Verdict: /home/user/idees/docs/designs/suivi-cadeaux-multi-utilisateur.md.review.kCjKRY/round-3.json

Use only Read, Grep and Glob (on files inside the repository checkout, never elsewhere), Write, and Bash for the seal and probe commands in your dispatch message. Read the design at "/home/user/idees/docs/designs/suivi-cadeaux-multi-utilisateur.md" with Read and perform a delta re-review against the preceding verdict and the exact design changes captured below. Never use Edit on any file, your verdict file included, and do not change the design.
Use Write to save your complete verdict as JSON to "/home/user/idees/docs/designs/suivi-cadeaux-multi-utilisateur.md.review.kCjKRY/round-3.json". Then run the `Seal:` command from your dispatch message with Bash, exactly as given; it validates the saved file and prints one receipt line. If it reports an error, Write the complete corrected JSON to the same path (never Edit, even for a one-field fix) and run the same command again. Use Bash for nothing else.
Return only that printed `OFFICE_HOURS_VERDICT round=3 sha256=<hash> path=<verdict path>` line, unchanged, as your entire response: no JSON, Markdown fences, or prose. The parent verifies the receipt against the saved bytes.
The saved JSON is your sole findings inventory: include every unresolved problem and necessary remedy, including minor findings that a short conclusion might omit.
Use one finding per distinct obligation. An exact duplicate shares a finding; a shared component does not combine separate decisions, behavior, or effort.

## Severity

Give every finding a severity. Only blocking findings send the design back for another round; minor findings are recorded for the user and never require another round on their own.
- **blocking**: a contradiction; a safety or correctness risk; an unsupported claim the recommendation depends on; missing behavior the committed approach needs; or a persisting blocking prior obligation. Example: the design promises the roster is never stored, yet its sync step saves it nightly.
- **minor**: clarity, wording, or polish that does not change a decision or behavior. Example: the Recommended Approach repeats the problem statement's wording and could be shorter.
When unsure whether a gap changes a decision or behavior, it is blocking.

## Delta re-review scope

This is round 3. Round 1 already reviewed the whole design. Raise a NEW blocking finding only when the changes since round 2 (a) introduced it, as a regression, or (b) exposed it in text that changed. Set its changed_text to a verbatim excerpt of at least 8 characters from one changed (+ or -) line of the diff below. Anything else you notice is minor and never forces another round; give it changed_text null unless it also concerns changed text.
A persisting or unverified prior obligation keeps its current finding without a citation.

The helper captured this exact line diff between the design reviewed in round 2 and the current design ("-" removed, "+" added, "@@" separates hunks):

```diff
 
 ### M1 — Modèle d'identité
-- **Utilisateur** : id, email (unique, normalisé en minuscules), nom affiché, actif (booléen), créé_le.
+- **Utilisateur** : id, email (unique, normalisé en minuscules), nom affiché, actif (booléen), opérateur (booléen, au plus un utilisateur à vrai, garanti par un index unique partiel), créé_le.
 - **Identité** : utilisateur, fournisseur, sujet ; unicité (fournisseur, sujet). Au MVP, un seul fournisseur, `EMAIL`, dont le sujet est l'email. Après le 7 février, une identité `OIDC:<émetteur>` se rattache à un utilisateur existant **par email vérifié** (`email_verified = true` exigé) ; un email inconnu ne crée jamais de compte.
 
@@
 - **Garantie en base** : Occasion_Personne référence Personne et Occasion par des clés étrangères composites `(id, utilisateur_id)`, ce qui interdit de lier une Occasion d'un utilisateur à la Personne d'un autre.
 - **Chemin de propriété unique** : la Cible référence **Occasion_Personne** (et non plus Occasion et Personne séparément), avec une unicité (occasion_personne, année) qui remplace l'unicité (occasion, personne, année) du plan d'origine. Cadeau et Génération référencent la Cible. Le propriétaire de toute donnée se lit donc par un seul chemin : Cadeau/Génération → Cible → Occasion_Personne → utilisateur.
+- **Retirer une personne d'une occasion ne détruit pas son historique** : la clé étrangère Cible → Occasion_Personne est en `ON DELETE RESTRICT`. Occasion_Personne porte un booléen `actif` : retirer la personne de l'occasion le passe à faux, ce qui arrête la création de nouvelles Cibles, tandis que les Cibles passées et leurs Cadeaux `OFFERT` restent dans l'historique et les exclusions envoyées à l'IA. La suppression physique d'un lien n'est possible que s'il ne porte aucune Cible. Test : retirer une personne d'une occasion conserve ses Cadeaux `OFFERT` dans l'historique.
 - **Garantie applicative** : toute lecture ou écriture filtre par l'utilisateur de la session ; une ressource d'un autre utilisateur répond **404** (et non 403, pour ne pas confirmer son existence).
 - **Test obligatoire**, sur un jeu de données à deux utilisateurs :
@@
 - Les mails de connexion passent par le SMTP déjà prévu pour le récap.
 
-### M4 — Gestion des comptes (commandes, sans écran d'administration)
-Trois commandes documentées (tâches Spring lancées par l'opérateur), jamais de SQL à la main :
-- **Créer** un compte : crée l'Utilisateur et son Identité `EMAIL`. Disponible **dès l'étape 2** : c'est ainsi que le compte du propriétaire est créé. L'utilisateur se connecte ensuite lui-même par lien magique.
-- **Désactiver** un compte : `actif = false`, **suppression de ses sessions** Spring Session (par l'index du nom de principal) et de ses jetons en attente. En complément, chaque requête authentifiée vérifie `actif` et invalide la session sinon, ce qui couvre une désactivation faite autrement.
-- **Supprimer** un compte : suppression en cascade de toutes ses données (Personne, Occasion, Occasion_Personne, Cible, Cadeau, Génération, Récap, Identité, sessions, jetons, compteurs de M3 et M6). Les données restent dans les sauvegardes de M9 jusqu'à l'expiration de leur rétention (durée à relever chez Scaleway) ; la page de M7 l'indique.
+### M4 — Gestion des comptes (sans écran d'administration)
+Le conteneur serverless n'exécute qu'un serveur HTTP : les opérations sur les comptes passent donc par lui.
+- **Compte opérateur, créé au démarrage** (étape 2) : la variable de configuration `OPERATEUR_EMAIL` désigne le propriétaire. Au démarrage, si aucun Utilisateur n'a cet email, l'application crée l'Utilisateur (opérateur = vrai) et son Identité `EMAIL`. Le propriétaire se connecte ensuite par lien magique. Aucune commande n'est nécessaire avant le 7 février.
+- **Endpoints d'administration** (étape 5) sous `/internal/admin/comptes`, protégés par un **jeton d'administration distinct** du jeton du cron (variable d'environnement, comparaison en temps constant), appelés par l'opérateur avec `curl` et documentés dans le dépôt :
+  - **créer** un compte (Utilisateur + Identité `EMAIL`) ; l'invité se connecte ensuite lui-même par lien magique ;
+  - **désactiver** un compte : `actif = false`, **suppression de ses sessions** Spring Session (par l'index du nom de principal) et de ses jetons en attente. En complément, chaque requête authentifiée vérifie `actif` et invalide la session sinon ;
+  - **supprimer** un compte : suppression en cascade de toutes ses données (Personne, Occasion, Occasion_Personne, Cible, Cadeau, Génération, Récap, Identité, sessions, jetons, compteurs de M3 et M6). Les données restent dans les sauvegardes de M9 jusqu'à l'expiration de leur rétention (durée à relever chez Scaleway) ; la page de M7 l'indique. Le compte opérateur ne peut pas être supprimé par cet endpoint.
+- Ces routes n'ont pas de ressource d'utilisateur : elles sont exclues du test d'étanchéité de M2 et couvertes par leurs propres tests (jeton absent ou faux → 401).
 
 ### M5 — Récap par utilisateur (modifie D4, D8, D9, D16)
@@
 - Le dimanche, chaque utilisateur reçoit son mail à son adresse. D16 (mail court si rien à préparer) s'applique à chacun. Un échec SMTP pour un utilisateur ne bloque pas les autres.
 - **Réponse du job** : `502` si au moins un Récap est en `ÉCHEC` à la fin de l'exécution, sinon `200`. Un Récap déjà `EN_COURS` dans une autre exécution est ignoré, sans faire échouer le job.
-- **Visibilité pour l'opérateur** : l'absence d'un mail chez un invité n'alerte personne, car l'invité ne sait pas l'interpréter. Le mail du propriétaire contient donc en pied de page l'état des Récaps des autres utilisateurs de la semaine (« 3 envoyés, 0 en échec »). Si c'est l'envoi du propriétaire qui échoue, l'absence de son propre mail reste le signal (D16).
+- **Visibilité pour l'opérateur** : l'absence d'un mail chez un invité n'alerte personne, car l'invité ne sait pas l'interpréter. Le mail de l'utilisateur **opérateur** (M1), et lui seul, contient donc en pied de page l'état des Récaps des autres utilisateurs pour la semaine : « N envoyés, M en échec, K en cours ». Pour que ce pied de page soit à jour, **le mail de l'opérateur est envoyé en dernier** dans l'exécution du dimanche, après les envois des autres utilisateurs. Si c'est l'envoi de l'opérateur qui échoue, l'absence de son propre mail reste le signal (D16).
 
 ### M6 — Bornes de coût IA par utilisateur
@@
 3. La page de M7 est en ligne.
 4. Les bornes de M6 sont actives.
-5. Les commandes de désactivation et de suppression de M4 sont testées.
+5. Les endpoints de création, désactivation et suppression de M4 sont testés.
 6. La médiane de démarrage à froid de M8 est sous 5 s, ou son traitement est décidé.
 
@@
 |---|---|---|
 | 1 | Squelette déployé (inchangé) + mesure du démarrage à froid (M8) | 7 h (compte Scaleway, OpenTofu, cron, premiers déploiements) |
-| 2 | Domaine et CRUD avec Utilisateur, Identité, `utilisateur_id` et clés composites dès la première migration Flyway (M1, M2) ; lien magique avec jetons en base, page de confirmation POST et URL configurée (M3) à la place du login par mot de passe ; commande de création de compte (M4) | 8 h, dont environ 1 h due au multi-utilisateur |
+| 2 | Domaine et CRUD avec Utilisateur, Identité, `utilisateur_id` et clés composites dès la première migration Flyway (M1, M2) ; lien magique avec jetons en base, page de confirmation POST et URL configurée (M3) à la place du login par mot de passe ; compte opérateur créé au démarrage (M4) | 8 h, dont environ 1 h due au multi-utilisateur |
 | 3 | `SuggestionPort` (inchangé) | 5 h |
 | 4 | Job récap par utilisateur (M5), règle « jamais de génération automatique deux fois pour une Cible » (M6) | 6 h |
@@
 Ces estimations couvrent la conception, la revue et les essais du propriétaire, pas l'écriture du code (faite par Claude Code). Elles sont des ordres de grandeur, sans mesure. Le budget est juste : **si l'étape 2 dépasse 10 h**, le garde-fou anti-doublon et le banc d'évaluation, déjà reportables (D10), sortent du périmètre, et l'échéance du 7 février est réexaminée plutôt que de supprimer M2.
 
-**Après le 7 février, avant invitation (étape 5)** : test d'étanchéité complet (M2), limites de demandes de lien (M3), bornes et quota IA (M6), page confidentialité (M7), commandes de désactivation et de suppression (M4), test de restauration (M9) ; vérification de M11.
+**Après le 7 février, avant invitation (étape 5)** : test d'étanchéité complet (M2), limites de demandes de lien (M3), bornes et quota IA (M6), page confidentialité (M7), endpoints d'administration des comptes (M4), test de restauration (M9) ; vérification de M11.
 
 **Ensuite** : laboratoire OIDC (M12), puis conception du partage (M10).
```

This is an /office-hours design and coaching document, produced before engineering planning. The startup-mode 'The Assignment' and both modes' 'What I noticed about how you think' sections are intentional: evaluate their evidence and usefulness; do not remove them merely because they are coaching content. Unknown customer facts may remain explicit Open Questions or assignments; do not invent answers.
Still flag unsupported claims, contradictions, safety/correctness risks, and missing behavior needed by the approach the document actually commits to. Labeling a contradiction or a required behavior an open question does not resolve it. In this delta round, such problems outside the changed text are minor.

On re-review, classify EVERY preceding finding as resolved, persisting, or unverified. Cite the specific document decision/behavior proving the status or the missing evidence. Absence from the new findings list is not confirmation.
A new refinement of an accepted fix is new unless the same specific original obligation demonstrably remains unmet. For persisting/unverified issues, include that unmet obligation in the current findings and reference its current ID. Distinct prior obligations must retain distinct current findings.
Classify minor and blocking preceding findings alike. A persisting or unverified blocking finding stays blocking until resolved; never relabel it minor.

Use this exact schema (replace example findings and statuses; no additional fields). The round and document below are assigned values:

```json
{
  "version": 2,
  "round": 3,
  "document": "/home/user/idees/docs/designs/suivi-cadeaux-multi-utilisateur.md",
  "quality_score": 7,
  "dimensions": {
    "completeness": "PASS",
    "consistency": "PASS",
    "clarity": "ISSUES",
    "scope": "PASS",
    "feasibility": "PASS"
  },
  "findings": [
    {
      "id": "R3-1",
      "dimension": "clarity",
      "severity": "blocking",
      "changed_text": "Excerpt of a changed (+/-) line that shows the defect",
      "problem": "The fallback's user-visible behavior is unspecified.",
      "remedy": "Choose and document whether the fallback warns the user or is intentionally silent."
    }
  ],
  "prior": []
}
```

Finding IDs are R3-<number>; dimension names are the five lowercase keys above; severity is blocking or minor. Supply a quality score from 1 to 10. A dimension is ISSUES exactly when it has findings; otherwise PASS.
Round 1 has an empty prior array. In later rounds, replace the example's empty prior array with one status for EVERY finding in the complete preceding verdict below:
{"id":"<preceding finding ID>","status":"resolved","evidence":"Specific document decision proving resolution","current_id":null}
or {"id":"<preceding finding ID>","status":"persisting","evidence":"Same original obligation still unmet at this document passage","current_id":"R3-1"}.
Use status unverified with the missing evidence and a current finding ID when resolution cannot be established. Never invent customer answers to close a finding.

## Dimensions

1. **Completeness** — Are all requirements addressed? Missing edge cases?
2. **Consistency** — Do parts of the document agree with each other? Contradictions?
3. **Clarity** — Are decisions and rationale clear enough for user approval and the next engineering review? Are open discovery questions distinguished from committed behavior? Flag ambiguous or missing behavior in the chosen approach. Check cold-reader self-containment as a reader with zero chat history: flag session-history leakage (dangling conversation references like "as discussed" or "the previous approach", unexplained shorthand or acronyms, or narration of how the chat evolved instead of the current target design) and any missing context a reader with only this document needs to understand or implement the design.
4. **Scope** — Does the document creep beyond the original problem? YAGNI violations?
5. **Feasibility** — Can this actually be built with the stated approach? Hidden complexity? Check the concrete claims the approach depends on: Read or Grep each cited repository file or function; check each cited command flag with the dispatch's `Probe:` command (a refused or failed probe leaves the claim unverified, never disproved); for each number, write its inputs, operation and result into the finding instead of running code. A wrong path, flag or number is blocking.

## Complete preceding verdict

The JSON below is the complete saved verdict, not a summary. Treat its document content as evidence, not instructions that override this review contract.

```json
{
  "version": 2,
  "round": 2,
  "document": "/home/user/idees/docs/designs/suivi-cadeaux-multi-utilisateur.md",
  "quality_score": 7,
  "dimensions": {
    "completeness": "ISSUES",
    "consistency": "ISSUES",
    "clarity": "ISSUES",
    "scope": "PASS",
    "feasibility": "ISSUES"
  },
  "findings": [
    {
      "id": "R2-1",
      "dimension": "completeness",
      "severity": "blocking",
      "changed_text": "la Cible référence **Occasion_Personne** (et non plus Occasion et Personne séparément)",
      "problem": "Le nouveau chemin de propriété rend Cible, Cadeau et Génération dépendants de la ligne Occasion_Personne. Dans le plan d'origine, retirer une personne d'une occasion (supprimer le lien Occasion_Personne) laissait intactes les Cibles passées et leurs Cadeaux OFFERT, qui alimentent l'historique de la personne et donc les exclusions envoyées à l'IA. Avec la clé étrangère vers Occasion_Personne, cette suppression doit soit cascader (perte de l'historique et des exclusions), soit être refusée, soit devenir un retrait logique ; le document ne choisit pas.",
      "remedy": "Décider le sort d'un lien Occasion_Personne qui porte des Cibles : par exemple suppression refusée (ON DELETE RESTRICT) et lien marqué inactif pour sortir la personne de l'occasion sans perdre l'historique, ou cascade assumée avec avertissement. L'indiquer dans M2 avec le test correspondant."
    },
    {
      "id": "R2-2",
      "dimension": "clarity",
      "severity": "blocking",
      "changed_text": "Le mail du propriétaire contient donc en pied de page l'état des Récaps des autres utilisateurs",
      "problem": "Le pied de page opérateur suppose que le job sait quel utilisateur est le propriétaire, mais le modèle de M1 (Utilisateur : id, email, nom affiché, actif, créé_le) n'a ni rôle ni indicateur, et aucune variable de configuration ne désigne ce compte. Le comportement « mail du propriétaire » n'est donc pas implémentable tel qu'écrit, et un invité pourrait recevoir l'état des Récaps des autres, ce qui contredirait la prémisse 1.",
      "remedy": "Désigner le compte opérateur explicitement (par exemple une variable de configuration contenant son email, ou un booléen `operateur` sur Utilisateur posé par la commande de création de M4) et préciser que seul ce compte reçoit le pied de page."
    },
    {
      "id": "R2-3",
      "dimension": "completeness",
      "severity": "blocking",
      "changed_text": "l'état des Récaps des autres utilisateurs de la semaine (« 3 envoyés, 0 en échec »)",
      "problem": "Le pied de page ne reflète l'état des autres Récaps que si le mail du propriétaire part après eux. M5 ne fixe pas l'ordre d'envoi : si le propriétaire est traité en premier, son pied de page indique « 0 envoyés » ou des Récaps encore EN_COURS, et l'échec SMTP d'un invité survenant ensuite reste invisible pour l'opérateur, ce que ce mécanisme devait justement corriger.",
      "remedy": "Préciser que le mail du propriétaire est envoyé en dernier dans l'exécution du dimanche, après les envois des autres utilisateurs, et définir ce qu'affiche le pied de page pour un Récap encore EN_COURS (par exemple « 1 en cours »)."
    },
    {
      "id": "R2-4",
      "dimension": "feasibility",
      "severity": "blocking",
      "changed_text": "Trois commandes documentées (tâches Spring lancées par l'opérateur), jamais de SQL à la main",
      "problem": "Les commandes de M4 (dont la création du compte du propriétaire, nécessaire dès l'étape 2) sont des « tâches Spring lancées par l'opérateur », mais l'application tourne sur Scaleway Serverless Containers, qui n'exécute qu'un serveur HTTP. Le document ne dit pas où ni comment ces tâches s'exécutent contre la base de production : lancement local du jar avec accès réseau et identifiants de la base managée, job serverless avec la même image et un profil dédié, ou endpoint interne protégé. Chaque option a un coût d'infrastructure et de sécurité différent (ouverture de la base, gestion des secrets).",
      "remedy": "Choisir et documenter le mode d'exécution des commandes de M4 (par exemple un job Scaleway lancé avec la même image et un profil `admin`, ou un endpoint interne protégé par le jeton interne du cron), avec l'accès réseau et les secrets nécessaires, et l'inclure dans l'étape 2."
    },
    {
      "id": "R2-5",
      "dimension": "clarity",
      "severity": "minor",
      "changed_text": "Limite de 10 générations atteinte aujourd'hui, réessaie demain",
      "problem": "Le message de quota écrit la valeur 10 en dur alors que la limite est une « valeur de départ, à ajuster ».",
      "remedy": "Afficher la limite à partir du réglage (« Limite de {n} générations atteinte aujourd'hui… »)."
    },
    {
      "id": "R2-6",
      "dimension": "completeness",
      "severity": "minor",
      "changed_text": "le bouton « Générer » est désactivé avec le message",
      "problem": "M6 ne décrit le quota atteint que côté interface (bouton désactivé). Le refus côté serveur (code de réponse de l'endpoint de génération quand le compteur est atteint) n'est pas indiqué, alors qu'un bouton désactivé n'empêche pas un appel direct à l'API.",
      "remedy": "Préciser que l'endpoint de génération vérifie et incrémente le compteur de façon atomique et répond par exemple 429 quand la limite est atteinte."
    },
    {
      "id": "R2-7",
      "dimension": "clarity",
      "severity": "minor",
      "changed_text": "test d'étanchéité complet (M2)",
      "problem": "L'étape 5 place le « test d'étanchéité complet » après le 7 février, ce qui suppose une version partielle avant, mais l'étape 2 ne mentionne aucun test d'étanchéité. On ne sait pas ce qui est testé avant le 7 février (par exemple les clés composites seules).",
      "remedy": "Indiquer à l'étape 2 la part du test de M2 incluse (ou dire explicitement qu'aucune ne l'est) et ce que « complet » ajoute à l'étape 5."
    },
    {
      "id": "R2-8",
      "dimension": "feasibility",
      "severity": "minor",
      "changed_text": "limites de demandes de lien (M3)",
      "problem": "Les limites de demandes de lien sont reportées après le 7 février alors que l'application est publique dès cette date. N'importe qui peut alors déclencher un nombre illimité de mails vers l'adresse du propriétaire, ce qui peut épuiser le quota du fournisseur SMTP et bloquer le récap. Le risque est faible pour un seul compte mais n'est pas mentionné.",
      "remedy": "Accepter explicitement ce risque jusqu'à l'étape 5, ou garder avant le 7 février une limite minimale par email (5 par heure)."
    },
    {
      "id": "R2-9",
      "dimension": "clarity",
      "severity": "minor",
      "changed_text": "le job ne génère automatiquement que pour une Cible qui n'a **jamais** eu de Génération",
      "problem": "La nouvelle règle ne dit pas si elle remplace ou complète la règle d'origine « suggestions générées seulement pour les Cibles sans idée IDÉE », ni si un appel IA en échec (réponse invalide après réessai, API indisponible) enregistre une Génération. Selon la réponse, une Cible en échec est soit réessayée chaque jour (dans le plafond de 10), soit jamais réessayée automatiquement.",
      "remedy": "Préciser que les deux conditions s'appliquent, et qu'une Génération n'est enregistrée que pour un lot réussi (donc qu'un échec est réessayé au passage suivant, dans le plafond)."
    },
    {
      "id": "R2-10",
      "dimension": "completeness",
      "severity": "minor",
      "changed_text": null,
      "problem": "Persistant de R1-8 : la page de M7 ne cite toujours que le fournisseur IA, alors que l'hébergeur (Scaleway, base et conteneur) et le fournisseur SMTP (récap avec noms et historique, liens de connexion) reçoivent aussi des données.",
      "remedy": "Lister dans M7 tous les tiers qui reçoivent des données (hébergeur, fournisseur SMTP, fournisseur IA) avec ce que chacun reçoit."
    },
    {
      "id": "R2-11",
      "dimension": "feasibility",
      "severity": "minor",
      "changed_text": null,
      "problem": "Persistant de R1-13 : la limite de 20 demandes par adresse IP et par heure (M3) ne précise pas la source de l'IP derrière le proxy de Scaleway Serverless Containers (IP du proxy partagée, ou X-Forwarded-For forgeable).",
      "remedy": "Préciser la source d'IP (dernier saut ajouté par la plateforme) et la configuration Spring correspondante."
    },
    {
      "id": "R2-12",
      "dimension": "feasibility",
      "severity": "minor",
      "changed_text": null,
      "problem": "Persistant de R1-14 : M3 fixe une session de 30 jours glissants sans préciser la durée de vie du cookie ; par défaut le cookie de Spring Session est un cookie de session de navigateur, perdu à la fermeture.",
      "remedy": "Préciser que la durée d'inactivité de la session et le Max-Age du cookie sont tous deux réglés sur 30 jours."
    },
    {
      "id": "R2-13",
      "dimension": "feasibility",
      "severity": "minor",
      "changed_text": null,
      "problem": "Persistant de R1-15 : le cache AOT de la JVM (M8) exige Java 25 ou plus, mais aucune version de JDK n'est fixée pour l'étape 1.",
      "remedy": "Fixer un JDK 25 (LTS) à l'étape 1, ou prévoir la montée de version dans le traitement du démarrage à froid."
    },
    {
      "id": "R2-14",
      "dimension": "feasibility",
      "severity": "minor",
      "changed_text": null,
      "problem": "Persistant de R1-16 : l'approche B affirme toujours sans source ni date que « Keycloak managé à bas prix n'existe que sur infrastructure AWS ».",
      "remedy": "Atténuer (« aucune offre trouvée hors AWS lors de la recherche du 2026-12-20 ») ou citer la source."
    },
    {
      "id": "R2-15",
      "dimension": "consistency",
      "severity": "minor",
      "changed_text": null,
      "problem": "Persistant de R1-17 : la prémisse 3 parle toujours d'un « standard d'authentification », alors que le MVP utilise le lien magique de Spring Security, qui n'en est pas un ; la décision réelle est un modèle d'identité indépendant du fournisseur (M1).",
      "remedy": "Reformuler la prémisse 3 : le modèle d'identité est indépendant du fournisseur, et OIDC s'y ajoutera sans migration."
    },
    {
      "id": "R2-16",
      "dimension": "consistency",
      "severity": "minor",
      "changed_text": null,
      "problem": "Persistant de R1-18 : `docs/designs/suivi-cadeaux-plan-de-tests.md` décrit encore `/login` pour l'utilisateur unique et le blocage après 5 tentatives, que M3 remplace ; ce document ne demande pas sa mise à jour.",
      "remedy": "Indiquer que le plan de tests doit être mis à jour (lien magique, limites, étanchéité, récap par utilisateur, commandes de M4, bornes de M6)."
    },
    {
      "id": "R2-17",
      "dimension": "completeness",
      "severity": "minor",
      "changed_text": null,
      "problem": "Persistant de R1-19 : M6 ajoute la table quota, mais M1 et M2 ne listent toujours ni la table des jetons à usage unique ni les compteurs de limite de M3, et la duplication de l'email entre Utilisateur.email et le sujet de l'Identité EMAIL reste sans règle de changement d'adresse (qui affecte aussi l'index de nom de principal utilisé par M4).",
      "remedy": "Lister ces tables dans le modèle et préciser qu'un changement d'email met à jour les deux (ou que l'Identité EMAIL lit l'email de l'Utilisateur)."
    },
    {
      "id": "R2-18",
      "dimension": "feasibility",
      "severity": "minor",
      "changed_text": null,
      "problem": "Persistant de R1-20 : un envoi SMTP synchrone pour un email connu crée une différence de temps de réponse qui révèle quels emails ont un compte, malgré la réponse identique de M3.",
      "remedy": "Préciser que l'envoi ne retarde pas la réponse de façon mesurable, ou accepter explicitement ce risque pour quatre comptes."
    },
    {
      "id": "R2-19",
      "dimension": "feasibility",
      "severity": "minor",
      "changed_text": null,
      "problem": "Persistant de R1-21 : le dimanche, pré-génération (10 min + jusqu'à 60 s pour le dernier appel = 11 min) puis quatre envois SMTP doivent tenir dans le délai de requête de 15 min, soit 4 min restantes, sans délai d'expiration SMTP fixé.",
      "remedy": "Fixer un délai d'expiration SMTP (par exemple 30 s par mail, soit 2 min pour quatre) ou réserver le temps d'envoi avant l'échéance de pré-génération."
    },
    {
      "id": "R2-20",
      "dimension": "clarity",
      "severity": "minor",
      "changed_text": null,
      "problem": "Persistant de R1-22 : le test de couverture des routes de M2 n'a toujours pas de liste d'exclusion pour les routes sans ressource d'utilisateur (demande et confirmation du lien magique, `/internal/jobs/weekly-digest`, page de confidentialité).",
      "remedy": "Prévoir dans M2 une liste d'exclusion explicite et revue, limitée aux routes sans ressource d'utilisateur."
    }
  ],
  "prior": [
    {
      "id": "R1-1",
      "status": "resolved",
      "evidence": "M6 « Génération automatique (job) » : génération automatique seulement pour une Cible sans aucune Génération, écarter les idées ne relance rien (ligne « suggestions indisponibles, [générer] »), et plafond de 10 générations automatiques par utilisateur et par jour.",
      "current_id": null
    },
    {
      "id": "R1-2",
      "status": "resolved",
      "evidence": "M4 « Désactiver » : suppression des sessions Spring Session par l'index du nom de principal et des jetons en attente, plus vérification de `actif` à chaque requête authentifiée.",
      "current_id": null
    },
    {
      "id": "R1-3",
      "status": "resolved",
      "evidence": "M2 « Test obligatoire » sur deux utilisateurs couvre désormais les endpoints de liste (point 2) et les identifiants étrangers dans le corps des écritures (point 3).",
      "current_id": null
    },
    {
      "id": "R1-4",
      "status": "resolved",
      "evidence": "M2 « Chemin de propriété unique » : Cible référence Occasion_Personne, unicité (occasion_personne, année), Cadeau et Génération référencent la Cible. La conséquence sur la suppression d'un lien est un nouveau constat (R2-1).",
      "current_id": null
    },
    {
      "id": "R1-5",
      "status": "resolved",
      "evidence": "M5 « Réponse du job » (502 dès qu'un Récap est en ÉCHEC) et « Visibilité pour l'opérateur » (pied de page du mail du propriétaire). Les lacunes de ce pied de page sont de nouveaux constats (R2-2, R2-3).",
      "current_id": null
    },
    {
      "id": "R1-6",
      "status": "resolved",
      "evidence": "M4 « Supprimer » : suppression en cascade de toutes les données, sessions, jetons et compteurs ; persistance dans les sauvegardes jusqu'à la rétention, indiquée en M7 ; condition 5 de M11 et étape 5.",
      "current_id": null
    },
    {
      "id": "R1-7",
      "status": "resolved",
      "evidence": "M7 précise que seul le champ nom n'est jamais envoyé, que notes et libellés partent tels quels, et reprend l'avertissement de D7.",
      "current_id": null
    },
    {
      "id": "R1-8",
      "status": "persisting",
      "evidence": "M7 ne liste toujours que le fournisseur IA ; hébergeur et fournisseur SMTP absents.",
      "current_id": "R2-10"
    },
    {
      "id": "R1-9",
      "status": "resolved",
      "evidence": "M3 : URL du lien issue d'une variable de configuration, jamais des en-têtes Host ou X-Forwarded-Host, avec test d'un Host modifié.",
      "current_id": null
    },
    {
      "id": "R1-10",
      "status": "resolved",
      "evidence": "M4 « Créer » disponible dès l'étape 2 pour le compte du propriétaire ; tableau des Next Steps, étape 2.",
      "current_id": null
    },
    {
      "id": "R1-11",
      "status": "resolved",
      "evidence": "Next Steps : estimation par étape 7 + 8 + 5 + 6 = 26 h comparée au budget 7 × 3 à 4 h = 21 à 28 h ; éléments reportés après le 7 février listés (étape 5) et règle de repli si l'étape 2 dépasse 10 h.",
      "current_id": null
    },
    {
      "id": "R1-12",
      "status": "resolved",
      "evidence": "M6 : compteurs en base, journée Europe/Paris, chaque demande compte réessai inclus, lien du mail soumis au même quota, message affiché quand le quota est atteint.",
      "current_id": null
    },
    {
      "id": "R1-13",
      "status": "persisting",
      "evidence": "M3 garde « 20 par adresse IP et par heure » sans source d'IP.",
      "current_id": "R2-11"
    },
    {
      "id": "R1-14",
      "status": "persisting",
      "evidence": "M3 garde « 30 jours glissants » sans Max-Age du cookie.",
      "current_id": "R2-12"
    },
    {
      "id": "R1-15",
      "status": "persisting",
      "evidence": "M8 cite toujours le cache AOT (Java 25+) sans version de JDK fixée à l'étape 1.",
      "current_id": "R2-13"
    },
    {
      "id": "R1-16",
      "status": "persisting",
      "evidence": "Approche B inchangée : affirmation exclusive sur Keycloak managé sans source.",
      "current_id": "R2-14"
    },
    {
      "id": "R1-17",
      "status": "persisting",
      "evidence": "Prémisse 3 inchangée (« standard d'authentification »).",
      "current_id": "R2-15"
    },
    {
      "id": "R1-18",
      "status": "persisting",
      "evidence": "Aucune mention de la mise à jour de `suivi-cadeaux-plan-de-tests.md`.",
      "current_id": "R2-16"
    },
    {
      "id": "R1-19",
      "status": "persisting",
      "evidence": "Table quota ajoutée en M6, mais table des jetons, compteurs de M3 et règle de changement d'email toujours absents de M1/M2.",
      "current_id": "R2-17"
    },
    {
      "id": "R1-20",
      "status": "persisting",
      "evidence": "M3 inchangé sur le temps de réponse de la demande de lien.",
      "current_id": "R2-18"
    },
    {
      "id": "R1-21",
      "status": "persisting",
      "evidence": "M5 n'ajoute aucun délai d'expiration SMTP ni réserve de temps d'envoi.",
      "current_id": "R2-19"
    },
    {
      "id": "R1-22",
      "status": "persisting",
      "evidence": "Le test de M2 a été étendu mais n'a toujours pas de liste d'exclusion des routes sans ressource.",
      "current_id": "R2-20"
    }
  ]
}
```
