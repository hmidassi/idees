package fr.idees.cadeaux.domaine;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** Cadeaux d'une Cible et leurs transitions d'état (D14). */
@Service
public class Cadeaux {

    public enum Source { MOI, IA }

    public record Cadeau(
            long id, long cibleId, String libelle, BigDecimal prix, StatutCadeau statut,
            Set<StatutCadeau> suivants, Source source) {}

    /** Cadeau d'une autre Cible de la même Personne : historique ou engagé (plan, modèle). */
    public record CadeauAilleurs(
            long id, String libelle, BigDecimal prix, StatutCadeau statut, String occasion,
            int annee, LocalDate date) {}

    public record Saisie(String libelle, BigDecimal prix) {}

    public record SaisieStatut(String statut) {}

    private static final String COLONNES = "k.id, k.cible_id, k.libelle, k.prix, k.statut, k.source";
    private static final String PROPRIETE = " join cible c on c.id = k.cible_id"
            + " join occasion_personne op on op.id = c.occasion_personne_id"
            + " where k.id = :id and op.utilisateur_id = :u";

    private final JdbcClient jdbc;

    Cadeaux(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Cadeau trouver(long utilisateur, long id) {
        return jdbc.sql("select " + COLONNES + " from cadeau k" + PROPRIETE)
                .params(Map.of("id", id, "u", utilisateur))
                .query(Cadeaux::lire)
                .optional()
                .orElseThrow(Introuvable::new);
    }

    /** Ajout manuel (source MOI) ; la propriété de la Cible est vérifiée par l'appelant. */
    Cadeau ajouter(long utilisateur, long cibleId, Saisie saisie) {
        Saisie s = valider(saisie);
        long id = jdbc.sql("insert into cadeau (cible_id, libelle, prix) values (:c, :l, :p) returning id")
                .param("c", cibleId)
                .param("l", s.libelle())
                .param("p", s.prix())
                .query(Long.class)
                .single();
        return trouver(utilisateur, id);
    }

    public Cadeau modifier(long utilisateur, long id, Saisie saisie) {
        trouver(utilisateur, id);
        Saisie s = valider(saisie);
        jdbc.sql("update cadeau set libelle = :l, prix = :p, modifie_le = now() where id = :id")
                .param("l", s.libelle())
                .param("p", s.prix())
                .param("id", id)
                .update();
        return trouver(utilisateur, id);
    }

    /** Avance ou recule d'un cran (D14) ; tout autre changement répond 409. */
    public Cadeau changerStatut(long utilisateur, long id, SaisieStatut saisie) {
        Cadeau actuel = trouver(utilisateur, id);
        StatutCadeau cible = Saisies.valeurDe(StatutCadeau.class, saisie == null ? null : saisie.statut(), "Statut");
        if (!actuel.statut().peutPasserA(cible)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Passage de " + actuel.statut() + " à " + cible + " impossible");
        }
        // Le statut attendu dans le WHERE évite d'écraser un changement concurrent.
        int lignes = jdbc.sql("update cadeau set statut = :s, modifie_le = now() where id = :id and statut = :avant")
                .params(Map.of("s", cible.name(), "id", id, "avant", actuel.statut().name()))
                .update();
        if (lignes == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Le cadeau a changé entre-temps");
        }
        return trouver(utilisateur, id);
    }

    public void supprimer(long utilisateur, long id) {
        trouver(utilisateur, id);
        jdbc.sql("delete from cadeau where id = :id").param("id", id).update();
    }

    List<Cadeau> deLaCible(long cibleId) {
        return jdbc.sql("select " + COLONNES + " from cadeau k where k.cible_id = :c order by k.cree_le, k.id")
                .param("c", cibleId)
                .query(Cadeaux::lire)
                .list();
    }

    /** Cadeaux de la Personne sur toute <em>autre</em> Cible, dans les statuts donnés. */
    List<CadeauAilleurs> ailleurs(long personneId, long cibleCourante, List<StatutCadeau> statuts) {
        return jdbc.sql("select k.id, k.libelle, k.prix, k.statut, o.libelle, c.annee, c.date_effective"
                        + " from cadeau k join cible c on c.id = k.cible_id"
                        + " join occasion_personne op on op.id = c.occasion_personne_id"
                        + " join occasion o on o.id = op.occasion_id"
                        + " where op.personne_id = :p and c.id <> :c and k.statut in (:statuts)"
                        + " order by c.date_effective desc, k.id")
                .param("p", personneId)
                .param("c", cibleCourante)
                .param("statuts", statuts.stream().map(Enum::name).toList())
                .query((rs, n) -> new CadeauAilleurs(rs.getLong(1), rs.getString(2), rs.getBigDecimal(3),
                        StatutCadeau.valueOf(rs.getString(4)), rs.getString(5), rs.getInt(6),
                        rs.getObject(7, LocalDate.class)))
                .list();
    }

    private static Saisie valider(Saisie s) {
        if (s == null) {
            throw new RequeteInvalide("Corps de requête manquant");
        }
        return new Saisie(Saisies.texteObligatoire(s.libelle(), "Le libellé"), Saisies.montant(s.prix(), "Le prix"));
    }

    private static Cadeau lire(ResultSet rs, int ligne) throws SQLException {
        StatutCadeau statut = StatutCadeau.valueOf(rs.getString("statut"));
        return new Cadeau(
                rs.getLong("id"),
                rs.getLong("cible_id"),
                rs.getString("libelle"),
                rs.getBigDecimal("prix"),
                statut,
                statut.suivants(),
                Source.valueOf(rs.getString("source")));
    }
}
