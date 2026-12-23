package fr.idees.cadeaux.identite;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Compte opérateur désigné par la configuration (M4) : {@code OPERATEUR_EMAIL}, et
 * {@code OPERATEUR_NOM} pour le nom affiché si le compte doit être créé.
 *
 * <p>Obligatoire : sans opérateur, personne ne peut se connecter sur une base neuve.
 */
@ConfigurationProperties("app.operateur")
public record OperateurProperties(String email, String nom) {

    public OperateurProperties {
        String normalise = Emails.normaliser(email);
        if (normalise == null) {
            throw new IllegalStateException("OPERATEUR_EMAIL est obligatoire et doit être une adresse email");
        }
        email = normalise;
        nom = (nom == null || nom.isBlank()) ? email.substring(0, email.indexOf('@')) : nom.strip();
    }
}
