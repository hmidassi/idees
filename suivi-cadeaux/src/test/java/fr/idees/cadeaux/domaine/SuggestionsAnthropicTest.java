package fr.idees.cadeaux.domaine;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;

import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.github.tomakehurst.wiremock.stubbing.Scenario;
import com.github.tomakehurst.wiremock.verification.LoggedRequest;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.json.JsonMapper;

/**
 * Avec une clé, l'adaptateur Anthropic est choisi. Le vrai SDK parle à un faux serveur : ces
 * tests prouvent ce qu'on envoie et ce qu'on fait des réponses, pas le comportement de l'API.
 */
class SuggestionsAnthropicTest extends BaseDomaine {

    @RegisterExtension
    static final WireMockExtension IA = WireMockExtension.newInstance()
            .options(wireMockConfig().dynamicPort())
            .build();

    private static final String CHEMIN = "/v1/messages";
    private static final String LOT = "{\"idees\":[" + idee("Sécateur", 20, 30) + "," + idee("Thé vert", 10, 15) + ","
            + idee("Cours de poterie", 25, 40) + "]}";

    @DynamicPropertySource
    static void ia(DynamicPropertyRegistry registry) {
        registry.add("app.ia.cle", () -> "cle-de-test");
        registry.add("app.ia.url", IA::baseUrl);
    }

    long personne;
    long occasion;
    long cible;

    @BeforeEach
    void jeuDeDonnees() {
        personne = alice.post("/api/personnes", "{\"nom\":\"Zébulon\",\"trancheAge\":\"60-70 ans\","
                + "\"budgetHabituel\":45,\"notes\":\"aime le jardin\"}").id("$.id");
        occasion = creerOccasion(alice, "Fête de Zébulon", "ANNIVERSAIRE", "1960-03-17", "ANNUELLE");
        lier(alice, occasion, personne);
        cible = ouvrirCible(alice, occasion, personne, 2027);
    }

    private static String idee(String titre, int min, int max) {
        return "{\"titre\":\"" + titre + "\",\"prixMin\":" + min + ",\"prixMax\":" + max
                + ",\"justification\":\"La personne aime le jardin.\",\"categorie\":\"jardin\"}";
    }

    private static String reponse(String texte, String fin) {
        return JsonMapper.shared().writeValueAsString(Map.of(
                "id", "msg_1", "type", "message", "role", "assistant", "model", "claude-opus-5-6",
                "content", List.of(Map.of("type", "text", "text", texte)),
                "stop_reason", fin,
                "usage", Map.of("input_tokens", 100, "output_tokens", 40)));
    }

    private Api.Reponse generer() {
        return alice.post("/api/cibles/" + cible + "/suggestions", null);
    }

    private long generations() {
        return jdbc.sql("select count(*) from generation").query(Long.class).single();
    }

    @Test
    void le_contexte_exclut_nom_et_dates_et_contient_les_exclusions() {
        IA.stubFor(post(urlPathEqualTo(CHEMIN)).willReturn(okJson(reponse(LOT, "end_turn"))));
        long autre = ouvrirCible(alice, occasion, personne, 2026);
        statut(alice, ajouterCadeau(alice, autre, "Plaid"), "A_ACHETER", "PRET", "OFFERT");
        statut(alice, ajouterCadeau(alice, autre, "Vase bleu"), "A_ACHETER");
        statut(alice, ajouterCadeau(alice, autre, "Cravate"), "ECARTE");
        ajouterCadeau(alice, cible, "Arrosoir");

        assertThat(generer().statut()).isEqualTo(200);

        LoggedRequest requete = IA.findAll(postRequestedFor(urlPathEqualTo(CHEMIN))).getFirst();
        String corps = requete.getBodyAsString();
        assertThat(requete.getHeader("Authorization")).isEqualTo("Bearer cle-de-test");
        assertThat(corps).doesNotContain("Zébulon", "1960", "2026", "2027", "03-17", "alice");
        String message = JsonPath.read(corps, "$.messages[0].content");
        assertThat(message).contains("anniversaire", "60-70 ans", "45 €", "aime le jardin");
        assertThat(message.substring(message.indexOf("<deja_vus>"), message.indexOf("</deja_vus>")))
                .contains("Plaid", "Vase bleu", "Arrosoir")
                .doesNotContain("Cravate");
        assertThat(message.substring(message.indexOf("<ecartes>"))).contains("Cravate").doesNotContain("Plaid");
        // L'effort et le schéma partagent output_config : aucun ne doit effacer l'autre.
        assertThat(JsonPath.<String>read(corps, "$.output_config.effort")).isEqualTo("medium");
        assertThat(JsonPath.<String>read(corps, "$.output_config.format.type")).isEqualTo("json_schema");
        assertThat(JsonPath.<String>read(corps, "$.model")).isEqualTo("claude-opus-5-6");
    }

