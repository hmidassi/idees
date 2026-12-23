package fr.idees.cadeaux.auth;

import static org.assertj.core.api.Assertions.assertThat;

import fr.idees.cadeaux.SupportTest;
import java.net.ServerSocket;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** SMTP injoignable : la demande ne casse pas et ne révèle pas que le compte existe. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class LienMagiqueSmtpEnPanneTest {

    @DynamicPropertySource
    static void proprietes(DynamicPropertyRegistry registry) throws Exception {
        int portFerme;
        try (ServerSocket libre = new ServerSocket(0)) {
            portFerme = libre.getLocalPort();
        }
        SupportTest.proprietes(registry, portFerme);
    }

    @LocalServerPort
    int port;

    @Autowired
    JdbcClient jdbc;

    @AfterEach
    void viderLesComptes() {
        SupportTest.viderComptes(jdbc);
    }

    @BeforeEach
    void etatInitial() {
        jdbc.sql("delete from one_time_tokens").update();
        jdbc.sql("delete from identite").update();
        jdbc.sql("delete from utilisateur").update();
        Long id = jdbc.sql("insert into utilisateur (email, nom_affiche) values ('alice@exemple.test', 'Alice') returning id")
                .query(Long.class)
                .single();
        jdbc.sql("insert into identite (utilisateur_id, fournisseur, sujet) values (?, 'EMAIL', 'alice@exemple.test')")
                .param(id)
                .update();
    }

    @Test
    void echec_d_envoi_donne_la_meme_reponse_qu_un_envoi_reussi() {
        Navigateur nav = new Navigateur(port);
        nav.get("/api/info");

        Navigateur.Reponse connu = nav.postJson("/api/auth/lien-magique", "{\"email\":\"alice@exemple.test\"}", true);
        Navigateur.Reponse inconnu = nav.postJson("/api/auth/lien-magique", "{\"email\":\"zoe@exemple.test\"}", true);

        assertThat(connu.statut()).isEqualTo(202);
        assertThat(connu.corps()).isEqualTo(inconnu.corps());
    }
}
