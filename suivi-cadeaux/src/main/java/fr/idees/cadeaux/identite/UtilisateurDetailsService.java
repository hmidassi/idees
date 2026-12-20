package fr.idees.cadeaux.identite;

import java.util.ArrayList;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Charge un compte à partir de l'identifiant que porte le jeton du lien magique.
 *
 * <p>Le nom de principal est l'<strong>id</strong> de l'Utilisateur, pas son email : un
 * changement d'email ne doit pas désynchroniser les sessions (TODOS.md, règle d'email). Un
 * compte inactif est chargé avec {@code disabled}, ce qui fait échouer la connexion même avec
 * un jeton encore valide.
 */
@Service
class UtilisateurDetailsService implements UserDetailsService {

    /** Mot de passe inutilisable : aucune authentification par mot de passe n'existe (M3). */
    private static final String SANS_MOT_DE_PASSE = "{noop}!";

    private final UtilisateurRepository utilisateurs;

    UtilisateurDetailsService(UtilisateurRepository utilisateurs) {
        this.utilisateurs = utilisateurs;
    }

    @Override
    public UserDetails loadUserByUsername(String identifiant) {
        long id;
        try {
            id = Long.parseLong(identifiant);
        } catch (NumberFormatException e) {
            throw new UsernameNotFoundException("Identifiant invalide");
        }
        Utilisateur u = utilisateurs.trouverParId(id)
                .orElseThrow(() -> new UsernameNotFoundException("Compte inconnu"));
        List<GrantedAuthority> droits = new ArrayList<>();
        droits.add(new SimpleGrantedAuthority("ROLE_UTILISATEUR"));
        if (u.operateur()) {
            droits.add(new SimpleGrantedAuthority("ROLE_OPERATEUR"));
        }
        return User.withUsername(String.valueOf(u.id()))
                .password(SANS_MOT_DE_PASSE)
                .authorities(droits)
                .disabled(!u.actif())
                .build();
    }
}
