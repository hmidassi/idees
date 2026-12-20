package fr.idees.cadeaux.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.function.Supplier;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.csrf.CsrfTokenRequestHandler;
import org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler;
import org.springframework.util.StringUtils;

/**
 * Protection CSRF par cookie pour Angular (D11) : Angular lit le cookie {@code XSRF-TOKEN} tel
 * quel et le renvoie dans l'en-tête {@code X-XSRF-TOKEN}, alors que les formulaires rendus par
 * Spring Security (page de confirmation du lien magique) utilisent la forme masquée.
 * Schéma recommandé par la documentation de Spring Security pour les applications monopages.
 */
final class SpaCsrfTokenRequestHandler implements CsrfTokenRequestHandler {

    private final CsrfTokenRequestHandler masque = new XorCsrfTokenRequestAttributeHandler();
    private final CsrfTokenRequestHandler brut = new CsrfTokenRequestAttributeHandler();

    @Override
    public void handle(
            HttpServletRequest requete, HttpServletResponse reponse, Supplier<CsrfToken> jeton) {
        masque.handle(requete, reponse, jeton);
    }

    @Override
    public String resolveCsrfTokenValue(HttpServletRequest requete, CsrfToken jeton) {
        String entete = requete.getHeader(jeton.getHeaderName());
        return StringUtils.hasText(entete)
                ? brut.resolveCsrfTokenValue(requete, jeton)
                : masque.resolveCsrfTokenValue(requete, jeton);
    }
}
