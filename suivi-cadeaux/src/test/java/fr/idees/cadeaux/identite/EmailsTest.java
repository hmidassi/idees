package fr.idees.cadeaux.identite;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class EmailsTest {

    @Test
    void normalise_en_minuscules_sans_espaces() {
        assertThat(Emails.normaliser("  Alice@Exemple.TEST\n")).isEqualTo("alice@exemple.test");
    }

    @Test
    void saisies_invraisemblables_rejetees() {
        assertThat(Emails.normaliser(null)).isNull();
        assertThat(Emails.normaliser("")).isNull();
        assertThat(Emails.normaliser("   ")).isNull();
        assertThat(Emails.normaliser("sans-arobase")).isNull();
        assertThat(Emails.normaliser("@exemple.test")).isNull();
        assertThat(Emails.normaliser("alice@")).isNull();
        assertThat(Emails.normaliser("a@b@c")).isNull();
        assertThat(Emails.normaliser("a b@exemple.test")).isNull();
        assertThat(Emails.normaliser("a".repeat(250) + "@x.test")).isNull();
    }
}
