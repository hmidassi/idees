package fr.idees.cadeaux.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.ServerSetupTest;
import fr.idees.cadeaux.SupportTest;
import jakarta.mail.internet.MimeMessage;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** T1 : lien magique sur JdbcOneTimeTokenService, jetons en base, 15 min, usage unique. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class LienMagiqueTest {

    @TestConfiguration
    static class Horloge {
        @Bean
        @Primary
        HorlogeModifiable horlogeModifiable() {
            return new HorlogeModifiable();
        }
    }

    @RegisterExtension
    static final GreenMailExtension SMTP = new GreenMailExtension(ServerSetupTest.SMTP);

    private static final Pattern LIEN =
            Pattern.compile("(https://cadeaux\\.exemple\\.test/login/ott\\?token=[0-9a-f-]{36})");

    @DynamicPropertySource
    static void proprietes(DynamicPropertyRegistry registry) {
        SupportTest.proprietes(registry);
    }

    @LocalServerPort
    int port;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    HorlogeModifiable horloge;

    long idAlice;

    @AfterEach
    void viderLesComptes() {
        SupportTest.viderComptes(jdbc);
    }

    @BeforeEach
    void etatInitial() throws Exception {
        SMTP.purgeEmailFromAllMailboxes();
        horloge.recaler();
        jdbc.sql("delete from one_time_tokens").update();
        jdbc.sql("delete from spring_session").update();
        jdbc.sql("delete from identite").update();
        jdbc.sql("delete from utilisateur").update();
        idAlice = creerUtilisateur("alice@exemple.test", "Alice", true);
    }

    // --- Demande du lien -----------------------------------------------------------------

    @Test
    void emailConnu_recoit_un_lien_construit_sur_l_url_configuree() throws Exception {
        Navigateur nav = new Navigateur(port);

        Navigateur.Reponse reponse = demander(nav, "alice@exemple.test");

        assertThat(reponse.statut()).isEqualTo(202);
        MimeMessage[] recus = SMTP.getReceivedMessages();
        assertThat(recus).hasSize(1);
        assertThat(recus[0].getAllRecipients()[0].toString()).isEqualTo("alice@exemple.test");
        assertThat(recus[0].getSubject()).isEqualTo(LienMagiqueService.SUJET);
        String corps = (String) recus[0].getContent();
        assertThat(corps).contains("Alice").contains("15 minutes");
        assertThat(LIEN.matcher(corps).find()).isTrue();
        // Un seul jeton, au nom de l'identifiant de l'utilisateur (pas de son email).
        assertThat(jdbc.sql("select username from one_time_tokens").query(String.class).list())
                .containsExactly(String.valueOf(idAlice));
    }

    @Test
    void email_normalise_avant_recherche() throws Exception {
        demander(new Navigateur(port), "  Alice@EXEMPLE.test ");

        assertThat(SMTP.getReceivedMessages()).hasSize(1);
    }

    @Test
    void emailInconnu_inactif_ou_mal_forme_donne_la_meme_reponse_sans_mail_ni_jeton() throws Exception {
        long idBob = creerUtilisateur("bob@exemple.test", "Bob", false);
        Navigateur nav = new Navigateur(port);
        Navigateur.Reponse reference = demander(nav, "alice@exemple.test");
        SMTP.purgeEmailFromAllMailboxes();
        jdbc.sql("delete from one_time_tokens").update();

        List<String> saisies = new ArrayList<>(List.of("bob@exemple.test", "personne@exemple.test", "", "pas-un-email", "a@b@c"));
        for (int i = 0; i < 100; i++) {
            saisies.add("invente" + i + "@exemple.test");
        }
        for (String saisie : saisies) {
            Navigateur.Reponse r = demander(nav, saisie);
            assertThat(r.statut()).as(saisie).isEqualTo(reference.statut());
            assertThat(r.corps()).as(saisie).isEqualTo(reference.corps());
        }

        assertThat(idBob).isPositive();
        assertThat(SMTP.getReceivedMessages()).isEmpty();
        assertThat(jdbc.sql("select count(*) from one_time_tokens").query(Long.class).single()).isZero();
    }

    @Test
    void host_forge_produit_un_lien_identique() throws Exception {
        // Le client HTTP du JDK interdit de fixer Host : on parle HTTP à la main.
        String corps = "{\"email\":\"alice@exemple.test\"}";
        String requete = "POST /api/auth/lien-magique HTTP/1.1\r\n"
                + "Host: attaquant.exemple\r\nX-Forwarded-Host: attaquant.exemple\r\n"
                + "Cookie: XSRF-TOKEN=abc\r\nX-XSRF-TOKEN: abc\r\n"
                + "Content-Type: application/json\r\nContent-Length: " + corps.getBytes(StandardCharsets.UTF_8).length
                + "\r\nConnection: close\r\n\r\n" + corps;
        String reponse;
        try (Socket socket = new Socket("localhost", port)) {
            OutputStream out = socket.getOutputStream();
            out.write(requete.getBytes(StandardCharsets.UTF_8));
            out.flush();
            InputStream in = socket.getInputStream();
            reponse = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(reponse).startsWith("HTTP/1.1 202");
        String lien = lienDuDernierMail();
        assertThat(lien).startsWith(SupportTest.URL_PUBLIQUE + "/login/ott?token=");
        assertThat((String) SMTP.getReceivedMessages()[0].getContent()).doesNotContain("attaquant");
    }

    @Test
    void demande_sans_csrf_refusee() {
        Navigateur nav = new Navigateur(port);
        nav.get("/api/info"); // pose le cookie XSRF-TOKEN

        assertThat(nav.postJson("/api/auth/lien-magique", "{\"email\":\"alice@exemple.test\"}", false).statut())
                .isEqualTo(403);
        assertThat(SMTP.getReceivedMessages()).isEmpty();
    }

    // --- Confirmation et connexion --------------------------------------------------------

    @Test
    void un_GET_sur_le_lien_ne_connecte_pas_et_ne_consomme_pas_le_jeton() throws Exception {
        String lien = demanderEtLireLien("alice@exemple.test");
        Navigateur scanner = new Navigateur(port);

        Navigateur.Reponse page = scanner.get(chemin(lien));

        assertThat(page.statut()).isEqualTo(200);
        assertThat(page.corps()).contains("Me connecter").contains(jeton(lien));
        assertThat(scanner.get("/api/moi").statut()).isEqualTo(401);
        assertThat(jdbc.sql("select count(*) from one_time_tokens").query(Long.class).single()).isEqualTo(1);
    }

    @Test
    void page_de_confirmation_echappe_le_jeton_et_gere_un_lien_incomplet() {
        Navigateur nav = new Navigateur(port);

        Navigateur.Reponse piege = nav.get("/login/ott?token=%22%3E%3Cscript%3Ealert(1)%3C/script%3E");
        Navigateur.Reponse incomplet = nav.get("/login/ott");

        assertThat(piege.statut()).isEqualTo(200);
        assertThat(piege.corps()).doesNotContain("<script>alert").contains("&quot;&gt;&lt;script&gt;");
        assertThat(incomplet.statut()).isEqualTo(200);
        assertThat(incomplet.corps()).contains("incomplet").doesNotContain("Me connecter");
    }

    @Test
    void confirmation_par_POST_ouvre_la_session_consomme_le_jeton_et_note_la_connexion() throws Exception {
        String lien = demanderEtLireLien("alice@exemple.test");
        Navigateur nav = new Navigateur(port);

        Navigateur.Reponse connexion = confirmer(nav, lien);

        assertThat(connexion.statut()).isEqualTo(302);
        assertThat(connexion.emplacement()).endsWith("/");
        Navigateur.Reponse moi = nav.get("/api/moi");
        assertThat(moi.statut()).isEqualTo(200);
        assertThat(moi.corps()).contains("\"email\":\"alice@exemple.test\"").contains("Alice");
        assertThat(jdbc.sql("select count(*) from one_time_tokens").query(Long.class).single()).isZero();
        assertThat(jdbc.sql("select derniere_connexion from utilisateur where id = ?")
                        .param(idAlice)
                        .query(Timestamp.class)
                        .single())
                .isNotNull();
        // Le nom de principal des sessions est l'id de l'utilisateur, pas son email.
        assertThat(jdbc.sql("select principal_name from spring_session").query(String.class).list())
                .containsExactly(String.valueOf(idAlice));
    }

    @Test
    void jeton_a_usage_unique() throws Exception {
        String lien = demanderEtLireLien("alice@exemple.test");
        Navigateur premier = new Navigateur(port);
        Navigateur second = new Navigateur(port);
        String jeton = jeton(lien);
        Map<String, String> champs2 = champsDeConfirmation(second, lien);

        assertThat(confirmer(premier, lien).emplacement()).endsWith("/");
        Navigateur.Reponse rejeu = second.postFormulaire("/login/ott", champs2);

        assertThat(rejeu.statut()).isEqualTo(302);
        assertThat(rejeu.emplacement()).contains("lien=invalide");
        assertThat(second.get("/api/moi").statut()).isEqualTo(401);
        assertThat(jeton).isNotBlank();
    }

    @Test
    void jeton_valable_15_minutes_pas_plus() throws Exception {
        String lien = demanderEtLireLien("alice@exemple.test");
        Navigateur tard = new Navigateur(port);
        Map<String, String> champs = champsDeConfirmation(tard, lien);

        horloge.avancer(Duration.ofMinutes(15).plusSeconds(1));
        Navigateur.Reponse refuse = tard.postFormulaire("/login/ott", champs);

        assertThat(refuse.emplacement()).contains("lien=invalide");
        assertThat(tard.get("/api/moi").statut()).isEqualTo(401);

        // Contrôle : avant l'échéance, le même parcours réussit.
        horloge.recaler();
        SMTP.purgeEmailFromAllMailboxes();
        String autreLien = demanderEtLireLien("alice@exemple.test");
        Navigateur dansLesTemps = new Navigateur(port);
        Map<String, String> champsOk = champsDeConfirmation(dansLesTemps, autreLien);
        horloge.avancer(Duration.ofMinutes(14));
        assertThat(dansLesTemps.postFormulaire("/login/ott", champsOk).emplacement()).endsWith("/");
        assertThat(dansLesTemps.get("/api/moi").statut()).isEqualTo(200);
    }

    /**
     * Preuve de la revue C1 (CVE-2026-22751 : un jeton, plusieurs sessions). À rejouer à chaque
     * montée de version de Spring Security.
     */
    @Test
    void POST_simultanes_du_meme_jeton_ouvrent_une_seule_session() throws Exception {
        int concurrents = 8;
        ExecutorService pool = Executors.newFixedThreadPool(concurrents);
        try {
            for (int tour = 0; tour < 10; tour++) {
                SMTP.purgeEmailFromAllMailboxes();
                jdbc.sql("delete from spring_session").update();
                String lien = demanderEtLireLien("alice@exemple.test");
                List<Navigateur> navigateurs = new ArrayList<>();
                List<Map<String, String>> formulaires = new ArrayList<>();
                for (int i = 0; i < concurrents; i++) {
                    Navigateur nav = new Navigateur(port);
                    navigateurs.add(nav);
                    formulaires.add(champsDeConfirmation(nav, lien));
                }

                CountDownLatch depart = new CountDownLatch(1);
                List<Future<Navigateur.Reponse>> resultats = new ArrayList<>();
                for (int i = 0; i < concurrents; i++) {
                    Navigateur nav = navigateurs.get(i);
                    Map<String, String> champs = formulaires.get(i);
                    resultats.add(pool.submit(() -> {
                        depart.await();
                        return nav.postFormulaire("/login/ott", champs);
                    }));
                }
                depart.countDown();
                for (Future<Navigateur.Reponse> r : resultats) {
                    r.get();
                }

                long connectes = navigateurs.stream().filter(n -> n.get("/api/moi").statut() == 200).count();
                assertThat(connectes).as("tour %d : sessions ouvertes avec un seul jeton", tour).isEqualTo(1);
                assertThat(jdbc.sql("select count(*) from spring_session").query(Long.class).single())
                        .as("tour %d : sessions en base", tour)
                        .isEqualTo(1);
            }
        } finally {
            pool.shutdown();
        }
    }

    @Test
    void compte_desactive_apres_l_envoi_ne_peut_pas_se_connecter() throws Exception {
        String lien = demanderEtLireLien("alice@exemple.test");
        Navigateur nav = new Navigateur(port);
        Map<String, String> champs = champsDeConfirmation(nav, lien);
        jdbc.sql("update utilisateur set actif = false where id = ?").param(idAlice).update();

        Navigateur.Reponse reponse = nav.postFormulaire("/login/ott", champs);

        assertThat(reponse.emplacement()).contains("lien=invalide");
        assertThat(nav.get("/api/moi").statut()).isEqualTo(401);
    }

    @Test
    void confirmation_sans_csrf_refusee() throws Exception {
        String lien = demanderEtLireLien("alice@exemple.test");
        Navigateur nav = new Navigateur(port);
        nav.get("/api/info");

        Navigateur.Reponse reponse = nav.postFormulaire("/login/ott", Map.of("token", jeton(lien)));

        assertThat(reponse.statut()).isEqualTo(403);
        assertThat(jdbc.sql("select count(*) from one_time_tokens").query(Long.class).single()).isEqualTo(1);
    }

    // --- Session --------------------------------------------------------------------------

    @Test
    void cookie_de_session_dure_30_jours_et_est_protege() throws Exception {
        String lien = demanderEtLireLien("alice@exemple.test");
        Navigateur nav = new Navigateur(port);
        confirmer(nav, lien);

        String session = nav.setCookies.stream()
                .filter(c -> c.startsWith("SESSION="))
                .findFirst()
                .orElseThrow();
        assertThat(session).contains("Max-Age=2592000").contains("HttpOnly").contains("Secure").contains("SameSite=Lax");
        assertThat(jdbc.sql("select max_inactive_interval from spring_session").query(Integer.class).single())
                .isEqualTo(30 * 24 * 3600);
    }

    @Test
    void api_sans_session_repond_401_et_les_routes_publiques_restent_ouvertes() {
        Navigateur nav = new Navigateur(port);

        assertThat(nav.get("/api/moi").statut()).isEqualTo(401);
        // Un appel anonyme ne doit pas créer de session en base.
        assertThat(jdbc.sql("select count(*) from spring_session").query(Long.class).single()).isZero();
        assertThat(nav.get("/api/info").statut()).isEqualTo(200);
        assertThat(nav.get("/actuator/health/liveness").statut()).isEqualTo(200);
        assertThat(nav.aCookie("XSRF-TOKEN")).isTrue();
    }

    // --- Outils ---------------------------------------------------------------------------

    private long creerUtilisateur(String email, String nom, boolean actif) {
        Long id = jdbc.sql("insert into utilisateur (email, nom_affiche, actif) values (?, ?, ?) returning id")
                .param(email)
                .param(nom)
                .param(actif)
                .query(Long.class)
                .single();
        jdbc.sql("insert into identite (utilisateur_id, fournisseur, sujet) values (?, 'EMAIL', ?)")
                .param(id)
                .param(email)
                .update();
        return id;
    }

    private Navigateur.Reponse demander(Navigateur nav, String email) {
        nav.get("/api/info"); // récupère le cookie CSRF, comme le ferait Angular
        String json = "{\"email\":\"" + email + "\"}";
        return nav.postJson("/api/auth/lien-magique", json, true);
    }

    private String demanderEtLireLien(String email) throws Exception {
        assertThat(demander(new Navigateur(port), email).statut()).isEqualTo(202);
        return lienDuDernierMail();
    }

    private String lienDuDernierMail() throws Exception {
        MimeMessage[] recus = SMTP.getReceivedMessages();
        assertThat(recus).isNotEmpty();
        Matcher m = LIEN.matcher((String) recus[recus.length - 1].getContent());
        assertThat(m.find()).as("lien dans le mail").isTrue();
        return m.group(1);
    }

    /** Le lien du mail pointe vers l'URL publique configurée ; en test on vise le serveur local. */
    private static String chemin(String lien) {
        return lien.substring(SupportTest.URL_PUBLIQUE.length());
    }

    private static String jeton(String lien) {
        return lien.substring(lien.indexOf("token=") + "token=".length());
    }

    /** Ouvre la page de confirmation (GET) et prépare le formulaire que le bouton enverrait. */
    private Map<String, String> champsDeConfirmation(Navigateur nav, String lien) {
        Navigateur.Reponse page = nav.get(chemin(lien));
        assertThat(page.statut()).isEqualTo(200);
        return Map.of("token", jeton(lien), "_csrf", nav.csrfDuFormulaire(page));
    }

    private Navigateur.Reponse confirmer(Navigateur nav, String lien) {
        return nav.postFormulaire("/login/ott", champsDeConfirmation(nav, lien));
    }
}
