package fr.idees.cadeaux.ia;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Réglages des suggestions IA. Une clé vide active l'adaptateur factice (D18). */
@ConfigurationProperties("app.ia")
public record IaProperties(String cle, String modele, String url, int limiteParJour) {

    public IaProperties {
        cle = cle == null ? "" : cle.strip();
        if (!cle.isEmpty() && (modele == null || modele.isBlank())) {
            throw new IllegalStateException("IA_MODELE est obligatoire quand ANTHROPIC_API_KEY est définie");
        }
        if (limiteParJour < 0) {
            throw new IllegalStateException("IA_LIMITE_PAR_JOUR ne peut pas être négatif");
        }
    }

    /** Sans la clé : ce texte peut finir dans un journal. */
    @Override
    public String toString() {
        return "IaProperties[modele=" + modele + ", url=" + url + ", limiteParJour=" + limiteParJour + "]";
    }
}
