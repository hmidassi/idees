# TODOS

## Suivi de cadeaux

### Règle de changement d'email (P3)

**What:** Décider la règle de changement d'email : l'Identité `EMAIL` lit l'email de l'Utilisateur (pas de copie), et le nom de principal des sessions Spring Session est l'id de l'utilisateur, pas son email.

**Why:** Aujourd'hui l'email est écrit à trois endroits (Utilisateur.email, sujet de l'Identité `EMAIL`, nom de principal des sessions). Un changement d'email les ferait diverger, et la désactivation d'un compte (M4) pourrait laisser une session ouverte.

**Pros:** Décision prise avant que M12 (OIDC) ne rattache les comptes par email.

**Cons:** Environ 30 min de conception, sans bénéfice au MVP (aucun changement d'email n'y est prévu).

**Context:** `docs/designs/suivi-cadeaux-multi-utilisateur.md`, M1 et M4 ; remarque R3-19 ; revue d'ingénierie du 2026-12-20 (D7). Reprendre au début du laboratoire OIDC (M12).

**Depends on / blocked by:** M12.

### Création d'occasion : suggestions à discuter

Notées le 2026-12-26, à rediscuter : ni spécifiées, ni décidées.

- Proposer de rattacher une ou plusieurs personnes à une occasion dès l'étape de création (aujourd'hui, c'est une étape à part).
- Bloquer la création d'une occasion tant qu'au moins une personne n'a pas été renseignée.
