package fr.idees.cadeaux.ping;

import static org.assertj.core.api.Assertions.assertThat;

import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.GreenMailUtil;
import com.icegreen.greenmail.util.ServerSetupTest;
import fr.idees.cadeaux.BaseDeTest;
import jakarta.mail.internet.MimeMessage;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class JobControllerTest {

    static final String JETON = "jeton-de-test-suffisamment-long-0123456789";

    @RegisterExtension
    static final GreenMailExtension SMTP = new GreenMailExtension(ServerSetupTest.SMTP);

    @DynamicPropertySource
    static void proprietes(DynamicPropertyRegistry registry) {
        BaseDeTest.enregistrer(registry);
        registry.add("spring.mail.host", () -> "localhost");
        registry.add("spring.mail.port", () -> ServerSetupTest.SMTP.getPort());
        registry.add("spring.mail.properties.mail.smtp.auth", () -> "false");
        registry.add("spring.mail.properties.mail.smtp.starttls.enable", () -> "false");
        registry.add("spring.mail.properties.mail.smtp.starttls.required", () -> "false");
        registry.add("app.job-token", () -> JETON);
        registry.add("app.mail.from", () -> "app@exemple.test");
        registry.add("app.mail.to", () -> "moi@exemple.test");
    }

    @LocalServerPort
    int port;

    private final HttpClient http = HttpClient.newHttpClient();

    @BeforeEach
    void viderBoite() throws Exception {
        SMTP.purgeEmailFromAllMailboxes();
    }

    @Test
    void sansJeton_refuse_et_n_envoie_rien() throws Exception {
        assertThat(declencher(null).statusCode()).isEqualTo(401);
        assertThat(SMTP.getReceivedMessages()).isEmpty();
    }

    @Test
    void jetonFaux_refuse_et_n_envoie_rien() throws Exception {
        assertThat(declencher(JETON + "x").statusCode()).isEqualTo(401);
        assertThat(declencher("court").statusCode()).isEqualTo(401);
        assertThat(SMTP.getReceivedMessages()).isEmpty();
    }

    @Test
    void bonJeton_envoie_le_ping_avec_l_etat_de_la_base() throws Exception {
        HttpResponse<String> reponse = declencher(JETON);

        assertThat(reponse.statusCode()).isEqualTo(200);
        assertThat(reponse.body()).contains("ENVOYÉ");
        MimeMessage[] recus = SMTP.getReceivedMessages();
        assertThat(recus).hasSize(1);
        assertThat(recus[0].getSubject()).isEqualTo(PingService.SUJET);
        assertThat(recus[0].getAllRecipients()[0].toString()).isEqualTo("moi@exemple.test");
        assertThat(GreenMailUtil.getBody(recus[0])).contains("Version du sch");
    }

    @Test
    void get_n_est_pas_accepte() throws Exception {
        HttpRequest requete = HttpRequest.newBuilder(uri("/internal/jobs/weekly-digest"))
                .header(JobController.EN_TETE_JETON, JETON)
                .GET()
                .build();
        assertThat(http.send(requete, HttpResponse.BodyHandlers.ofString()).statusCode())
                .isEqualTo(405);
        assertThat(SMTP.getReceivedMessages()).isEmpty();
    }

    @Test
    void le_front_angular_est_servi_avec_l_api() throws Exception {
        HttpResponse<String> info = http.send(
                HttpRequest.newBuilder(uri("/api/info")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(info.statusCode()).isEqualTo(200);
        assertThat(info.body()).contains("suivi-cadeaux");

        HttpResponse<String> sonde = http.send(
                HttpRequest.newBuilder(uri("/actuator/health/liveness")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(sonde.statusCode()).isEqualTo(200);

        HttpResponse<String> pret = http.send(
                HttpRequest.newBuilder(uri("/actuator/health/readiness")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(pret.statusCode()).isEqualTo(200);
        assertThat(pret.body()).contains("UP");
    }

    private HttpResponse<String> declencher(String jeton) throws Exception {
        HttpRequest.Builder requete = HttpRequest.newBuilder(uri("/internal/jobs/weekly-digest"))
                .POST(HttpRequest.BodyPublishers.noBody());
        if (jeton != null) {
            requete.header(JobController.EN_TETE_JETON, jeton);
        }
        return http.send(requete.build(), HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String chemin) {
        return URI.create("http://localhost:" + port + chemin);
    }
}
