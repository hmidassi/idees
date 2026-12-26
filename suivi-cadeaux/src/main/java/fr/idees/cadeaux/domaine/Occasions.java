package fr.idees.cadeaux.domaine;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Occasions d'un utilisateur et leurs liens avec ses Personnes (Occasion_Personne). */
@Service
public class Occasions {

    public enum Type { ANNIVERSAIRE, NOEL, SAINT_VALENTIN, PERSONNALISEE }

    public enum Recurrence { ANNUELLE, UNIQUE }

    public record Occasion(
            long id, String libelle, Type type, LocalDate dateReference, Recurrence recurrence,
            List<Lien> personnes) {}

    /** Lien Occasion_Personne ; {@code actif = false} : retiré, historique conservé (M2). */
    public record Lien(long personneId, String nom, BigDecimal budget, boolean actif) {}

    public record Saisie(String libelle, String type, LocalDate dateReference, String recurrence) {}

    public record SaisieLien(Long personneId, BigDecimal budget) {}

    private final JdbcClient jdbc;

    Occasions(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<Occasion> lister(long utilisateur) {
        return jdbc.sql("select id from occasion where utilisateur_id = :u"
                        + " order by to_char(date_reference, 'MM-DD'), lower(libelle), id")
                .param("u", utilisateur)
                .query(Long.class)
                .list()
                .stream()
                .map(id -> trouver(utilisateur, id))
                .toList();
    }

    public Occasion trouver(long utilisateur, long id) {
        record Ligne(long id, String libelle, String type, LocalDate date, String recurrence) {}
        Ligne l = jdbc.sql("select id, libelle, type, date_reference, recurrence from occasion"
                        + " where id = :id and utilisateur_id = :u")
                .param("id", id)
                .param("u", utilisateur)
                .query((rs, n) -> new Ligne(rs.getLong(1), rs.getString(2), rs.getString(3),
                        rs.getObject(4, LocalDate.class), rs.getString(5)))
                .optional()
                .orElseThrow(Introuvable::new);
        List<Lien> liens = jdbc.sql("select p.id, p.nom, op.budget, op.actif from occasion_personne op"
                        + " join personne p on p.id = op.personne_id"
                        + " where op.occasion_id = :id order by op.actif desc, lower(p.nom)")
                .param("id", id)
                .query(Occasions::lireLien)
                .list();
        return new Occasion(l.id(), l.libelle(), Type.valueOf(l.type()), l.date(),
                Recurrence.valueOf(l.recurrence()), liens);
    }

    public Occasion creer(long utilisateur, Saisie saisie) {
        Saisie s = valider(saisie);
        long id = jdbc.sql("insert into occasion (utilisateur_id, libelle, type, date_reference, recurrence)"
                        + " values (:u, :libelle, :type, :date, :recurrence) returning id")
                .param("u", utilisateur)
                .param("libelle", s.libelle())
                .param("type", s.type())
                .param("date", s.dateReference())
                .param("recurrence", s.recurrence())
                .query(Long.class)
                .single();
        return trouver(utilisateur, id);
    }

    /** Modifie l'Occasion et recalcule la date effective de ses Cibles. */
    @Transactional
    public Occasion modifier(long utilisateur, long id, Saisie saisie) {
        Saisie s = valider(saisie);
        int lignes = jdbc.sql("update occasion set libelle = :libelle, type = :type, date_reference = :date,"
                        + " recurrence = :recurrence where id = :id and utilisateur_id = :u")
                .param("libelle", s.libelle())
                .param("type", s.type())
                .param("date", s.dateReference())
                .param("recurrence", s.recurrence())
                .param("id", id)
                .param("u", utilisateur)
                .update();
        if (lignes == 0) {
            throw new Introuvable();
        }
        record CibleAnnee(long id, int annee) {}
        jdbc.sql("select c.id, c.annee from cible c join occasion_personne op on op.id = c.occasion_personne_id"
                        + " where op.occasion_id = :id")
                .param("id", id)
                .query((rs, n) -> new CibleAnnee(rs.getLong(1), rs.getInt(2)))
                .list()
                .forEach(c -> jdbc.sql("update cible set date_effective = :date where id = :id")
                        .param("date", Calendrier.dateEffective(s.dateReference(), c.annee()))
                        .param("id", c.id())
                        .update());
        return trouver(utilisateur, id);
    }

    public long compterCadeaux(long utilisateur, long id) {
        trouver(utilisateur, id);
        return jdbc.sql("select count(*) from cadeau k join cible c on c.id = k.cible_id"
                        + " join occasion_personne op on op.id = c.occasion_personne_id"
                        + " where op.occasion_id = :id")
                .param("id", id)
                .query(Long.class)
                .single();
    }

    /** Supprime l'Occasion, ses Cibles et leurs Cadeaux (M2) ; renvoie le nombre de cadeaux. */
    @Transactional
    public long supprimer(long utilisateur, long id) {
        long cadeaux = compterCadeaux(utilisateur, id);
        String liens = "select id from occasion_personne where occasion_id = :id";
        jdbc.sql("delete from cadeau where cible_id in (select id from cible where occasion_personne_id in (" + liens + "))")
                .param("id", id)
                .update();
        jdbc.sql("delete from generation where cible_id in (select id from cible where occasion_personne_id in (" + liens + "))")
                .param("id", id)
                .update();
        jdbc.sql("delete from cible where occasion_personne_id in (" + liens + ")").param("id", id).update();
        jdbc.sql("delete from occasion_personne where occasion_id = :id").param("id", id).update();
        jdbc.sql("delete from occasion where id = :id and utilisateur_id = :u")
                .param("id", id)
                .param("u", utilisateur)
                .update();
        return cadeaux;
    }

    /**
     * Ajoute une Personne à l'Occasion, ou réactive son lien existant avec son historique
     * (revue d'ingénierie n° 2, D12). Les deux doivent appartenir à l'utilisateur (sinon 404).
     */
    public Occasion lier(long utilisateur, long occasionId, SaisieLien saisie) {
        if (saisie == null || saisie.personneId() == null) {
            throw new RequeteInvalide("La personne est obligatoire");
        }
        trouver(utilisateur, occasionId);
        long personneId = saisie.personneId();
        boolean personneAMoi = jdbc.sql("select count(*) from personne where id = :p and utilisateur_id = :u")
                .param("p", personneId)
                .param("u", utilisateur)
                .query(Long.class)
                .single() == 1;
        if (!personneAMoi) {
            throw new Introuvable();
        }
        jdbc.sql("insert into occasion_personne (utilisateur_id, occasion_id, personne_id, budget)"
                        + " values (:u, :o, :p, :budget)"
                        + " on conflict (occasion_id, personne_id) do update set actif = true, budget = excluded.budget")
                .param("u", utilisateur)
                .param("o", occasionId)
                .param("p", personneId)
                .param("budget", Saisies.montant(saisie.budget(), "Le budget"))
                .update();
        return trouver(utilisateur, occasionId);
    }

    /**
     * Retire une Personne de l'Occasion. Le lien est désactivé s'il porte des Cibles
     * (historique conservé, M2), supprimé sinon.
     */
    @Transactional
    public Occasion retirer(long utilisateur, long occasionId, long personneId) {
        trouver(utilisateur, occasionId);
        Long lien = jdbc.sql("select id from occasion_personne where occasion_id = :o and personne_id = :p"
                        + " and utilisateur_id = :u")
                .param("o", occasionId)
                .param("p", personneId)
                .param("u", utilisateur)
                .query(Long.class)
                .optional()
                .orElseThrow(Introuvable::new);
        long cibles = jdbc.sql("select count(*) from cible where occasion_personne_id = :l")
                .param("l", lien)
                .query(Long.class)
                .single();
        String sql = cibles > 0
                ? "update occasion_personne set actif = false where id = :l"
                : "delete from occasion_personne where id = :l";
        jdbc.sql(sql).param("l", lien).update();
        return trouver(utilisateur, occasionId);
    }

    private static Saisie valider(Saisie s) {
        if (s == null) {
            throw new RequeteInvalide("Corps de requête manquant");
        }
        if (s.dateReference() == null) {
            throw new RequeteInvalide("La date est obligatoire");
        }
        String recurrence = s.recurrence() == null ? Recurrence.ANNUELLE.name() : s.recurrence();
        return new Saisie(
                Saisies.texteObligatoire(s.libelle(), "Le libellé"),
                Saisies.valeurDe(Type.class, s.type(), "Type").name(),
                s.dateReference(),
                Saisies.valeurDe(Recurrence.class, recurrence, "Récurrence").name());
    }

    private static Lien lireLien(ResultSet rs, int ligne) throws SQLException {
        return new Lien(rs.getLong(1), rs.getString(2), rs.getBigDecimal(3), rs.getBoolean(4));
    }
}
