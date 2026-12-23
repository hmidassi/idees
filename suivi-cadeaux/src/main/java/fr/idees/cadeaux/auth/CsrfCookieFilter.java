package fr.idees.cadeaux.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Le jeton CSRF est chargé paresseusement : sans ce filtre, le cookie {@code XSRF-TOKEN} ne
 * serait posé qu'après la première lecture du jeton, et Angular n'aurait rien à renvoyer.
 */
final class CsrfCookieFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(
            HttpServletRequest requete, HttpServletResponse reponse, FilterChain chaine)
            throws ServletException, IOException {
        CsrfToken jeton = (CsrfToken) requete.getAttribute(CsrfToken.class.getName());
        if (jeton != null) {
            jeton.getToken(); // force l'écriture du cookie
        }
        chaine.doFilter(requete, reponse);
    }
}
