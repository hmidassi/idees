package fr.idees.cadeaux;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class AppPropertiesTest {

    private static final AppProperties.Mail MAIL = new AppProperties.Mail("a@x.test", "b@x.test");
    private static final String JETON = "x".repeat(AppProperties.LONGUEUR_MIN_JETON);
    private static final String URL = "https://cadeaux.exemple.fr";

    @Test
    void configuration_complete_acceptee() {
        assertThatCode(() -> new AppProperties(JETON, URL, MAIL)).doesNotThrowAnyException();
    }

    @Test
    void jeton_absent_ou_court_refuse() {
        assertThatThrownBy(() -> new AppProperties("", URL, MAIL)).hasMessageContaining("JOB_TOKEN");
        assertThatThrownBy(() -> new AppProperties("trop-court", URL, MAIL))
                .hasMessageContaining("JOB_TOKEN");
    }

    @Test
    void destinataire_absent_refuse() {
        assertThatThrownBy(() -> new AppProperties(JETON, URL, new AppProperties.Mail("a@x.test", "")))
                .hasMessageContaining("MAIL_TO");
    }

    @Test
    void url_publique_obligatoire_et_valide() {
        assertThatThrownBy(() -> new AppProperties(JETON, "", MAIL)).hasMessageContaining("APP_PUBLIC_URL");
        assertThatThrownBy(() -> new AppProperties(JETON, null, MAIL)).hasMessageContaining("APP_PUBLIC_URL");
        assertThatThrownBy(() -> new AppProperties(JETON, "cadeaux.exemple.fr", MAIL))
                .hasMessageContaining("APP_PUBLIC_URL");
        assertThatThrownBy(() -> new AppProperties(JETON, "ftp://cadeaux.exemple.fr", MAIL))
                .hasMessageContaining("APP_PUBLIC_URL");
        assertThatThrownBy(() -> new AppProperties(JETON, "https://cadeaux.exemple.fr/?a=1", MAIL))
                .hasMessageContaining("APP_PUBLIC_URL");
    }

    @Test
    void url_publique_sans_barre_finale() {
        assertThat(new AppProperties(JETON, " https://cadeaux.exemple.fr/ ", MAIL).publicUrl())
                .isEqualTo("https://cadeaux.exemple.fr");
    }
}
