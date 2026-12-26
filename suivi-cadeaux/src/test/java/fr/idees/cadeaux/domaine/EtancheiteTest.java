package fr.idees.cadeaux.domaine;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * M2, test obligatoire (revue d'ingénierie n° 2, D10) sur un jeu à deux utilisateurs :
 * <ol>
 *   <li>chaque route avec un identifiant dans le chemin répond 404 pour une ressource d'autrui ;
 *   <li>chaque route de liste ne renvoie que les ressources de l'utilisateur de session ;
 *   <li>chaque route d'écriture répond 404 quand le corps cite une ressource d'autrui.
 * </ol>
 * Une route {@code /api/**} absente de ce test le fait échouer, sauf si elle figure dans la
 * liste d'exclusion revue ci-dessous (routes sans ressource d'utilisateur).
 */
class EtancheiteTest extends BaseDomaine {

    /** Routes sans ressource d'utilisateur : lien magique, informations, profil de session. */
    private static final Set<String> EXCLUES = Set.of(
            "POST /api/auth/lien-magique",
            "GET /api/info",
            "GET /api/moi");

    record Cas(HttpMethod methode, String motif, String chemin, String corps, int attendu) {
        String route() {
            return methode.name() + " " + motif;
        }
    }

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping routes;

    long personneA;
    long occasionA;
    long cibleA;
    long cadeauA;
    long personneB;
    long occasionB;

    @BeforeEach
    void jeuDeDonnees() {
        personneA = creerPersonne(alice, "Mamie");
        occasionA = creerOccasion(alice, "Noël", "NOEL", "2000-12-25", "ANNUELLE");
        lier(alice, occasionA, personneA);
        cibleA = ouvrirCible(alice, occasionA, personneA, 2026);
        cadeauA = ajouterCadeau(alice, cibleA, "Plaid");
        personneB = creerPersonne(bruno, "Tonton");
        occasionB = creerOccasion(bruno, "Fête", "PERSONNALISEE", "2000-06-21", "ANNUELLE");
    }

    private List<Cas> casDeBruno() {
        String personne = "{\"nom\":\"Pirate\"}";
        String occasion = "{\"libelle\":\"Pirate\",\"type\":\"NOEL\",\"dateReference\":\"2000-12-25\"}";
        String cadeau = "{\"libelle\":\"Pirate\"}";
        List<Cas> cas = new ArrayList<>();
        // 1. Identifiant d'autrui dans le chemin → 404.
        cas.add(new Cas(HttpMethod.GET, "/api/personnes/{id}", "/api/personnes/" + personneA, null, 404));
        cas.add(new Cas(HttpMethod.PUT, "/api/personnes/{id}", "/api/personnes/" + personneA, personne, 404));
        cas.add(new Cas(HttpMethod.DELETE, "/api/personnes/{id}", "/api/personnes/" + personneA, null, 404));
        cas.add(new Cas(HttpMethod.GET, "/api/personnes/{id}/suppression", "/api/personnes/" + personneA + "/suppression", null, 404));
        cas.add(new Cas(HttpMethod.GET, "/api/personnes/{id}/cibles", "/api/personnes/" + personneA + "/cibles", null, 404));
        cas.add(new Cas(HttpMethod.GET, "/api/occasions/{id}", "/api/occasions/" + occasionA, null, 404));
        cas.add(new Cas(HttpMethod.PUT, "/api/occasions/{id}", "/api/occasions/" + occasionA, occasion, 404));
        cas.add(new Cas(HttpMethod.DELETE, "/api/occasions/{id}", "/api/occasions/" + occasionA, null, 404));
        cas.add(new Cas(HttpMethod.GET, "/api/occasions/{id}/suppression", "/api/occasions/" + occasionA + "/suppression", null, 404));
        cas.add(new Cas(HttpMethod.POST, "/api/occasions/{id}/personnes", "/api/occasions/" + occasionA + "/personnes",
                "{\"personneId\":" + personneB + "}", 404));
        cas.add(new Cas(HttpMethod.DELETE, "/api/occasions/{id}/personnes/{personneId}",
                "/api/occasions/" + occasionA + "/personnes/" + personneA, null, 404));
        cas.add(new Cas(HttpMethod.GET, "/api/cibles/{id}", "/api/cibles/" + cibleA, null, 404));
        cas.add(new Cas(HttpMethod.PUT, "/api/cibles/{id}/budget", "/api/cibles/" + cibleA + "/budget", "{\"budget\":1}", 404));
        cas.add(new Cas(HttpMethod.POST, "/api/cibles/{id}/cadeaux", "/api/cibles/" + cibleA + "/cadeaux", cadeau, 404));
        cas.add(new Cas(HttpMethod.POST, "/api/cibles/{id}/suggestions", "/api/cibles/" + cibleA + "/suggestions", null, 404));
        cas.add(new Cas(HttpMethod.PUT, "/api/cadeaux/{id}", "/api/cadeaux/" + cadeauA, cadeau, 404));
        cas.add(new Cas(HttpMethod.POST, "/api/cadeaux/{id}/statut", "/api/cadeaux/" + cadeauA + "/statut", "{\"statut\":\"A_ACHETER\"}", 404));
        cas.add(new Cas(HttpMethod.DELETE, "/api/cadeaux/{id}", "/api/cadeaux/" + cadeauA, null, 404));
        // 3. Identifiant d'autrui dans le corps, ressource du chemin à soi → 404.
        cas.add(new Cas(HttpMethod.POST, "/api/occasions/{id}/personnes", "/api/occasions/" + occasionB + "/personnes",
                "{\"personneId\":" + personneA + "}", 404));
        cas.add(new Cas(HttpMethod.DELETE, "/api/occasions/{id}/personnes/{personneId}",
                "/api/occasions/" + occasionB + "/personnes/" + personneA, null, 404));
        cas.add(new Cas(HttpMethod.POST, "/api/cibles", "/api/cibles",
                "{\"occasionId\":" + occasionA + ",\"personneId\":" + personneA + ",\"annee\":2026}", 404));
        cas.add(new Cas(HttpMethod.POST, "/api/cibles", "/api/cibles",
                "{\"occasionId\":" + occasionB + ",\"personneId\":" + personneA + ",\"annee\":2026}", 404));
        // 2. Listes et créations : rien d'autrui n'apparaît (vérifié en détail plus bas).
        cas.add(new Cas(HttpMethod.GET, "/api/personnes", "/api/personnes", null, 200));
        cas.add(new Cas(HttpMethod.GET, "/api/occasions", "/api/occasions", null, 200));
        cas.add(new Cas(HttpMethod.GET, "/api/prochaines", "/api/prochaines?jours=366", null, 200));
        cas.add(new Cas(HttpMethod.POST, "/api/personnes", "/api/personnes", personne, 201));
        cas.add(new Cas(HttpMethod.POST, "/api/occasions", "/api/occasions", occasion, 201));
        return cas;
    }

    @Test
    void aucune_route_ne_donne_acces_aux_donnees_d_autrui() {
        for (Cas c : casDeBruno()) {
            Api.Reponse r = bruno.envoyer(c.methode(), c.chemin(), c.corps());
            assertThat(r.statut()).as(c.methode() + " " + c.chemin() + " " + c.corps()).isEqualTo(c.attendu());
        }

        // Les données d'Alice sont intactes et seules visibles pour elle.
        Api.Reponse cible = alice.get("/api/cibles/" + cibleA);
        assertThat(cible.<List<String>>lire("$.cadeaux[*].libelle")).containsExactly("Plaid");
        assertThat(cible.<List<String>>lire("$.cadeaux[*].statut")).containsExactly("IDEE");
        assertThat(cible.<Object>lire("$.budgetSurcharge")).isNull();
        assertThat(alice.get("/api/personnes").<List<String>>lire("$[*].nom")).containsExactly("Mamie");
        assertThat(alice.get("/api/occasions").<List<String>>lire("$[*].libelle")).containsExactly("Noël");
        assertThat(alice.get("/api/occasions/" + occasionA).<List<Integer>>lire("$.personnes[*].personneId"))
                .containsExactly((int) personneA);
    }

    @Test
    void les_listes_ne_renvoient_que_les_ressources_de_la_session() {
        lier(bruno, occasionB, personneB);

        assertThat(bruno.get("/api/personnes").<List<String>>lire("$[*].nom")).containsExactly("Tonton");
        assertThat(bruno.get("/api/occasions").<List<String>>lire("$[*].libelle")).containsExactly("Fête");
        assertThat(bruno.get("/api/prochaines?jours=366").<List<String>>lire("$[*].personne")).containsExactly("Tonton");
        assertThat(alice.get("/api/prochaines?jours=366").<List<String>>lire("$[*].personne")).containsExactly("Mamie");
    }

    @Test
    void toute_route_de_l_api_est_couverte_ou_exclue() {
        Set<String> declarees = new TreeSet<>();
        routes.getHandlerMethods().keySet().forEach(info -> info.getMethodsCondition().getMethods()
                .forEach(m -> info.getPatternValues().stream()
                        .filter(motif -> motif.startsWith("/api/"))
                        .forEach(motif -> declarees.add(m.name() + " " + motif))));
        Set<String> couvertes = new TreeSet<>(EXCLUES);
        casDeBruno().forEach(c -> couvertes.add(c.route()));

        assertThat(couvertes).as("routes testées ou exclues").containsAll(declarees);
        assertThat(declarees).as("exclusions et cas qui ne correspondent à aucune route").containsAll(couvertes);
    }
}
