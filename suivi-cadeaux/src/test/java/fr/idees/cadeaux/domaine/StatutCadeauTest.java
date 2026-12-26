package fr.idees.cadeaux.domaine;

import static fr.idees.cadeaux.domaine.StatutCadeau.A_ACHETER;
import static fr.idees.cadeaux.domaine.StatutCadeau.ECARTE;
import static fr.idees.cadeaux.domaine.StatutCadeau.IDEE;
import static fr.idees.cadeaux.domaine.StatutCadeau.OFFERT;
import static fr.idees.cadeaux.domaine.StatutCadeau.PRET;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** D14 : table complète des transitions autorisées ; toutes les autres sont refusées. */
class StatutCadeauTest {

    private static final Set<String> AUTORISEES = Set.of(
            "IDEE>A_ACHETER", "A_ACHETER>PRET", "PRET>OFFERT", "IDEE>ECARTE",
            "OFFERT>PRET", "PRET>A_ACHETER", "A_ACHETER>IDEE", "ECARTE>IDEE");

    @Test
    void table_des_transitions() {
        for (StatutCadeau de : StatutCadeau.values()) {
            for (StatutCadeau vers : StatutCadeau.values()) {
                boolean attendu = AUTORISEES.contains(de + ">" + vers);
                assertThat(de.peutPasserA(vers)).as(de + " → " + vers).isEqualTo(attendu);
            }
        }
    }

    @Test
    void statuts_qui_engagent_une_cible() {
        assertThat(EnumSet.allOf(StatutCadeau.class).stream().filter(StatutCadeau::engage))
                .containsExactlyInAnyOrder(A_ACHETER, PRET, OFFERT);
        assertThat(IDEE.engage()).isFalse();
        assertThat(ECARTE.engage()).isFalse();
    }
}
