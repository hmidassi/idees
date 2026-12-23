package fr.idees.cadeaux.domaine;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Étape 2 : CRUD, Cibles à la volée, transitions, historique, liens actifs/inactifs. */
class DomaineTest extends BaseDomaine {

    @Test
    void crud_personne_et_saisie_invalide() {
        long id = creerPersonne(alice, "Papa");
        assertThat(alice.get("/api/personnes").<List<?>>lire("$")).hasSize(1);

        Api.Reponse modif = alice.put("/api/personnes/" + id,
                "{\"nom\":\" Papa \",\"trancheAge\":\"60-70 ans\",\"notes\":\"jardinage\",\"budgetHabituel\":40}");
        assertThat(modif.statut()).isEqualTo(200);
        assertThat(modif.<String>lire("$.nom")).isEqualTo("Papa");
        assertThat(modif.<String>lire("$.trancheAge")).isEqualTo("60-70 ans");

        assertThat(alice.post("/api/personnes", "{\"nom\":\"  \"}").statut()).isEqualTo(400);
        assertThat(alice.post("/api/personnes", "{\"nom\":\"X\",\"budgetHabituel\":-1}").statut()).isEqualTo(400);
        assertThat(alice.get("/api/personnes/999999").statut()).isEqualTo(404);
    }

    @Test
    void prochaines_cree_les_cibles_de_la_fenetre_y_compris_l_annee_suivante() {
        horloge.fixer(LocalDate.of(2026, 12, 20));
        long papa = creerPersonne(alice, "Papa");
        long noel = creerOccasion(alice, "Noël", "NOEL", "2000-12-25", "ANNUELLE");
        long anniv = creerOccasion(alice, "Anniversaire de Papa", "ANNIVERSAIRE", "1960-01-10", "ANNUELLE");
        long ete = creerOccasion(alice, "Anniversaire d'été", "ANNIVERSAIRE", "1960-07-10", "ANNUELLE");
        lier(alice, noel, papa);
        lier(alice, anniv, papa);
        lier(alice, ete, papa);

        Api.Reponse r = alice.get("/api/prochaines?jours=30");

        assertThat(r.<List<String>>lire("$[*].occasion")).containsExactly("Noël", "Anniversaire de Papa");
        assertThat(r.<List<Integer>>lire("$[*].annee")).containsExactly(2026, 2027);
        assertThat(r.<List<Integer>>lire("$[*].joursRestants")).containsExactly(5, 21);
        assertThat(r.<Double>lire("$[0].budget")).isEqualTo(30.0);
        assertThat(r.<List<Boolean>>lire("$[*].aPreparer")).containsExactly(true, true);
        // Deuxième appel : aucune Cible en double (unicité lien + année).
        alice.get("/api/prochaines?jours=30");
        assertThat(jdbc.sql("select count(*) from cible").query(Long.class).single()).isEqualTo(2);
    }

    @Test
    void occasion_unique_absente_l_annee_suivante() {
        horloge.fixer(LocalDate.of(2027, 3, 1));
        long ami = creerPersonne(alice, "Ami");
        long cremaillere = creerOccasion(alice, "Crémaillère", "PERSONNALISEE", "2027-03-20", "UNIQUE");
        lier(alice, cremaillere, ami);
        assertThat(alice.get("/api/prochaines?jours=30").<List<?>>lire("$")).hasSize(1);

        horloge.fixer(LocalDate.of(2028, 3, 1));
        assertThat(alice.get("/api/prochaines?jours=30").<List<?>>lire("$")).isEmpty();
        Api.Reponse refus = alice.post("/api/cibles",
                "{\"occasionId\":" + cremaillere + ",\"personneId\":" + ami + ",\"annee\":2028}");
        assertThat(refus.statut()).isEqualTo(400);
    }

