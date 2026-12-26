package fr.idees.cadeaux.domaine;

import fr.idees.cadeaux.domaine.Occasions.Recurrence;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cibles : occurrence d'une Occasion pour une Personne une année donnée (D3), créées à la
 * volée avec une unicité (lien, année) (M2). C'est l'unité de travail : budget, cadeaux,
 * historique et récap se calculent par Cible.
 */
@Service
public class Cibles {

    /** Horizon maximal de la vue « prochaines occasions », en jours. */
    public static final int HORIZON_MAX = 366;

    public record Resume(
            long id, int annee, LocalDate date, long joursRestants,
            long occasionId, String occasion, Occasions.Type type,
            long personneId, String personne, boolean lienActif,
            BigDecimal budget, long idees, long engages, long offerts,
            /** Aucun cadeau engagé ni offert : la Cible figurerait dans le récap. */
            boolean aPreparer) {}

    public record Detail(
            Resume resume, BigDecimal budgetSurcharge,
            List<Cadeaux.Cadeau> cadeaux, List<Cadeaux.CadeauAilleurs> historique,
            List<Cadeaux.CadeauAilleurs> engages,
            /** Générations IA encore possibles aujourd'hui, pour l'état du bouton (M6). */
            QuotaIa.Etat quotaIa) {}

    public record Ouverture(Long occasionId, Long personneId, Integer annee) {}

    public record SaisieBudget(BigDecimal budget) {}

    private static final String RESUME = "select c.id, c.annee, c.date_effective,"
            + " coalesce(c.budget, op.budget, p.budget_habituel) as budget,"
            + " o.id as occasion_id, o.libelle, o.type, p.id as personne_id, p.nom, op.actif,"
            + " count(k.id) filter (where k.statut = 'IDEE') as idees,"
            + " count(k.id) filter (where k.statut in ('A_ACHETER', 'PRET')) as engages,"
            + " count(k.id) filter (where k.statut = 'OFFERT') as offerts"
            + " from cible c"
            + " join occasion_personne op on op.id = c.occasion_personne_id"
            + " join occasion o on o.id = op.occasion_id"
            + " join personne p on p.id = op.personne_id"
            + " left join cadeau k on k.cible_id = c.id"
            + " where op.utilisateur_id = :u and ";
    private static final String GROUPE = " group by c.id, op.id, o.id, p.id";

    private final JdbcClient jdbc;
    private final Calendrier calendrier;
    private final Cadeaux cadeaux;
    private final QuotaIa quotaIa;

    Cibles(JdbcClient jdbc, Calendrier calendrier, Cadeaux cadeaux, QuotaIa quotaIa) {
        this.jdbc = jdbc;
        this.calendrier = calendrier;
        this.cadeaux = cadeaux;
        this.quotaIa = quotaIa;
    }

    /**
     * Cibles dont la date tombe dans [aujourd'hui, aujourd'hui + jours], quelle que soit
     * l'année, pour les liens actifs ; celles qui manquent sont créées. Un lien inactif sort
     * des échéances, même pour une Cible déjà créée (M2).
     */
    @Transactional
    public List<Resume> prochaines(long utilisateur, int jours) {
        int horizon = Math.clamp(jours, 1, HORIZON_MAX);
        LocalDate debut = calendrier.aujourdhui();
        LocalDate fin = debut.plusDays(horizon);
        record Lien(long id, LocalDate reference, Recurrence recurrence) {}
        List<Lien> liens = jdbc.sql("select op.id, o.date_reference, o.recurrence from occasion_personne op"
                        + " join occasion o on o.id = op.occasion_id"
                        + " where op.utilisateur_id = :u and op.actif")
                .param("u", utilisateur)
                .query((rs, n) -> new Lien(rs.getLong(1), rs.getObject(2, LocalDate.class),
                        Recurrence.valueOf(rs.getString(3))))
                .list();
        for (Lien lien : liens) {
            List<Integer> annees = lien.recurrence() == Recurrence.UNIQUE
                    ? List.of(lien.reference().getYear())
                    : List.of(debut.getYear(), debut.getYear() + 1);
            for (int annee : annees) {
                LocalDate date = Calendrier.dateEffective(lien.reference(), annee);
                if (!date.isBefore(debut) && !date.isAfter(fin)) {
                    assurer(lien.id(), annee, date);
                }
            }
        }
        return jdbc.sql(RESUME + "op.actif and c.date_effective between :debut and :fin" + GROUPE
                        + " order by c.date_effective, lower(p.nom)")
                .params(Map.of("u", utilisateur, "debut", debut, "fin", fin))
                .query(this::lireResume)
                .list();
    }

