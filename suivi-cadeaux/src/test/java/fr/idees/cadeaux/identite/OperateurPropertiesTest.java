package fr.idees.cadeaux.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class OperateurPropertiesTest {

    @Test
    void email_obligatoire_et_valide() {
        assertThatThrownBy(() -> new OperateurProperties("", null)).hasMessageContaining("OPERATEUR_EMAIL");
        assertThatThrownBy(() -> new OperateurProperties(null, null)).hasMessageContaining("OPERATEUR_EMAIL");
        assertThatThrownBy(() -> new OperateurProperties("pas-un-email", null))
                .hasMessageContaining("OPERATEUR_EMAIL");
    }

    @Test
    void email_normalise_et_nom_par_defaut() {
        OperateurProperties p = new OperateurProperties(" Moi@Exemple.FR ", " ");

        assertThat(p.email()).isEqualTo("moi@exemple.fr");
        assertThat(p.nom()).isEqualTo("moi");
    }
}