    @Test
    void transitions_d_un_cran_et_saut_refuse() {
        long papa = creerPersonne(alice, "Papa");
        long noel = creerOccasion(alice, "Noël", "NOEL", "2000-12-25", "ANNUELLE");
        lier(alice, noel, papa);
        long cible = ouvrirCible(alice, noel, papa, 2026);
        long livre = ajouterCadeau(alice, cible, "Livre de jardinage");

        Api.Reponse saut = alice.post("/api/cadeaux/" + livre + "/statut", "{\"statut\":\"OFFERT\"}");
        assertThat(saut.statut()).isEqualTo(409);

        statut(alice, livre, "A_ACHETER", "PRET", "OFFERT", "PRET");
        Api.Reponse c = alice.get("/api/cibles/" + cible);
        assertThat(c.<String>lire("$.cadeaux[0].statut")).isEqualTo("PRET");
        assertThat(c.<List<String>>lire("$.cadeaux[0].suivants")).containsExactlyInAnyOrder("OFFERT", "A_ACHETER");
        assertThat(c.<Boolean>lire("$.resume.aPreparer")).isFalse();

        assertThat(alice.delete("/api/cadeaux/" + livre).statut()).isEqualTo(204);
        assertThat(alice.get("/api/cibles/" + cible).<List<?>>lire("$.cadeaux")).isEmpty();
    }

    @Test
    void historique_et_engages_viennent_des_autres_cibles_de_la_personne() {
        long papa = creerPersonne(alice, "Papa");
        long noel = creerOccasion(alice, "Noël", "NOEL", "2000-12-25", "ANNUELLE");
        long anniv = creerOccasion(alice, "Anniversaire", "ANNIVERSAIRE", "1960-03-14", "ANNUELLE");
        lier(alice, noel, papa);
        lier(alice, anniv, papa);
        long noel2026 = ouvrirCible(alice, noel, papa, 2026);
        long anniv2027 = ouvrirCible(alice, anniv, papa, 2027);
        long noel2027 = ouvrirCible(alice, noel, papa, 2027);
        statut(alice, ajouterCadeau(alice, noel2026, "Écharpe"), "A_ACHETER", "PRET", "OFFERT");
        statut(alice, ajouterCadeau(alice, anniv2027, "Sécateur"), "A_ACHETER");
        ajouterCadeau(alice, anniv2027, "Simple idée");

        Api.Reponse c = alice.get("/api/cibles/" + noel2027);

        assertThat(c.<List<String>>lire("$.historique[*].libelle")).containsExactly("Écharpe");
        assertThat(c.<List<String>>lire("$.engages[*].libelle")).containsExactly("Sécateur");
    }

    @Test
    void budget_de_la_cible_surcharge_puis_lien_puis_habituel() {
        long papa = creerPersonne(alice, "Papa");
        long noel = creerOccasion(alice, "Noël", "NOEL", "2000-12-25", "ANNUELLE");
        alice.post("/api/occasions/" + noel + "/personnes", "{\"personneId\":" + papa + ",\"budget\":50}");
        long cible = ouvrirCible(alice, noel, papa, 2026);
        assertThat(alice.get("/api/cibles/" + cible).<Double>lire("$.resume.budget")).isEqualTo(50.0);

        Api.Reponse r = alice.put("/api/cibles/" + cible + "/budget", "{\"budget\":80}");
        assertThat(r.<Double>lire("$.resume.budget")).isEqualTo(80.0);
        assertThat(r.<Double>lire("$.budgetSurcharge")).isEqualTo(80.0);

        r = alice.put("/api/cibles/" + cible + "/budget", "{\"budget\":null}");
        assertThat(r.<Double>lire("$.resume.budget")).isEqualTo(50.0);
    }

    @Test
    void retirer_une_personne_garde_son_historique_et_la_sort_des_echeances_puis_la_rajouter_la_retrouve() {
        horloge.fixer(LocalDate.of(2026, 12, 1));
        long papa = creerPersonne(alice, "Papa");
        long noel = creerOccasion(alice, "Noël", "NOEL", "2000-12-25", "ANNUELLE");
        lier(alice, noel, papa);
        long cible = alice.get("/api/prochaines?jours=30").id("$[0].id");
        statut(alice, ajouterCadeau(alice, cible, "Écharpe"), "A_ACHETER", "PRET", "OFFERT");

        Api.Reponse retrait = alice.delete("/api/occasions/" + noel + "/personnes/" + papa);
        assertThat(retrait.<Boolean>lire("$.personnes[0].actif")).isFalse();
        assertThat(alice.get("/api/prochaines?jours=30").<List<?>>lire("$")).isEmpty();
        assertThat(alice.get("/api/cibles/" + cible).<List<String>>lire("$.cadeaux[*].libelle"))
                .containsExactly("Écharpe");

        lier(alice, noel, papa);
        assertThat(alice.get("/api/prochaines?jours=30").id("$[0].id")).isEqualTo(cible);
    }

