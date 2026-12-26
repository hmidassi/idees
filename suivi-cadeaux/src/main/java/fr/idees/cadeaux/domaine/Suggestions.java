package fr.idees.cadeaux.domaine;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

/** Génération d'idées par l'IA pour une Cible, à la demande de l'utilisateur. */
@Service
public class Suggestions {

    /** Seuls les ÉCARTÉ les plus récents partent vers l'IA (D14). */
    static final int MAX_ECARTES = 30;

    private static final Logger LOG = LoggerFactory.getLogger(Suggestions.class);

    private final SuggestionPort port;
    private final Personnes personnes;
    private final Cibles cibles;
    private final Cadeaux cadeaux;
    private final QuotaIa quota;
    private final JdbcClient jdbc;
    private final TransactionTemplate transaction;

    Suggestions(SuggestionPort port, Personnes personnes, Cibles cibles, Cadeaux cadeaux, QuotaIa quota,
            JdbcClient jdbc, TransactionTemplate transaction) {
        this.port = port;
        this.personnes = personnes;
        this.cibles = cibles;
        this.cadeaux = cadeaux;
        this.quota = quota;
        this.jdbc = jdbc;
        this.transaction = transaction;
    }

    /**
     * Volontairement sans {@code @Transactional} : l'appel IA peut durer une minute et ne doit
     * retenir aucune connexion du pool. Seul l'enregistrement du lot est transactionnel.
     */
    public Cibles.Detail generer(long utilisateur, long cibleId) {
        Cibles.Detail detail = cibles.detail(utilisateur, cibleId);
        if (!detail.resume().lienActif()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cette personne a été retirée de l'occasion");
        }
        SuggestionPort.Contexte contexte = contexte(utilisateur, detail);
        // Compté avant l'appel : une demande en échec consomme aussi le quota (M6).
        if (!quota.prendre(utilisateur)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Limite de " + detail.quotaIa().limite() + " générations atteinte aujourd'hui, réessaie demain");
        }
        SuggestionPort.Lot lot;
        try {
            lot = port.proposer(contexte);
        } catch (SuggestionPort.Indisponible e) {
            LOG.warn("Suggestions indisponibles pour la cible {}", cibleId, e);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Suggestions indisponibles pour le moment, réessaie plus tard");
        }
        transaction.executeWithoutResult(t -> enregistrer(utilisateur, cibleId, contexte, lot));
        return cibles.detail(utilisateur, cibleId);
    }

    private SuggestionPort.Contexte contexte(long utilisateur, Cibles.Detail detail) {
        Personnes.Personne personne = personnes.trouver(utilisateur, detail.resume().personneId());
        List<String> dejaVus = Stream.concat(
                        Stream.concat(detail.historique().stream(), detail.engages().stream())
                                .map(Cadeaux.CadeauAilleurs::libelle),
                        // Les idées déjà présentes sur la Cible : régénérer apporte du nouveau (R3-9).
                        detail.cadeaux().stream()
                                .filter(k -> k.statut() != StatutCadeau.ECARTE)
                                .map(Cadeaux.Cadeau::libelle))
                .distinct()
                .toList();
        return new SuggestionPort.Contexte(
                detail.resume().type(), personne.trancheAge(), personne.notes(), detail.resume().budget(),
                dejaVus, cadeaux.ecartes(personne.id(), MAX_ECARTES));
    }

    private void enregistrer(long utilisateur, long cibleId, SuggestionPort.Contexte contexte, SuggestionPort.Lot lot) {
        // La Cible a pu être supprimée pendant l'appel : 404 plutôt qu'une violation de clé.
        cibles.verifier(utilisateur, cibleId);
        long generation = jdbc.sql("insert into generation (cible_id, modele, jetons_entree, jetons_sortie, empreinte)"
                        + " values (:c, :m, :e, :s, :h) returning id")
                .param("c", cibleId)
                .param("m", lot.modele())
                .param("e", lot.jetonsEntree())
                .param("s", lot.jetonsSortie())
                .param("h", empreinte(contexte))
                .query(Long.class)
                .single();
        lot.idees().forEach(idee -> cadeaux.ajouterSuggestion(cibleId, generation, idee));
    }

    private static String empreinte(SuggestionPort.Contexte contexte) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(contexte.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
