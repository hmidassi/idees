package fr.idees.cadeaux.domaine;

import java.math.BigDecimal;
import java.util.List;

/**
 * Port vers un générateur d'idées. Le domaine ne connaît ni le fournisseur ni son SDK ;
 * l'adaptateur est choisi par la configuration (D15, D18).
 */
public interface SuggestionPort {

    /** Taille d'un lot (R3-5). */
    int TAILLE_LOT = 3;

    /**
     * Produit un lot de {@link #TAILLE_LOT} idées valides, en réessayant lui-même une fois si la
     * réponse du fournisseur est invalide.
     *
     * @throws Indisponible si aucun lot valide n'a pu être obtenu
     */
    Lot proposer(Contexte contexte);

    /**
     * Tout ce qui part chez le fournisseur (D7) : ni nom, ni date, ni libellé d'occasion. Les
     * notes et les libellés de cadeaux partent tels quels. Ajouter un champ ici, c'est
     * transmettre une donnée de plus à un tiers.
     */
    record Contexte(
            Occasions.Type occasion, String trancheAge, String notes, BigDecimal budget,
            /** Offerts, prévus ou déjà proposés : ne rien suggérer de similaire. */
            List<String> dejaVus,
            List<String> ecartes) {}

    /** Idée validée ; une idée incohérente ne peut pas être construite. */
    record Idee(String titre, BigDecimal prixMin, BigDecimal prixMax, String justification, String categorie) {
        public Idee {
            titre = texte(titre, "titre");
            justification = texte(justification, "justification");
            categorie = texte(categorie, "catégorie");
            if (prixMin == null || prixMax == null || prixMin.signum() < 0 || prixMin.compareTo(prixMax) > 0) {
                throw new IllegalArgumentException("fourchette de prix incohérente");
            }
        }

        private static String texte(String valeur, String champ) {
            if (valeur == null || valeur.isBlank()) {
                throw new IllegalArgumentException(champ + " vide");
            }
            return valeur.strip();
        }
    }

    record Lot(List<Idee> idees, String modele, long jetonsEntree, long jetonsSortie) {}

    class Indisponible extends RuntimeException {
        public Indisponible(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
