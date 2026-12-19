package fr.idees.cadeaux;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration propre à l'application, lue depuis des variables d'environnement standard
 * (voir application.yml). Aucune variable n'est spécifique à un hébergeur.
 *
 * <p>Le démarrage échoue si une valeur obligatoire manque : mieux vaut un conteneur qui ne
 * démarre pas qu'un job qui tourne sans jeton ou sans destinataire.
 */
@ConfigurationProperties("app")
public record AppProperties(String jobToken, Mail mail) {

    /** Longueur minimale du jeton interne, pour écarter les valeurs de test triviales. */
    static final int LONGUEUR_MIN_JETON = 32;

    public AppProperties {
        if (jobToken == null || jobToken.isBlank()) {
            throw new IllegalStateException("JOB_TOKEN est obligatoire");
        }
        if (jobToken.length() < LONGUEUR_MIN_JETON) {
            throw new IllegalStateException(
                    "JOB_TOKEN doit faire au moins " + LONGUEUR_MIN_JETON + " caractères");
        }
        if (mail == null || estVide(mail.from()) || estVide(mail.to())) {
            throw new IllegalStateException("MAIL_FROM et MAIL_TO sont obligatoires");
        }
    }

    public record Mail(String from, String to) {}

    private static boolean estVide(String valeur) {
        return valeur == null || valeur.isBlank();
    }
}
