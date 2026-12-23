package fr.idees.cadeaux;

import java.net.URI;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration propre à l'application, lue depuis des variables d'environnement standard
 * (voir application.yml). Aucune variable n'est spécifique à un hébergeur.
 *
 * <p>Le démarrage échoue si une valeur obligatoire manque : mieux vaut un conteneur qui ne
 * démarre pas qu'un job qui tourne sans jeton ou sans destinataire.
 *
 * <p>{@code publicUrl} est l'URL publique de l'application (M3). Les liens magiques sont
 * construits à partir d'elle et jamais à partir de la requête : sinon un en-tête {@code Host}
 * forgé ferait arriver à la victime un lien vers le site de l'attaquant.
 */
@ConfigurationProperties("app")
public record AppProperties(String jobToken, String publicUrl, Mail mail) {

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
        publicUrl = normaliserUrlPublique(publicUrl);
        if (mail == null || estVide(mail.from()) || estVide(mail.to())) {
            throw new IllegalStateException("MAIL_FROM et MAIL_TO sont obligatoires");
        }
    }

    public record Mail(String from, String to) {}

    /** Valide l'URL publique et retire les barres finales, pour concaténer sans doublon. */
    private static String normaliserUrlPublique(String valeur) {
        if (estVide(valeur)) {
            throw new IllegalStateException("APP_PUBLIC_URL est obligatoire");
        }
        URI uri;
        try {
            uri = URI.create(valeur.strip());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("APP_PUBLIC_URL n'est pas une URL valide", e);
        }
        boolean schemeOk = "https".equals(uri.getScheme()) || "http".equals(uri.getScheme());
        if (!schemeOk || uri.getHost() == null) {
            throw new IllegalStateException(
                    "APP_PUBLIC_URL doit être une URL absolue http(s), ex. https://cadeaux.exemple.fr");
        }
        if (uri.getRawQuery() != null || uri.getRawFragment() != null) {
            throw new IllegalStateException("APP_PUBLIC_URL ne doit contenir ni requête ni fragment");
        }
        return valeur.strip().replaceAll("/+$", "");
    }

    private static boolean estVide(String valeur) {
        return valeur == null || valeur.isBlank();
    }
}