    @Test
    void retirer_un_lien_sans_cible_le_supprime() {
        long papa = creerPersonne(alice, "Papa");
        long noel = creerOccasion(alice, "Noël", "NOEL", "2000-12-25", "ANNUELLE");
        lier(alice, noel, papa);

        Api.Reponse r = alice.delete("/api/occasions/" + noel + "/personnes/" + papa);

        assertThat(r.<List<?>>lire("$.personnes")).isEmpty();
    }

    @Test
    void supprimer_une_personne_annonce_puis_efface_ses_cadeaux() {
        long papa = creerPersonne(alice, "Papa");
        long noel = creerOccasion(alice, "Noël", "NOEL", "2000-12-25", "ANNUELLE");
        lier(alice, noel, papa);
        long cible = ouvrirCible(alice, noel, papa, 2026);
        ajouterCadeau(alice, cible, "A");
        ajouterCadeau(alice, cible, "B");

        assertThat(alice.get("/api/personnes/" + papa + "/suppression").<Integer>lire("$.cadeaux")).isEqualTo(2);
        assertThat(alice.delete("/api/personnes/" + papa).<Integer>lire("$.cadeauxSupprimes")).isEqualTo(2);
        assertThat(jdbc.sql("select count(*) from cible").query(Long.class).single()).isZero();
        assertThat(alice.get("/api/occasions/" + noel).<List<?>>lire("$.personnes")).isEmpty();
    }

    @Test
    void supprimer_une_occasion_efface_ses_cibles_mais_garde_les_personnes() {
        long papa = creerPersonne(alice, "Papa");
        long noel = creerOccasion(alice, "Noël", "NOEL", "2000-12-25", "ANNUELLE");
        lier(alice, noel, papa);
        ajouterCadeau(alice, ouvrirCible(alice, noel, papa, 2026), "A");

        assertThat(alice.delete("/api/occasions/" + noel).<Integer>lire("$.cadeauxSupprimes")).isEqualTo(1);
        assertThat(alice.get("/api/personnes/" + papa).statut()).isEqualTo(200);
    }

    @Test
    void changer_la_date_d_une_occasion_recalcule_ses_cibles() {
        long papa = creerPersonne(alice, "Papa");
        long anniv = creerOccasion(alice, "Anniversaire", "ANNIVERSAIRE", "1960-03-14", "ANNUELLE");
        lier(alice, anniv, papa);
        long cible = ouvrirCible(alice, anniv, papa, 2027);

        alice.put("/api/occasions/" + anniv,
                "{\"libelle\":\"Anniversaire\",\"type\":\"ANNIVERSAIRE\",\"dateReference\":\"1960-03-15\"}");

        assertThat(alice.get("/api/cibles/" + cible).<String>lire("$.resume.date")).isEqualTo("2027-03-15");
    }

    @Test
    void personnes_d_une_occasion_listees_avec_leur_lien() {
        long papa = creerPersonne(alice, "Papa");
        long noel = creerOccasion(alice, "Noël", "NOEL", "2000-12-25", "ANNUELLE");
        lier(alice, noel, papa);

        Api.Reponse r = alice.get("/api/occasions");

        assertThat(r.<List<Map<String, Object>>>lire("$[0].personnes")).hasSize(1);
        assertThat(r.<String>lire("$[0].personnes[0].nom")).isEqualTo("Papa");
        assertThat(alice.get("/api/personnes/" + papa + "/cibles").<List<?>>lire("$")).isEmpty();
    }
}
