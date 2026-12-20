package fr.idees.cadeaux.auth;

import fr.idees.cadeaux.identite.UtilisateurRepository;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;

/** Après un lien magique valide : note la connexion (M1) puis renvoie vers l'application. */
final class ConnexionReussie extends SimpleUrlAuthenticationSuccessHandler {

    private final UtilisateurRepository utilisateurs;
    private final Clock horloge;

    ConnexionReussie(UtilisateurRepository utilisateurs, Clock horloge, String destination) {
        super(destination);
        this.utilisateurs = utilisateurs;
        this.horloge = horloge;
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest requete, HttpServletResponse reponse, Authentication authentification)
            throws IOException, ServletException {
        utilisateurs.marquerConnexion(Long.parseLong(authentification.getName()), horloge.instant());
        super.onAuthenticationSuccess(requete, reponse, authentification);
    }
}
