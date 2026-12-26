package fr.idees.cadeaux.ia;

import fr.idees.cadeaux.domaine.SuggestionPort;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Idées d'exemple, sans réseau ni coût, pour essayer toute la chaîne sans clé (D18). */
class SuggestionsFactices implements SuggestionPort {

    static final String MODELE = "factice";

    private static final List<String> TITRES = List.of(
            "Livre de recettes", "Jeu de société", "Bougie parfumée", "Plante d'intérieur",
            "Atelier de poterie", "Carnet de voyage", "Coffret de thés", "Lampe de lecture", "Puzzle");

    @Override
    public Lot proposer(Contexte contexte) {
        Set<String> exclus = new HashSet<>(contexte.dejaVus());
        exclus.addAll(contexte.ecartes());
        List<Idee> idees = new ArrayList<>();
        for (int i = 0; idees.size() < TAILLE_LOT; i++) {
            String titre = i < TITRES.size() ? TITRES.get(i) : "Idée d'exemple n° " + (i + 1);
            if (!exclus.contains(titre)) {
                idees.add(idee(titre, contexte.budget()));
            }
        }
        return new Lot(idees, MODELE, 0, 0);
    }

    private static Idee idee(String titre, BigDecimal budget) {
        BigDecimal max = budget == null ? BigDecimal.valueOf(30) : budget;
        return new Idee(titre, max.divide(BigDecimal.TWO), max,
                "Idée d'exemple : aucune clé d'IA n'est configurée.", "exemple");
    }
}
