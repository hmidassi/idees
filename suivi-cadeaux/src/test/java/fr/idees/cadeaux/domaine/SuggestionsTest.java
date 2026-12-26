package fr.idees.cadeaux.domaine;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Génération d'idées sans clé (adaptateur factice, D18) et quota par utilisateur (M6). */
class SuggestionsTest extends BaseDomaine {

    @Autowired
    Compteurs compteurs;

    long personne;
    long occasion;
    long cible;

    @BeforeEach
    void jeuDeDonnees() {
        personne = creerPersonne(alice, "Mamie");
        occasion = creerOccasion(alice, "Noël", "NOEL", "2000-12-25", "ANNUELLE");
        lier(alice, occasion, personne);
        cible = ouvrirCible(alice, occasion, personne, 2026);
    }

    private Api.Reponse generer() {
        return alice.post("/api/cibles/" + cible + "/suggestions", null);
    }

    @Test
    void sans_cle_trois_idees_IA_sont_enregistrees() {
        Api.Reponse r = generer();

        assertThat(r.statut()).isEqualTo(200);
        assertThat(r.<List<String>>lire("$.cadeaux[*].source")).containsExactly("IA", "IA", "IA");
        assertThat(r.<List<String>>lire("$.cadeaux[*].statut")).containsOnly("IDEE");
        assertThat(r.<List<String>>lire("$.cadeaux[*].justification")).hasSize(3).doesNotContainNull();
        assertThat(r.<List<Double>>lire("$.cadeaux[*].prixMax")).containsOnly(30.0);
        assertThat(r.<Object>lire("$.cadeaux[0].prix")).isNull();
        assertThat(r.<Integer>lire("$.quotaIa.restantes")).isEqualTo(9);
        assertThat(jdbc.sql("select modele from generation where cible_id = :c").param("c", cible)
                        .query(String.class).list())
                .containsExactly("factice");
    }

    @Test
    void regenerer_apporte_de_nouvelles_idees_et_une_idee_ecartee_ne_revient_pas() {
        long ecartee = generer().id("$.cadeaux[0].id");
        statut(alice, ecartee, "ECARTE");

        generer();
        Api.Reponse r = generer();

        assertThat(r.<List<String>>lire("$.cadeaux[*].libelle")).hasSize(9).doesNotHaveDuplicates();
    }

    @Test
    void la_onzieme_generation_du_jour_est_refusee_puis_le_quota_repart_le_lendemain() {
        horloge.fixer(LocalDate.of(2026, 12, 1));
        for (int i = 0; i < 10; i++) {
            assertThat(generer().statut()).isEqualTo(200);
        }

        Api.Reponse refus = generer();
        assertThat(refus.statut()).isEqualTo(429);
        assertThat(alice.get("/api/cibles/" + cible).<Integer>lire("$.quotaIa.restantes")).isZero();
        assertThat(alice.get("/api/cibles/" + cible).<List<Object>>lire("$.cadeaux")).hasSize(30);

        horloge.fixer(LocalDate.of(2026, 12, 2));
        assertThat(generer().statut()).isEqualTo(200);
    }

    @Test
    void le_quota_est_propre_a_chaque_utilisateur() {
        generer();

        long p = creerPersonne(bruno, "Tonton");
        long o = creerOccasion(bruno, "Noël", "NOEL", "2000-12-25", "ANNUELLE");
        lier(bruno, o, p);
        assertThat(bruno.get("/api/cibles/" + ouvrirCible(bruno, o, p, 2026)).<Integer>lire("$.quotaIa.restantes"))
                .isEqualTo(10);
    }

    @Test
    void le_compteur_ne_depasse_pas_sa_limite_en_concurrence() throws Exception {
        List<Future<Boolean>> essais = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(20)) {
            for (int i = 0; i < 20; i++) {
                essais.add(pool.submit(() -> compteurs.incrementer("essai", "jour", 5)));
            }
        }
        int acceptes = 0;
        for (Future<Boolean> essai : essais) {
            acceptes += essai.get() ? 1 : 0;
        }
        assertThat(acceptes).isEqualTo(5);
        assertThat(compteurs.valeur("essai", "jour")).isEqualTo(5);
    }

    @Test
    void personne_retiree_de_l_occasion_409_sans_consommer_le_quota() {
        alice.delete("/api/occasions/" + occasion + "/personnes/" + personne);

        assertThat(generer().statut()).isEqualTo(409);
        assertThat(alice.get("/api/cibles/" + cible).<Integer>lire("$.quotaIa.restantes")).isEqualTo(10);
    }

    @Test
    void supprimer_la_personne_ou_l_occasion_supprime_aussi_les_generations() {
        generer();
        assertThat(alice.delete("/api/personnes/" + personne).statut()).isEqualTo(200);

        personne = creerPersonne(alice, "Papa");
        lier(alice, occasion, personne);
        cible = ouvrirCible(alice, occasion, personne, 2026);
        generer();
        assertThat(alice.delete("/api/occasions/" + occasion).statut()).isEqualTo(200);

        assertThat(jdbc.sql("select count(*) from generation").query(Long.class).single()).isZero();
    }
}
