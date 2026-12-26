package fr.idees.cadeaux.ia;

import fr.idees.cadeaux.domaine.SuggestionPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Choix de l'adaptateur par la seule configuration (D18). */
@Configuration
class IaConfig {

    private static final Logger LOG = LoggerFactory.getLogger(IaConfig.class);

    @Bean
    SuggestionPort suggestionPort(IaProperties proprietes) {
        if (proprietes.cle().isEmpty()) {
            LOG.warn("Suggestions IA : adaptateur factice (ANTHROPIC_API_KEY absente), idées d'exemple sans réseau");
            return new SuggestionsFactices();
        }
        LOG.info("Suggestions IA : adaptateur Anthropic, modèle {}", proprietes.modele());
        return new SuggestionsAnthropic(proprietes);
    }
}
