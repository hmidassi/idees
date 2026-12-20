package fr.idees.cadeaux;

import com.icegreen.greenmail.util.ServerSetupTest;
import org.springframework.test.context.DynamicPropertyRegistry;

/** Propriétés communes des tests d'intégration : base, SMTP local, configuration obligatoire. */
public final class SupportTest {

    public static final String JETON_JOB = "jeton-de-test-suffisamment-long-0123456789";
    public static final String URL_PUBLIQUE = "https://cadeaux.exemple.test";

    private SupportTest() {}

    /** Base + application, avec un SMTP GreenMail sur le port de test. */
    public static void proprietes(DynamicPropertyRegistry registry) {
        proprietes(registry, ServerSetupTest.SMTP.getPort());
    }

    public static void proprietes(DynamicPropertyRegistry registry, int portSmtp) {
        BaseDeTest.enregistrer(registry);
        registry.add("spring.mail.host", () -> "localhost");
        registry.add("spring.mail.port", () -> portSmtp);
        registry.add("spring.mail.properties.mail.smtp.auth", () -> "false");
        registry.add("spring.mail.properties.mail.smtp.starttls.enable", () -> "false");
        registry.add("spring.mail.properties.mail.smtp.starttls.required", () -> "false");
        registry.add("app.job-token", () -> JETON_JOB);
        registry.add("app.public-url", () -> URL_PUBLIQUE);
        registry.add("app.mail.from", () -> "app@exemple.test");
        registry.add("app.mail.to", () -> "moi@exemple.test");
    }
}