    @Test
    void seuls_les_30_ecartes_les_plus_recents_sont_envoyes() {
        IA.stubFor(post(urlPathEqualTo(CHEMIN)).willReturn(okJson(reponse(LOT, "end_turn"))));
        for (int i = 1; i <= 31; i++) {
            statut(alice, ajouterCadeau(alice, cible, "Rejet-" + i + "."), "ECARTE");
        }

        generer();

        String corps = IA.findAll(postRequestedFor(urlPathEqualTo(CHEMIN))).getFirst().getBodyAsString();
        assertThat(corps).contains("Rejet-31.", "Rejet-2.").doesNotContain("Rejet-1.");
    }

    @Test
    void le_lot_est_enregistre_avec_ses_jetons() {
        IA.stubFor(post(urlPathEqualTo(CHEMIN)).willReturn(okJson(reponse(LOT, "end_turn"))));

        Api.Reponse r = generer();

        assertThat(r.<List<String>>lire("$.cadeaux[*].libelle"))
                .containsExactly("Sécateur", "Thé vert", "Cours de poterie");
        assertThat(r.<Double>lire("$.cadeaux[0].prixMin")).isEqualTo(20.0);
        assertThat(jdbc.sql("select modele || ' ' || jetons_entree || ' ' || jetons_sortie from generation")
                        .query(String.class).single())
                .isEqualTo("claude-opus-5-6 100 40");
    }

    @Test
    void une_reponse_invalide_est_reessayee_une_fois_et_ses_jetons_sont_comptes() {
        IA.stubFor(post(urlPathEqualTo(CHEMIN)).inScenario("essais")
                .whenScenarioStateIs(Scenario.STARTED)
                .willReturn(okJson(reponse("{\"idees\":[" + idee("Seule", 1, 2) + "]}", "end_turn")))
                .willSetStateTo("second"));
        IA.stubFor(post(urlPathEqualTo(CHEMIN)).inScenario("essais")
                .whenScenarioStateIs("second")
                .willReturn(okJson(reponse(LOT, "end_turn"))));

        assertThat(generer().<List<Object>>lire("$.cadeaux")).hasSize(3);
        assertThat(jdbc.sql("select jetons_entree from generation").query(Long.class).single()).isEqualTo(200);
    }

    @Test
    void deux_reponses_invalides_503_sans_rien_enregistrer() {
        for (String mauvaise : List.of(
                reponse(LOT.replace("\"prixMin\":20", "\"prixMin\":99"), "end_turn"),
                reponse("{\"idees\":[{\"titre\":\"cou", "max_tokens"),
                reponse("pas du JSON", "end_turn"),
                reponse("", "refusal"),
                reponse(LOT, "schema_enforcement_failed"))) {
            IA.resetAll();
            IA.stubFor(post(urlPathEqualTo(CHEMIN)).willReturn(okJson(mauvaise)));

            Api.Reponse r = generer();

            assertThat(r.statut()).as(mauvaise).isEqualTo(503);
            IA.verify(2, postRequestedFor(urlPathEqualTo(CHEMIN)));
        }
        assertThat(generations()).isZero();
        assertThat(alice.get("/api/cibles/" + cible).<List<Object>>lire("$.cadeaux")).isEmpty();
    }

    @Test
    void api_en_panne_503_le_quota_est_consomme_et_la_demande_suivante_reussit() {
        IA.stubFor(post(urlPathEqualTo(CHEMIN)).willReturn(aResponse().withStatus(500)));
        assertThat(generer().statut()).isEqualTo(503);
        assertThat(generations()).isZero();
        assertThat(alice.get("/api/cibles/" + cible).<Integer>lire("$.quotaIa.restantes")).isEqualTo(9);

        IA.resetAll();
        IA.stubFor(post(urlPathEqualTo(CHEMIN)).willReturn(okJson(reponse(LOT, "end_turn"))));
        assertThat(generer().statut()).isEqualTo(200);
        assertThat(generations()).isEqualTo(1);
    }
}
