# Office-hours independent spec review — round 2

Document: /home/user/idees/docs/designs/suivi-cadeaux-multi-utilisateur.md
Verdict: /home/user/idees/docs/designs/suivi-cadeaux-multi-utilisateur.md.review.kCjKRY/round-2.json

Use only Read, Grep and Glob (on files inside the repository checkout, never elsewhere), Write, and Bash for the seal and probe commands in your dispatch message. Read the design at "/home/user/idees/docs/designs/suivi-cadeaux-multi-utilisateur.md" with Read and perform a delta re-review against the preceding verdict and the exact design changes captured below. Never use Edit on any file, your verdict file included, and do not change the design.
Use Write to save your complete verdict as JSON to "/home/user/idees/docs/designs/suivi-cadeaux-multi-utilisateur.md.review.kCjKRY/round-2.json". Then run the `Seal:` command from your dispatch message with Bash, exactly as given; it validates the saved file and prints one receipt line. If it reports an error, Write the complete corrected JSON to the same path (never Edit, even for a one-field fix) and run the same command again. Use Bash for nothing else.
Return only that printed `OFFICE_HOURS_VERDICT round=2 sha256=<hash> path=<verdict path>` line, unchanged, as your entire response: no JSON, Markdown fences, or prose. The parent verifies the receipt against the saved bytes.
The saved JSON is your sole findings inventory: include every unresolved problem and necessary remedy, including minor findings that a short conclusion might omit.
Use one finding per distinct obligation. An exact duplicate shares a finding; a shared component does not combine separate decisions, behavior, or effort.

## Severity

Give every finding a severity. Only blocking findings send the design back for another round; minor findings are recorded for the user and never require another round on their own.
- **blocking**: a contradiction; a safety or correctness risk; an unsupported claim the recommendation depends on; missing behavior the committed approach needs; or a persisting blocking prior obligation. Example: the design promises the roster is never stored, yet its sync step saves it nightly.
- **minor**: clarity, wording, or polish that does not change a decision or behavior. Example: the Recommended Approach repeats the problem statement's wording and could be shorter.
When unsure whether a gap changes a decision or behavior, it is blocking.

## Delta re-review scope

This is round 2. Round 1 already reviewed the whole design. Raise a NEW blocking finding only when the changes since round 1 (a) introduced it, as a regression, or (b) exposed it in text that changed. Set its changed_text to a verbatim excerpt of at least 8 characters from one changed (+ or -) line of the diff below. Anything else you notice is minor and never forces another round; give it changed_text null unless it also concerns changed text.
A persisting or unverified prior obligation keeps its current finding without a citation.

The helper captured this exact line diff between the design reviewed in round 1 and the current design ("-" removed, "+" added, "@@" separates hunks):

