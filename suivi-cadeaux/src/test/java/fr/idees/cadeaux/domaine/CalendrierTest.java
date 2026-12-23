package fr.idees.cadeaux.domaine;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class CalendrierTest {

    @Test
    void date_effective_garde_jour_et_mois() {
        assertThat(Calendrier.dateEffective(LocalDate.of(1960, 3, 14), 2027)).isEqualTo(LocalDate.of(2027, 3, 14));
    }

    @Test
    void vingt_neuf_fevrier_tombe_le_28_hors_annee_bissextile() {
        LocalDate ne = LocalDate.of(2000, 2, 29);
        assertThat(Calendrier.dateEffective(ne, 2027)).isEqualTo(LocalDate.of(2027, 2, 28));
        assertThat(Calendrier.dateEffective(ne, 2028)).isEqualTo(LocalDate.of(2028, 2, 29));
    }
}
