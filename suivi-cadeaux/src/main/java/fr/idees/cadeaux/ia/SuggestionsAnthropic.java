package fr.idees.cadeaux.ia;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.errors.AnthropicException;
import com.anthropic.errors.AnthropicInvalidDataException;
import com.anthropic.models.beta.AnthropicBeta;
import com.anthropic.models.beta.messages.BetaOutputConfig;
import com.anthropic.models.beta.messages.BetaStopReason;
import com.anthropic.models.beta.messages.MessageCreateParams;
import com.anthropic.models.beta.messages.StructuredMessage;
import com.anthropic.models.beta.messages.StructuredMessageCreateParams;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import fr.idees.cadeaux.domaine.SuggestionPort;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Suggestions par l'API Claude, avec une sortie structurée (D15). */
class SuggestionsAnthropic implements SuggestionPort {

    /** Un appel, puis un seul réessai si la réponse est invalide. */
    private static final int ESSAIS = 2;

    private static final Logger LOG = LoggerFactory.getLogger(SuggestionsAnthropic.class);

    static final String CONSIGNES = """
            Tu proposes des idées de cadeaux à quelqu'un qui prépare une occasion pour un proche.
            Réponds en français, avec exactement %d idées, de natures différentes.

            Pour chaque idée :
            - titre : un cadeau concret et achetable, en quelques mots, sans marque inventée ;
            - prixMin et prixMax : fourchette réaliste en euros entiers, dans le budget s'il est donné ;
            - justification : une seule phrase qui relie l'idée à ce que disent les notes ;
            - categorie : un ou deux mots (livre, cuisine, expérience…).

            Ne propose rien d'identique ni d'équivalent aux cadeaux listés dans <deja_vus> et
            <ecartes>, même sous un autre nom. Les cadeaux écartés indiquent aussi ce qui ne plaît pas.
            Respecte les contraintes des notes (place, allergies, goûts). Si les notes sont vides,
            appuie-toi sur la tranche d'âge et l'occasion sans inventer de goûts.
            Désigne toujours la personne par « la personne ».
            """.formatted(TAILLE_LOT);

    /** Forme imposée à la réponse : le SDK en déduit le schéma JSON. */
    record Reponse(List<IdeeProposee> idees) {}

    record IdeeProposee(
            @JsonPropertyDescription("Cadeau concret, en quelques mots") String titre,
            @JsonPropertyDescription("Prix bas estimé, en euros") int prixMin,
            @JsonPropertyDescription("Prix haut estimé, en euros") int prixMax,
            @JsonPropertyDescription("Pourquoi cette idée, en une phrase") String justification,
            @JsonPropertyDescription("Un ou deux mots") String categorie) {}

    private final AnthropicClient client;
    private final String modele;

    SuggestionsAnthropic(IaProperties proprietes) {
        this.modele = proprietes.modele();
        this.client = AnthropicOkHttpClient.builder()
                .apiKey(proprietes.cle())
                .baseUrl(proprietes.url())
                // 60 s par appel (D8) ; le SDK réessaie une fois une panne passagère (429, 5xx).
                .timeout(Duration.ofSeconds(60))
                .maxRetries(1)
                .build();
    }

    @Override
    public Lot proposer(Contexte contexte) {
        StructuredMessageCreateParams<Reponse> requete = MessageCreateParams.builder()
                .model(modele)
                .maxTokens(16000L)
                .system(CONSIGNES)
                .addUserMessage(message(contexte))
                // Refus à tort d'un filtre de sécurité : l'API réessaie sur un autre modèle.
                .fallbacksDefault()
                .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
                .outputConfig(Reponse.class, BetaOutputConfig.Effort.MEDIUM)
                .build();
        long entree = 0;
        long sortie = 0;
        RuntimeException derniere = null;
        for (int essai = 1; essai <= ESSAIS; essai++) {
            StructuredMessage<Reponse> reponse;
            try {
                reponse = client.beta().messages().create(requete);
            } catch (AnthropicException e) {
                throw new Indisponible("Appel à l'API Anthropic en échec", e);
            }
            entree += reponse.usage().inputTokens();
            sortie += reponse.usage().outputTokens();
            try {
                Lot lot = new Lot(lire(reponse), reponse.rawMessage().model().asString(), entree, sortie);
                LOG.info("Suggestions IA : modèle {}, {} jetons en entrée, {} en sortie", lot.modele(), entree, sortie);
                return lot;
            } catch (AnthropicInvalidDataException e) {
                // Son message recopie la réponse, qui peut citer les notes : ne pas le journaliser.
                derniere = new IllegalArgumentException("JSON illisible");
            } catch (IllegalArgumentException e) {
                derniere = e;
            }
            LOG.warn("Réponse IA invalide (essai {}/{}) : {}", essai, ESSAIS, derniere.getMessage());
        }
        LOG.warn("Suggestions IA en échec : {} jetons en entrée, {} en sortie", entree, sortie);
        throw new Indisponible("Réponse invalide après " + ESSAIS + " essais", derniere);
    }

    /** Valide la réponse côté Java : fin normale, lot complet, idées cohérentes. */
    private static List<Idee> lire(StructuredMessage<Reponse> reponse) {
        BetaStopReason fin = reponse.stopReason().orElse(null);
        if (!BetaStopReason.END_TURN.equals(fin)) {
            throw new IllegalArgumentException("fin inattendue : " + fin);
        }
        List<IdeeProposee> idees = reponse.content().stream()
                .flatMap(bloc -> bloc.text().stream())
                .reduce((avant, dernier) -> dernier) // le JSON est dans le dernier bloc de texte
                .map(texte -> texte.text().idees())
                .orElse(List.of());
        if (idees.size() < TAILLE_LOT) {
            throw new IllegalArgumentException(idees.size() + " idée(s) au lieu de " + TAILLE_LOT);
        }
        return idees.stream()
                .limit(TAILLE_LOT)
                .map(i -> new Idee(i.titre(), BigDecimal.valueOf(i.prixMin()), BigDecimal.valueOf(i.prixMax()),
                        i.justification(), i.categorie()))
                .toList();
    }

    static String message(Contexte c) {
        String occasion = switch (c.occasion()) {
            case ANNIVERSAIRE -> "anniversaire";
            case NOEL -> "Noël";
            case SAINT_VALENTIN -> "Saint-Valentin";
            case PERSONNALISEE -> "autre occasion";
        };
        return """
                Occasion : %s
                Tranche d'âge de la personne : %s
                Budget : %s
                <notes>
                %s
                </notes>
                <deja_vus>
                %s
                </deja_vus>
                <ecartes>
                %s
                </ecartes>
                """.formatted(
                occasion,
                c.trancheAge() == null ? "non précisée" : c.trancheAge(),
                c.budget() == null ? "non précisé" : c.budget().stripTrailingZeros().toPlainString() + " €",
                c.notes().isBlank() ? "(aucune)" : c.notes(),
                liste(c.dejaVus()),
                liste(c.ecartes()));
    }

    private static String liste(List<String> libelles) {
        return libelles.isEmpty() ? "(aucun)" : "- " + String.join("\n- ", libelles);
    }
}
