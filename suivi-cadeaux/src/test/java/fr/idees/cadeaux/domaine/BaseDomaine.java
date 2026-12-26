package fr.idees.cadeaux.domaine;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.ServerSetupTest;
import fr.idees.cadeaux.SupportTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** Contexte commun des tests du domaine : deux comptes, horloge réglable, base vidée. */
// Clé vide : jamais d'appel réel, même si ANTHROPIC_API_KEY est définie sur le poste. Une classe
// peut la redéfinir par @DynamicPropertySource, qui est prioritaire.
@SpringBootTest(properties = "app.ia.cle=")
abstract class BaseDomaine {

    @TestConfiguration
    static class Horloge {
        @Bean
        @Primary
        HorlogeFixe horlogeFixe() {
            return new HorlogeFixe();
        }
    }

    @RegisterExtension
    static final GreenMailExtension SMTP = new GreenMailExtension(ServerSetupTest.SMTP);

    @DynamicPropertySource
    static void proprietes(DynamicPropertyRegistry registry) {
        SupportTest.proprietes(registry);
    }

    @Autowired
    JdbcClient jdbc;

    @Autowired
    HorlogeFixe horloge;

    @Autowired
    WebApplicationContext contexte;

    MockMvc mvc;
    long idAlice;
    long idBruno;
    Api alice;
    Api bruno;

    @BeforeEach
    void preparer() {
        viderDomaine(jdbc);
        SupportTest.viderComptes(jdbc);
        horloge.recaler();
        mvc = MockMvcBuilders.webAppContextSetup(contexte).apply(springSecurity()).build();
        idAlice = compte("alice@exemple.test");
        idBruno = compte("bruno@exemple.test");
        alice = new Api(mvc, idAlice);
        bruno = new Api(mvc, idBruno);
    }

    @AfterEach
    void nettoyer() {
        viderDomaine(jdbc);
        SupportTest.viderComptes(jdbc);
    }

    static void viderDomaine(JdbcClient jdbc) {
        jdbc.sql("delete from cadeau").update();
        jdbc.sql("delete from generation").update();
        jdbc.sql("delete from compteur").update();
        jdbc.sql("delete from cible").update();
        jdbc.sql("delete from occasion_personne").update();
        jdbc.sql("delete from occasion").update();
        jdbc.sql("delete from personne").update();
    }

    private long compte(String email) {
        return jdbc.sql("insert into utilisateur (email, nom_affiche) values (:e, 'X') returning id")
                .param("e", email)
                .query(Long.class)
                .single();
    }

    long creerPersonne(Api api, String nom) {
        return api.post("/api/personnes", "{\"nom\":\"" + nom + "\",\"budgetHabituel\":30}").id("$.id");
    }

    long creerOccasion(Api api, String libelle, String type, String date, String recurrence) {
        return api.post("/api/occasions", "{\"libelle\":\"" + libelle + "\",\"type\":\"" + type
                        + "\",\"dateReference\":\"" + date + "\",\"recurrence\":\"" + recurrence + "\"}")
                .id("$.id");
    }

    void lier(Api api, long occasion, long personne) {
        api.post("/api/occasions/" + occasion + "/personnes", "{\"personneId\":" + personne + "}");
    }

    long ouvrirCible(Api api, long occasion, long personne, int annee) {
        return api.post("/api/cibles", "{\"occasionId\":" + occasion + ",\"personneId\":" + personne
                        + ",\"annee\":" + annee + "}")
                .id("$.resume.id");
    }

    long ajouterCadeau(Api api, long cible, String libelle) {
        return api.post("/api/cibles/" + cible + "/cadeaux", "{\"libelle\":\"" + libelle + "\",\"prix\":25}").id("$.id");
    }

    void statut(Api api, long cadeau, String... statuts) {
        for (String s : statuts) {
            Api.Reponse r = api.post("/api/cadeaux/" + cadeau + "/statut", "{\"statut\":\"" + s + "\"}");
            if (r.statut() != 200) {
                throw new AssertionError("statut " + s + " : " + r);
            }
        }
    }
}
