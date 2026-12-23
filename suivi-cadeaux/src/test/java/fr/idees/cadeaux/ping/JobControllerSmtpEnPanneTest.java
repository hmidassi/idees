package fr.idees.cadeaux.ping;

import static org.assertj.core.api.Assertions.assertThat;

import fr.idees.cadeaux.BaseDeTest;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** SMTP injoignable : le job doit répondre 502 pour que le cron voie l'échec. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class JobControllerSmtpEnPanneTest {

    @DynamicPropertySource
    static void proprietes(DynamicPropertyRegistry registry) throws Exception {
        BaseDeTest.enregistrer(registry);
        int portFerme;
        try (ServerSocket libre = new ServerSocket(0)) {
            portFerme = libre.getLocalPort();
        }
        registry.add("spring.mail.host", () -> "localhost");
        registry.add("spring.mail.port", () -> portFerme);
        registry.add("spring.mail.properties.mail.smtp.auth", () -> "false");
        registry.add("spring.mail.properties.mail.smtp.starttls.enable", () -> "false");
        registry.add("spring.mail.properties.mail.smtp.starttls.required", () -> "false");
        registry.add("app.job-token", () -> JobControllerTest.JETON);
        registry.add("app.public-url", () -> "https://cadeaux.exemple.test");
        registry.add("app.mail.from", () -> "app@exemple.test");
        registry.add("app.mail.to", () -> "moi@exemple.test");
        registry.add("app.operateur.email", () -> fr.idees.cadeaux.SupportTest.EMAIL_OPERATEUR);
    }

    @LocalServerPort
    int port;

    @Test
    void smtp_injoignable_renvoie_502() throws Exception {
        HttpRequest requete = HttpRequest.newBuilder(
                        URI.create("http://localhost:" + port + "/internal/jobs/weekly-digest"))
                .header(JobController.EN_TETE_JETON, JobControllerTest.JETON)
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();
        HttpResponse<String> reponse =
                HttpClient.newHttpClient().send(requete, HttpResponse.BodyHandlers.ofString());
        assertThat(reponse.statusCode()).isEqualTo(502);
    }
}