    /** Toutes les Cibles d'une Personne, la plus récente d'abord. */
    public List<Resume> pourPersonne(long utilisateur, long personneId) {
        return jdbc.sql(RESUME + "p.id = :p" + GROUPE + " order by c.date_effective desc")
                .params(Map.of("u", utilisateur, "p", personneId))
                .query(this::lireResume)
                .list();
    }

    /**
     * Ouvre (trouve ou crée) la Cible d'une Occasion et d'une Personne pour une année, par
     * exemple pour saisir après coup les cadeaux d'un Noël passé. Le lien doit exister.
     */
    @Transactional
    public Detail ouvrir(long utilisateur, Ouverture saisie) {
        if (saisie == null || saisie.occasionId() == null || saisie.personneId() == null || saisie.annee() == null) {
            throw new RequeteInvalide("Occasion, personne et année sont obligatoires");
        }
        record Lien(long id, LocalDate reference, Recurrence recurrence) {}
        Lien lien = jdbc.sql("select op.id, o.date_reference, o.recurrence from occasion_personne op"
                        + " join occasion o on o.id = op.occasion_id"
                        + " where op.occasion_id = :o and op.personne_id = :p and op.utilisateur_id = :u")
                .params(Map.of("o", saisie.occasionId(), "p", saisie.personneId(), "u", utilisateur))
                .query((rs, n) -> new Lien(rs.getLong(1), rs.getObject(2, LocalDate.class),
                        Recurrence.valueOf(rs.getString(3))))
                .optional()
                .orElseThrow(Introuvable::new);
        int annee = saisie.annee();
        if (annee < 1900 || annee > 2200) {
            throw new RequeteInvalide("Année invalide");
        }
        if (lien.recurrence() == Recurrence.UNIQUE && annee != lien.reference().getYear()) {
            throw new RequeteInvalide("Cette occasion n'a lieu qu'en " + lien.reference().getYear());
        }
        long id = assurer(lien.id(), annee, Calendrier.dateEffective(lien.reference(), annee));
        return detail(utilisateur, id);
    }

    public Detail detail(long utilisateur, long id) {
        Resume resume = resume(utilisateur, id);
        BigDecimal surcharge = jdbc.sql("select budget from cible where id = :id")
                .param("id", id)
                .query(BigDecimal.class)
                .optional()
                .orElse(null);
        return new Detail(
                resume,
                surcharge,
                cadeaux.deLaCible(id),
                cadeaux.ailleurs(resume.personneId(), id, List.of(StatutCadeau.OFFERT)),
                cadeaux.ailleurs(resume.personneId(), id, List.of(StatutCadeau.A_ACHETER, StatutCadeau.PRET)),
                quotaIa.etat(utilisateur));
    }

    /** Surcharge le budget pour cette année ; {@code null} revient au budget du lien. */
    public Detail modifierBudget(long utilisateur, long id, SaisieBudget saisie) {
        resume(utilisateur, id);
        jdbc.sql("update cible set budget = :b where id = :id")
                .param("b", saisie == null ? null : Saisies.montant(saisie.budget(), "Le budget"))
                .param("id", id)
                .update();
        return detail(utilisateur, id);
    }

    /** Vérifie que la Cible appartient à l'utilisateur (sinon 404). */
    void verifier(long utilisateur, long id) {
        resume(utilisateur, id);
    }

    private Resume resume(long utilisateur, long id) {
        return jdbc.sql(RESUME + "c.id = :id" + GROUPE)
                .params(Map.of("u", utilisateur, "id", id))
                .query(this::lireResume)
                .optional()
                .orElseThrow(Introuvable::new);
    }

    private long assurer(long lien, int annee, LocalDate date) {
        jdbc.sql("insert into cible (occasion_personne_id, annee, date_effective) values (:l, :a, :d)"
                        + " on conflict (occasion_personne_id, annee) do nothing")
                .params(Map.of("l", lien, "a", annee, "d", date))
                .update();
        return jdbc.sql("select id from cible where occasion_personne_id = :l and annee = :a")
                .params(Map.of("l", lien, "a", annee))
                .query(Long.class)
                .single();
    }

    private Resume lireResume(ResultSet rs, int ligne) throws SQLException {
        LocalDate date = rs.getObject("date_effective", LocalDate.class);
        return new Resume(
                rs.getLong("id"),
                rs.getInt("annee"),
                date,
                ChronoUnit.DAYS.between(calendrier.aujourdhui(), date),
                rs.getLong("occasion_id"),
                rs.getString("libelle"),
                Occasions.Type.valueOf(rs.getString("type")),
                rs.getLong("personne_id"),
                rs.getString("nom"),
                rs.getBoolean("actif"),
                rs.getBigDecimal("budget"),
                rs.getLong("idees"),
                rs.getLong("engages"),
                rs.getLong("offerts"),
                rs.getLong("engages") == 0 && rs.getLong("offerts") == 0);
    }
}
