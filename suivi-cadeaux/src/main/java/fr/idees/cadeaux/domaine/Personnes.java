package fr.idees.cadeaux.domaine;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Fiches Personne d'un utilisateur. Toute requête filtre par utilisateur (M2). */
@Service
public class Personnes {

    public record Personne(
            long id, String nom, String trancheAge, BigDecimal budgetHabituel, String notes) {}

    public record Saisie(String nom, String trancheAge, BigDecimal budgetHabituel, String notes) {}

    private static final String COLONNES = "id, nom, tranche_age, budget_habituel, notes";

    private final JdbcClient jdbc;

    Personnes(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<Personne> lister(long utilisateur) {
        return jdbc.sql("select " + COLONNES + " from personne where utilisateur_id = :u order by lower(nom), id")
                .param("u", utilisateur)
                .query(Personnes::lire)
                .list();
    }

    public Personne trouver(long utilisateur, long id) {
        return jdbc.sql("select " + COLONNES + " from personne where id = :id and utilisateur_id = :u")
                .param("id", id)
                .param("u", utilisateur)
                .query(Personnes::lire)
                .optional()
                .orElseThrow(Introuvable::new);
    }

    public Personne creer(long utilisateur, Saisie saisie) {
        Saisie s = valider(saisie);
        long id = jdbc.sql("insert into personne (utilisateur_id, nom, tranche_age, budget_habituel, notes)"
                        + " values (:u, :nom, :age, :budget, :notes) returning id")
                .param("u", utilisateur)
                .param("nom", s.nom())
                .param("age", s.trancheAge())
                .param("budget", s.budgetHabituel())
                .param("notes", s.notes())
                .query(Long.class)
                .single();
        return trouver(utilisateur, id);
    }

    public Personne modifier(long utilisateur, long id, Saisie saisie) {
        Saisie s = valider(saisie);
        int lignes = jdbc.sql("update personne set nom = :nom, tranche_age = :age, budget_habituel = :budget,"
                        + " notes = :notes where id = :id and utilisateur_id = :u")
                .param("nom", s.nom())
                .param("age", s.trancheAge())
                .param("budget", s.budgetHabituel())
                .param("notes", s.notes())
                .param("id", id)
                .param("u", utilisateur)
                .update();
        if (lignes == 0) {
            throw new Introuvable();
        }
        return trouver(utilisateur, id);
    }

    /** Nombre de cadeaux que la suppression effacerait, pour la confirmation (M2). */
    public long compterCadeaux(long utilisateur, long id) {
        trouver(utilisateur, id);
        return jdbc.sql("select count(*) from cadeau k join cible c on c.id = k.cible_id"
                        + " join occasion_personne op on op.id = c.occasion_personne_id"
                        + " where op.personne_id = :id")
                .param("id", id)
                .query(Long.class)
                .single();
    }

    /**
     * Supprime la Personne et volontairement tout son historique, dans l'ordre des dépendances
     * (la clé RESTRICT de Cible interdit de compter sur une cascade, M2). Renvoie le nombre de
     * cadeaux supprimés.
     */
    @Transactional
    public long supprimer(long utilisateur, long id) {
        long cadeaux = compterCadeaux(utilisateur, id);
        String liens = "select id from occasion_personne where personne_id = :id";
        jdbc.sql("delete from cadeau where cible_id in (select id from cible where occasion_personne_id in (" + liens + "))")
                .param("id", id)
                .update();
        jdbc.sql("delete from generation where cible_id in (select id from cible where occasion_personne_id in (" + liens + "))")
                .param("id", id)
                .update();
        jdbc.sql("delete from cible where occasion_personne_id in (" + liens + ")").param("id", id).update();
        jdbc.sql("delete from occasion_personne where personne_id = :id").param("id", id).update();
        jdbc.sql("delete from personne where id = :id and utilisateur_id = :u")
                .param("id", id)
                .param("u", utilisateur)
                .update();
        return cadeaux;
    }

    private static Saisie valider(Saisie s) {
        if (s == null) {
            throw new RequeteInvalide("Corps de requête manquant");
        }
        return new Saisie(
                Saisies.texteObligatoire(s.nom(), "Le nom"),
                Saisies.texteFacultatif(s.trancheAge()),
                Saisies.montant(s.budgetHabituel(), "Le budget habituel"),
                s.notes() == null ? "" : s.notes().strip());
    }

    private static Personne lire(ResultSet rs, int ligne) throws SQLException {
        return new Personne(
                rs.getLong("id"),
                rs.getString("nom"),
                rs.getString("tranche_age"),
                rs.getBigDecimal("budget_habituel"),
                rs.getString("notes"));
    }
}
