package fr.idees.cadeaux.domaine;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Machine à états d'un Cadeau (D14) :
 *
 * <pre>
 * IDEE ⇄ A_ACHETER ⇄ PRET ⇄ OFFERT
 *   └──→ ECARTE (→ retour à IDEE)
 * </pre>
 *
 * Chaque flèche avance ou revient d'un cran ; aucun saut (IDEE → OFFERT est refusé). La
 * suppression est toujours possible, hors de cette machine.
 */
public enum StatutCadeau {
    IDEE,
    A_ACHETER,
    PRET,
    OFFERT,
    ECARTE;

    private static final Map<StatutCadeau, Set<StatutCadeau>> SUIVANTS = Map.of(
            IDEE, EnumSet.of(A_ACHETER, ECARTE),
            A_ACHETER, EnumSet.of(PRET, IDEE),
            PRET, EnumSet.of(OFFERT, A_ACHETER),
            OFFERT, EnumSet.of(PRET),
            ECARTE, EnumSet.of(IDEE));

    public boolean peutPasserA(StatutCadeau cible) {
        return SUIVANTS.get(this).contains(cible);
    }

    public Set<StatutCadeau> suivants() {
        return EnumSet.copyOf(SUIVANTS.get(this));
    }

    /** Statuts qui « engagent » une Cible : elle sort du récap (plan, « Le mail récapitulatif »). */
    public boolean engage() {
        return this == A_ACHETER || this == PRET || this == OFFERT;
    }
}
