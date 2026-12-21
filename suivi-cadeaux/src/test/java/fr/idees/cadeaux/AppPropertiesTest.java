package fr.idees.cadeaux;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class AppPropertiesTest {

    private static final AppProperties.Mail MAIL = new AppProperties.Mail("a@x.test", "b@x.test");
    private static final String JETON = "x".repeat(AppProperties.LONGUEUR_MIN_JETON);

    @Test
    void configuration_complete_acceptee() {
        assertThatCode(() -> new AppProperties(JETON, MAIL)).doesNotThrowAnyException();
    }

    @Test
    void jeton_absent_ou_court_refuse() {
        assertThatThrownBy(() -> new AppProperties("", MAIL)).hasMessageContaining("JOB_TOKEN");
        assertThatThrownBy(() -> new AppProperties("trop-court", MAIL))
                .hasMessageContaining("JOB_TOKEN");
    }

    @Test
    void destinataire_absent_refuse() {
        assertThatThrownBy(() -> new AppProperties(JETON, new AppProperties.Mail("a@x.test", "")))
                .hasMessageContaining("MAIL_TO");
    }
}
