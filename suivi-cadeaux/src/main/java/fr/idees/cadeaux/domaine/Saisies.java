package fr.idees.cadeaux.domaine;

import java.math.BigDecimal;
import java.security.Principal;

/** Petites vérifications de saisie partagées par les contrôleurs. */
final class Saisies {

    private Saisies() {}

    /** Id de l'utilisateur de session : le nom de principal est son id (M1). */
    static long utilisateur(Principal principal) {
        return Long.parseLong(principal.getName());
    }

    static String texteObligatoire(String valeur, String champ) {
        if (valeur == null || valeur.isBlank()) {
            throw new RequeteInvalide(champ + " est obligatoire");
        }
        return valeur.strip();
    }

    static String texteFacultatif(String valeur) {
        return (valeur == null || valeur.isBlank()) ? null : valeur.strip();
    }

    static BigDecimal montant(BigDecimal valeur, String champ) {
        if (valeur != null && valeur.signum() < 0) {
            throw new RequeteInvalide(champ + " ne peut pas être négatif");
        }
        return valeur;
    }

    static <E extends Enum<E>> E valeurDe(Class<E> type, String valeur, String champ) {
        try {
            return Enum.valueOf(type, texteObligatoire(valeur, champ));
        } catch (IllegalArgumentException e) {
            throw new RequeteInvalide(champ + " inconnu : " + valeur);
        }
    }
}