```diff
 
 ### M2 — Étanchéité des espaces
-- `utilisateur_id` (non nul) sur **Personne**, **Occasion** et **Récap**. Occasion_Personne, Cible, Cadeau et Génération héritent du propriétaire par clés étrangères.
+- `utilisateur_id` (non nul) sur **Personne**, **Occasion**, **Occasion_Personne** et **Récap**.
 - **Garantie en base** : Occasion_Personne référence Personne et Occasion par des clés étrangères composites `(id, utilisateur_id)`, ce qui interdit de lier une Occasion d'un utilisateur à la Personne d'un autre.
+- **Chemin de propriété unique** : la Cible référence **Occasion_Personne** (et non plus Occasion et Personne séparément), avec une unicité (occasion_personne, année) qui remplace l'unicité (occasion, personne, année) du plan d'origine. Cadeau et Génération référencent la Cible. Le propriétaire de toute donnée se lit donc par un seul chemin : Cadeau/Génération → Cible → Occasion_Personne → utilisateur.
 - **Garantie applicative** : toute lecture ou écriture filtre par l'utilisateur de la session ; une ressource d'un autre utilisateur répond **404** (et non 403, pour ne pas confirmer son existence).
-- **Test obligatoire** : un test paramétré parcourt chaque endpoint de l'API avec l'identifiant d'une ressource appartenant à un autre utilisateur et attend 404. Un nouvel endpoint non couvert fait échouer le test (liste des routes comparée à la liste testée).
+- **Test obligatoire**, sur un jeu de données à deux utilisateurs :
+  1. chaque endpoint qui prend un identifiant dans le chemin répond 404 pour une ressource de l'autre utilisateur ;
+  2. chaque endpoint de liste ne renvoie que les ressources de l'utilisateur de session ;
+  3. chaque endpoint d'écriture répond 404 quand le corps de la requête contient l'identifiant d'une ressource de l'autre utilisateur (par exemple un Cadeau sur la Cible d'autrui, une Occasion_Personne avec une Personne d'autrui).
+  Un nouvel endpoint non couvert fait échouer le test (liste des routes comparée à la liste testée).
 
 ### M3 — Authentification par lien magique (remplace la partie mot de passe de D11)
 - `oneTimeTokenLogin()` de Spring Security. Les jetons sont stockés **en base** : le stockage en mémoire par défaut perdrait les jetons au passage à zéro. Une implémentation JDBC fournie par Spring est à confirmer ; à défaut, une implémentation maison de `OneTimeTokenService` sur PostgreSQL.
 - Jeton à usage unique, valable 15 minutes.
+- **L'URL du lien provient d'une variable de configuration** (URL publique de l'application), jamais de la requête (en-têtes Host ou X-Forwarded-Host). Sinon, un attaquant pourrait demander un lien pour l'email d'un utilisateur en forgeant le Host, et recevoir le jeton quand la victime clique. Test : une demande avec un Host modifié produit un lien identique.
 - Le lien du mail ouvre une **page de confirmation** qui envoie le jeton par **POST**. Un GET seul ne connecte jamais, ce qui protège des scanners de liens des messageries qui consommeraient le jeton.
 - Demande de lien pour un email inconnu ou inactif : même réponse que pour un email connu (« si ce compte existe, un lien a été envoyé »), et aucun mail n'est envoyé.
@@
 - Les mails de connexion passent par le SMTP déjà prévu pour le récap.
 
-### M4 — Invitation
-Pas d'écran d'administration au MVP. Le propriétaire crée un compte par une commande documentée (insertion SQL ou tâche Spring dédiée) ; l'utilisateur se connecte ensuite lui-même par lien magique. Désactiver un compte = `actif = false`, ce qui invalide ses sessions.
+### M4 — Gestion des comptes (commandes, sans écran d'administration)
+Trois commandes documentées (tâches Spring lancées par l'opérateur), jamais de SQL à la main :
+- **Créer** un compte : crée l'Utilisateur et son Identité `EMAIL`. Disponible **dès l'étape 2** : c'est ainsi que le compte du propriétaire est créé. L'utilisateur se connecte ensuite lui-même par lien magique.
+- **Désactiver** un compte : `actif = false`, **suppression de ses sessions** Spring Session (par l'index du nom de principal) et de ses jetons en attente. En complément, chaque requête authentifiée vérifie `actif` et invalide la session sinon, ce qui couvre une désactivation faite autrement.
+- **Supprimer** un compte : suppression en cascade de toutes ses données (Personne, Occasion, Occasion_Personne, Cible, Cadeau, Génération, Récap, Identité, sessions, jetons, compteurs de M3 et M6). Les données restent dans les sauvegardes de M9 jusqu'à l'expiration de leur rétention (durée à relever chez Scaleway) ; la page de M7 l'indique.
 
 ### M5 — Récap par utilisateur (modifie D4, D8, D9, D16)
@@
 - Le job quotidien parcourt tous les utilisateurs actifs. L'échéance de 10 min (D8) est **partagée** : la pré-génération traite les Cibles par date effective croissante, **tous utilisateurs confondus**, pour que la plus urgente passe d'abord, quel que soit son propriétaire.
 - Le dimanche, chaque utilisateur reçoit son mail à son adresse. D16 (mail court si rien à préparer) s'applique à chacun. Un échec SMTP pour un utilisateur ne bloque pas les autres.
+- **Réponse du job** : `502` si au moins un Récap est en `ÉCHEC` à la fin de l'exécution, sinon `200`. Un Récap déjà `EN_COURS` dans une autre exécution est ignoré, sans faire échouer le job.
+- **Visibilité pour l'opérateur** : l'absence d'un mail chez un invité n'alerte personne, car l'invité ne sait pas l'interpréter. Le mail du propriétaire contient donc en pied de page l'état des Récaps des autres utilisateurs de la semaine (« 3 envoyés, 0 en échec »). Si c'est l'envoi du propriétaire qui échoue, l'absence de son propre mail reste le signal (D16).
 
-### M6 — Quota IA
-- Au plus **10 générations à la demande par utilisateur et par jour** [valeur de départ, à ajuster]. La pré-génération du job n'est pas comptée (elle est déjà bornée par D8).
+### M6 — Bornes de coût IA par utilisateur
+- **Génération automatique (job)** : le job ne génère automatiquement que pour une Cible qui n'a **jamais** eu de Génération. Écarter toutes les idées d'une Cible ne déclenche donc pas de nouvelle génération automatique : la ligne du récap affiche « suggestions indisponibles, [générer] ». Plafond supplémentaire : 10 générations automatiques par utilisateur et par jour. Au-delà, les Cibles restantes attendent le passage suivant.
+- **Génération à la demande** : au plus **10 par utilisateur et par jour** [valeur de départ, à ajuster]. Chaque demande compte pour une génération, qu'elle réussisse ou échoue ; le réessai automatique après une réponse invalide fait partie de la même demande. Le lien « [générer] » du mail ouvre l'appli et passe par le même bouton, donc par le même quota.
+- **Compteurs** en base (table quota : utilisateur, jour, compteurs automatique et à la demande), journée calculée en Europe/Paris, remise à zéro à minuit.
+- **Quota atteint** : le bouton « Générer » est désactivé avec le message « Limite de 10 générations atteinte aujourd'hui, réessaie demain ».
 - Le journal des tokens (Génération) est agrégé par utilisateur, pour connaître le coût de chacun.
 
 ### M7 — Information des utilisateurs
 Page « Confidentialité » courte, liée depuis l'écran de connexion. Elle indique :
-- ce qui part chez le fournisseur IA (D7 : notes, tranche d'âge, budget, type d'occasion, historique, jamais le nom) ;
+- ce qui part chez le fournisseur IA (D7) : tranche d'âge, budget, type d'occasion, notes libres et libellés des cadeaux. Le **champ nom** n'est jamais envoyé, mais les notes et libellés partent **tels quels** : un prénom ou une information sensible écrite dedans est transmise. D'où l'avertissement sous le champ notes, repris sur cette page ;
 - que l'opérateur a un accès technique à la base ;
 - la politique de sauvegarde ;
@@
 2. Le test de restauration de M9 a été exécuté.
 3. La page de M7 est en ligne.
-4. Le quota de M6 est actif.
-5. La médiane de démarrage à froid de M8 est sous 5 s, ou son traitement est décidé.
+4. Les bornes de M6 sont actives.
+5. Les commandes de désactivation et de suppression de M4 sont testées.
+6. La médiane de démarrage à froid de M8 est sous 5 s, ou son traitement est décidé.
 
 ### M12 — Laboratoire OIDC (après le 7 février)
@@
 ## Next Steps
 
-L'ordre de D10 est conservé. Le multi-utilisateur s'insère sans ajouter d'étape :
+L'ordre de D10 est conservé. Seul ce qui est coûteux à changer après coup (schéma, mode de connexion) entre avant le 7 février ; ce qui n'est utile qu'avec plusieurs utilisateurs passe après.
 
-1. **Squelette déployé** (inchangé) + **mesure du démarrage à froid** (M8).
-2. **Domaine et CRUD** : ajouter Utilisateur, Identité et `utilisateur_id` (M1, M2) dès la première migration Flyway ; authentification par **lien magique** (M3) à la place du login par mot de passe ; test d'étanchéité (M2).
-3. **`SuggestionPort`** (inchangé) + journal des tokens par utilisateur (M6).
-4. **Job récap par utilisateur** (M5).
-   → **Minimum pour le 7 février : étapes 1 à 4**, utilisées par le propriétaire seul.
-5. **Avant invitation** : quota (M6), page confidentialité (M7), test de restauration (M9), commande d'invitation (M4) ; vérifier M11.
-6. **Après** : laboratoire OIDC (M12), puis conception du partage (M10).
+| Étape | Contenu | Temps du propriétaire [estimé] |
+|---|---|---|
+| 1 | Squelette déployé (inchangé) + mesure du démarrage à froid (M8) | 7 h (compte Scaleway, OpenTofu, cron, premiers déploiements) |
+| 2 | Domaine et CRUD avec Utilisateur, Identité, `utilisateur_id` et clés composites dès la première migration Flyway (M1, M2) ; lien magique avec jetons en base, page de confirmation POST et URL configurée (M3) à la place du login par mot de passe ; commande de création de compte (M4) | 8 h, dont environ 1 h due au multi-utilisateur |
+| 3 | `SuggestionPort` (inchangé) | 5 h |
+| 4 | Job récap par utilisateur (M5), règle « jamais de génération automatique deux fois pour une Cible » (M6) | 6 h |
+| | **Total avant le 7 février** | **≈ 26 h**, pour un budget de 21 à 28 h (7 semaines × 3 à 4 h) |
 
+Ces estimations couvrent la conception, la revue et les essais du propriétaire, pas l'écriture du code (faite par Claude Code). Elles sont des ordres de grandeur, sans mesure. Le budget est juste : **si l'étape 2 dépasse 10 h**, le garde-fou anti-doublon et le banc d'évaluation, déjà reportables (D10), sortent du périmètre, et l'échéance du 7 février est réexaminée plutôt que de supprimer M2.
+
+**Après le 7 février, avant invitation (étape 5)** : test d'étanchéité complet (M2), limites de demandes de lien (M3), bornes et quota IA (M6), page confidentialité (M7), commandes de désactivation et de suppression (M4), test de restauration (M9) ; vérification de M11.
+
+**Ensuite** : laboratoire OIDC (M12), puis conception du partage (M10).
+
 ## What I noticed about how you think
 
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
  "round": 2,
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
      "id": "R2-1",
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

Finding IDs are R2-<number>; dimension names are the five lowercase keys above; severity is blocking or minor. Supply a quality score from 1 to 10. A dimension is ISSUES exactly when it has findings; otherwise PASS.
Round 1 has an empty prior array. In later rounds, replace the example's empty prior array with one status for EVERY finding in the complete preceding verdict below:
{"id":"<preceding finding ID>","status":"resolved","evidence":"Specific document decision proving resolution","current_id":null}
or {"id":"<preceding finding ID>","status":"persisting","evidence":"Same original obligation still unmet at this document passage","current_id":"R2-1"}.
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
  "round": 1,
  "document": "/home/user/idees/docs/designs/suivi-cadeaux-multi-utilisateur.md",
  "quality_score": 6,
  "dimensions": {
    "completeness": "ISSUES",
    "consistency": "ISSUES",
    "clarity": "ISSUES",
    "scope": "PASS",
    "feasibility": "ISSUES"
  },
  "findings": [
    {
      "id": "R1-1",
      "dimension": "completeness",
      "severity": "blocking",
      "changed_text": null,
      "problem": "La prémisse 6 exige un coût IA borné par utilisateur, mais M6 exclut la pré-génération du quota au motif qu'elle est « déjà bornée par D8 ». D8 ne borne que la durée totale d'une exécution (10 min par jour, tous utilisateurs confondus), pas le coût par utilisateur. Un utilisateur qui crée beaucoup de fiches avec des dates dans la fenêtre de 30 jours consomme toute l'échéance chaque jour. Pire : la règle d'origine (« suggestions générées seulement pour les Cibles sans idée IDÉE ») fait qu'un utilisateur qui écarte toutes les idées d'une Cible déclenche une nouvelle génération à chaque passage quotidien, sans limite ni comptage.",
      "remedy": "Borner aussi la pré-génération par utilisateur (par exemple un nombre maximal de générations automatiques par utilisateur et par jour, ou une seule pré-génération par Cible et par semaine, ou ne pas régénérer automatiquement une Cible dont les idées ont été écartées), et l'indiquer dans M6 avec le comportement de la ligne du récap quand la borne est atteinte."
    },
    {
      "id": "R1-2",
      "dimension": "feasibility",
      "severity": "blocking",
      "changed_text": null,
      "problem": "M4 affirme que passer `actif = false` « invalide ses sessions ». Spring Session JDBC n'invalide rien quand une colonne métier change : avec une session de 30 jours glissants (M3), un compte désactivé par une insertion ou une mise à jour SQL reste connecté jusqu'à 30 jours. Le mécanisme qui rend cette affirmation vraie n'est pas décrit.",
      "remedy": "Choisir et documenter le mécanisme : soit la commande de désactivation supprime les sessions de l'utilisateur (index par nom de principal de Spring Session), soit chaque requête authentifiée vérifie `actif` et invalide la session sinon. Préciser que la désactivation passe par cette commande et non par un simple UPDATE SQL, et que les jetons de lien magique en attente sont aussi invalidés."
    },
    {
      "id": "R1-3",
      "dimension": "completeness",
      "severity": "blocking",
      "changed_text": null,
      "problem": "Le test d'étanchéité de M2 ne couvre que les identifiants passés dans le chemin d'un endpoint. Il ne couvre pas : les endpoints de liste (une liste qui oublie le filtre renvoie 200 et les données des autres), ni les identifiants étrangers passés dans le corps d'une création ou d'une modification (par exemple créer un Cadeau sur la Cible d'un autre utilisateur, ou une Occasion_Personne avec une Personne étrangère). La prémisse 1 (« aucune donnée d'un utilisateur n'est visible par un autre ») et le critère « 100 % des routes » reposent sur ce test.",
      "remedy": "Étendre M2 : le test vérifie aussi que chaque endpoint de liste ne renvoie que les ressources de l'utilisateur de session (jeu de données à deux utilisateurs), et que chaque endpoint d'écriture refuse (404) un identifiant étranger présent dans le corps de la requête."
    },
    {
      "id": "R1-4",
      "dimension": "completeness",
      "severity": "blocking",
      "changed_text": null,
      "problem": "La garantie en base de M2 ne porte que sur Occasion_Personne. Or Cible (modèle d'origine : « occasion + personne + année ») référence l'Occasion et la Personne ; si elle les référence séparément, rien en base n'interdit une Cible reliant l'Occasion d'un utilisateur à la Personne d'un autre, et Cadeau et Génération héritent ensuite d'un propriétaire ambigu. La phrase « Cible, Cadeau et Génération héritent du propriétaire par clés étrangères » ne précise pas par quel chemin.",
      "remedy": "Fixer que Cible référence Occasion_Personne (ou porte les mêmes clés étrangères composites `(id, utilisateur_id)` vers Occasion et Personne), et préciser le chemin de propriété unique de Cadeau et Génération."
    },
    {
      "id": "R1-5",
      "dimension": "completeness",
      "severity": "blocking",
      "changed_text": null,
      "problem": "M5 rend le récap par utilisateur, mais ne dit pas ce que répond l'endpoint du job quand certains utilisateurs ont reçu leur mail et d'autres non (D4 prévoit 200, 409 ou 502 pour un seul Récap). Le principe d'origine « un dimanche sans mail signale une panne » (D16) ne vaut plus pour l'opérateur : il ne reçoit que son propre mail et ne voit pas l'échec SMTP d'un invité, qui lui ne saura pas interpréter l'absence du mail.",
      "remedy": "Définir le code de réponse agrégé du job (par exemple 502 dès qu'un Récap est en ÉCHEC, pour que le cron et la plateforme le signalent) et un moyen pour l'opérateur de voir les échecs par utilisateur (par exemple une ligne dans son propre récap ou un mail d'alerte)."
    },
    {
      "id": "R1-6",
      "dimension": "completeness",
      "severity": "blocking",
      "changed_text": null,
      "problem": "M7 promet d'expliquer « comment demander la suppression de son compte », et le problème déclaré n°2 est la responsabilité de l'opérateur envers les données d'autrui, mais aucune procédure de suppression n'existe : M4 ne prévoit que la désactivation. Ni la suppression en cascade (Personne, Occasion, Cible, Cadeau, Génération, Récap, Identité, sessions, jetons, compteurs), ni le sort des données dans les sauvegardes de M9 ne sont décrits.",
      "remedy": "Ajouter une commande documentée de suppression d'un compte (suppression en cascade de toutes ses données et sessions), indiquer le délai de disparition des sauvegardes (lié à la rétention à relever), et l'ajouter aux conditions de M11 ou à l'étape 5."
    },
    {
      "id": "R1-7",
      "dimension": "consistency",
      "severity": "blocking",
      "changed_text": null,
      "problem": "M7 résume ce qui part chez le fournisseur IA par « jamais le nom ». D7 dans `docs/designs/suivi-cadeaux.md` précise au contraire que seul le champ nom structuré est exclu : les notes libres et les libellés de l'historique partent tels quels, prénoms compris. La page de confidentialité destinée aux invités serait donc inexacte sur le point même qui motive la page.",
      "remedy": "Reformuler M7 : le champ nom n'est jamais envoyé, mais les notes libres et les libellés des cadeaux le sont tels quels ; reprendre l'avertissement de D7 sur les données sensibles."
    },
    {
      "id": "R1-8",
      "dimension": "completeness",
      "severity": "minor",
      "changed_text": null,
      "problem": "La page de M7 ne cite que le fournisseur IA, alors que d'autres tiers reçoivent les données : l'hébergeur (Scaleway, base et conteneur) et le fournisseur SMTP, par lequel transitent le récap (noms et historique) et les liens de connexion.",
      "remedy": "Lister dans M7 tous les tiers qui reçoivent des données (hébergeur, fournisseur SMTP, fournisseur IA) avec ce que chacun reçoit."
    },
    {
      "id": "R1-9",
      "dimension": "feasibility",
      "severity": "blocking",
      "changed_text": null,
      "problem": "M3 ne précise pas d'où vient l'URL du lien magique envoyé par mail. Construite à partir de l'en-tête Host de la requête (pratique courante dans les exemples de gestionnaire de succès de jeton), elle permet l'empoisonnement classique des liens de réinitialisation : un attaquant demande un lien pour l'email d'un utilisateur avec un Host à lui, la victime clique et le jeton part chez l'attaquant, qui se connecte à sa place.",
      "remedy": "Exiger dans M3 que l'URL de base du lien provienne d'une variable de configuration (URL publique de l'application), jamais de la requête, et ajouter un test qui vérifie qu'un en-tête Host modifié ne change pas le lien envoyé."
    },
    {
      "id": "R1-10",
      "dimension": "consistency",
      "severity": "blocking",
      "changed_text": null,
      "problem": "Le critère du 7 février exige que le propriétaire se connecte par lien magique, donc qu'un Utilisateur et son Identité EMAIL existent dès l'étape 2. Or la commande de création de compte (M4) n'est prévue qu'à l'étape 5, « avant invitation », après le 7 février. La création du compte du propriétaire n'est décrite nulle part.",
      "remedy": "Avancer la commande de création de compte de M4 à l'étape 2 (ou décrire la création du compte du propriétaire, par exemple par une variable de configuration au démarrage), en laissant à l'étape 5 seulement les invitations."
    },
    {
      "id": "R1-11",
      "dimension": "feasibility",
      "severity": "blocking",
      "changed_text": null,
      "problem": "Le document maintient l'échéance du 7 février et affirme que le multi-utilisateur « s'insère sans ajouter d'étape », mais ajoute aux étapes 1 à 4 un travail réel : modèle Utilisateur/Identité et clés composites, service de jetons sur PostgreSQL (peut-être maison), page de confirmation POST, limites de débit en base, test d'étanchéité sur toutes les routes, journal des tokens par utilisateur, récap par utilisateur, mesures de démarrage à froid. Calcul du budget : du 20 décembre 2026 au 7 février 2027 = 49 jours = 7 semaines ; 7 × 3 à 4 h = 21 à 28 h, d'où « environ 25 h ». Aucune estimation des étapes 1 à 4 n'est comparée à ce budget, et rien ne dit quoi reporter s'il est dépassé ; c'est pourtant sur ce budget que l'approche B a été écartée.",
      "remedy": "Donner une estimation par étape (1 à 4, ajouts multi-utilisateur compris) et la comparer aux 21 à 28 h ; nommer les éléments qui glissent après le 7 février si l'estimation dépasse (par exemple les limites de débit ou le test d'étanchéité tant que le propriétaire est seul utilisateur, puisque M11 les exige seulement avant invitation)."
    },
    {
      "id": "R1-12",
      "dimension": "clarity",
      "severity": "blocking",
      "changed_text": null,
      "problem": "Le quota de M6 est un prérequis d'invitation (M11), mais son comportement n'est pas défini : où le compteur est stocké (il doit survivre au passage à zéro, comme les compteurs de M3), à quelle heure et dans quel fuseau il se réinitialise, ce qui compte comme une génération (bouton « Générer » de l'appli, lien « [générer] » du mail, réessai automatique après réponse invalide), et ce que voit l'utilisateur quand il est atteint.",
      "remedy": "Préciser dans M6 : compteur en base, journée en Europe/Paris, un appel réussi ou échoué compte pour une génération (réessai inclus ou non, à choisir), et le message affiché lorsque le quota est épuisé."
    },
    {
      "id": "R1-13",
      "dimension": "feasibility",
      "severity": "minor",
      "changed_text": null,
      "problem": "La limite de 20 demandes par adresse IP et par heure (M3) suppose de connaître l'IP réelle du client. Derrière le proxy de Scaleway Serverless Containers, l'adresse vue par l'application est celle du proxy (limite partagée par tous) ou un en-tête X-Forwarded-For que le client peut forger.",
      "remedy": "Préciser quelle source d'IP est utilisée (en-tête du proxy de confiance, dernier saut ajouté par la plateforme) et la configuration Spring correspondante."
    },
    {
      "id": "R1-14",
      "dimension": "feasibility",
      "severity": "minor",
      "changed_text": null,
      "problem": "La session de « 30 jours glissants » (M3) ne suffit pas côté serveur : par défaut, le cookie de Spring Session est un cookie de session de navigateur, perdu à la fermeture du navigateur (fréquent sur mobile). Les utilisateurs non développeurs devraient alors se reconnecter souvent, ce que M3 veut éviter.",
      "remedy": "Préciser que la durée d'inactivité de la session et la durée de vie (Max-Age) du cookie sont toutes deux réglées sur 30 jours."
    },
    {
      "id": "R1-15",
      "dimension": "feasibility",
      "severity": "minor",
      "changed_text": null,
      "problem": "Le premier recours de M8, le cache AOT de la JVM, exige Java 25 ou plus, mais aucun document ne fixe la version du JDK. Si l'étape 1 part sur Java 21, ce recours n'est pas disponible sans montée de version.",
      "remedy": "Fixer à l'étape 1 un JDK 25 (LTS) comme version de base, ou prévoir la montée de version dans le traitement du démarrage à froid."
    },
    {
      "id": "R1-16",
      "dimension": "feasibility",
      "severity": "minor",
      "changed_text": null,
      "problem": "L'approche B affirme que « Keycloak managé à bas prix n'existe que sur infrastructure AWS (Cloud-IAM, offre gratuite sans SLA) ». Cette affirmation exclusive n'a ni source ni date de vérification. Elle ne porte pas la décision, puisque B est aussi écartée pour son effort.",
      "remedy": "Atténuer la phrase (« aucune offre trouvée hors AWS lors de la recherche du 2026-12-20 ») ou citer la source."
    },
    {
      "id": "R1-17",
      "dimension": "consistency",
      "severity": "minor",
      "changed_text": null,
      "problem": "La prémisse 3 dit que le code dépend « d'un standard d'authentification, pas d'un fournisseur », alors que le MVP retenu utilise le lien magique de Spring Security, qui n'est pas un standard. Ce qui est réellement décidé, c'est un modèle d'identité indépendant du fournisseur (M1), OIDC étant ajouté plus tard.",
      "remedy": "Reformuler la prémisse 3 : le modèle d'identité (Utilisateur + Identité par fournisseur) est indépendant du fournisseur, et OIDC pourra s'y ajouter sans migration."
    },
    {
      "id": "R1-18",
      "dimension": "consistency",
      "severity": "minor",
      "changed_text": null,
      "problem": "`docs/designs/suivi-cadeaux-plan-de-tests.md` décrit encore `/login` comme « authentification de l'utilisateur unique » (ligne 14) et teste le refus de la 6e tentative de login pendant 15 min (ligne 48), comportements que M3 remplace. Le présent document n'amende que `suivi-cadeaux.md`.",
      "remedy": "Indiquer que le plan de tests doit être mis à jour (lien magique, limites par email et IP, test d'étanchéité, récap par utilisateur) ou lister ici les cas de test remplacés."
    },
    {
      "id": "R1-19",
      "dimension": "completeness",
      "severity": "minor",
      "changed_text": null,
      "problem": "M1 et M2 ne listent pas toutes les nouvelles données : table des jetons à usage unique, compteurs de limite de débit (M3), compteurs de quota (M6). Par ailleurs, l'email est dupliqué entre Utilisateur.email et le sujet de l'Identité EMAIL, sans règle en cas de changement d'adresse.",
      "remedy": "Ajouter ces tables au modèle de M1 et préciser qu'un changement d'email met à jour les deux (ou que l'Identité EMAIL lit l'email de l'Utilisateur)."
    },
    {
      "id": "R1-20",
      "dimension": "feasibility",
      "severity": "minor",
      "changed_text": null,
      "problem": "M3 donne la même réponse pour un email connu ou inconnu, mais si l'envoi SMTP est fait de façon synchrone pour un email connu, la différence de temps de réponse révèle quels emails ont un compte.",
      "remedy": "Préciser que l'envoi du mail ne retarde pas la réponse de façon mesurable (envoi borné, ou délai uniforme), ou accepter explicitement ce risque pour quatre comptes."
    },
    {
      "id": "R1-21",
      "dimension": "feasibility",
      "severity": "minor",
      "changed_text": null,
      "problem": "Le dimanche, une seule requête fait la pré-génération (échéance de 10 min, plus jusqu'à 60 s pour le dernier appel IA en cours) puis l'envoi de quatre mails, le tout sous le délai de requête de 15 min de D8. Calcul : 10 min + 1 min = 11 min, il reste 4 min pour quatre envois SMTP ; aucun délai d'expiration SMTP n'est fixé pour garantir que ces envois tiennent dans ce reste.",
      "remedy": "Fixer un délai d'expiration SMTP (par exemple 30 s par mail, soit 2 min pour quatre) ou réserver explicitement le temps d'envoi avant l'échéance de pré-génération."
    },
    {
      "id": "R1-22",
      "dimension": "clarity",
      "severity": "minor",
      "changed_text": null,
      "problem": "Le test de couverture des routes de M2 compare toutes les routes à la liste testée, mais certaines routes n'ont pas de ressource possédée (demande et confirmation du lien magique, `/internal/jobs/weekly-digest`, page de confidentialité). Sans liste d'exclusion explicite, le test échoue ou on y ajoute des exceptions au cas par cas.",
      "remedy": "Prévoir dans M2 une liste d'exclusion explicite et revue, limitée aux routes sans ressource d'utilisateur."
    }
  ],
  "prior": []
}
```
