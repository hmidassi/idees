package fr.idees.cadeaux.auth;

import fr.idees.cadeaux.identite.UtilisateurRepository;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.ott.JdbcOneTimeTokenService;
import org.springframework.security.authentication.ott.OneTimeTokenAuthenticationProvider;
import org.springframework.security.authentication.ott.OneTimeTokenService;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.authentication.AccountStatusUserDetailsChecker;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;

/**
 * Sécurité web : connexion par lien magique (M3), sessions en base (D11), CSRF par cookie.
 *
 * <p>Règle : tout ce qui est sous {@code /api/} exige une session, sauf deux routes publiques
 * explicites. Le reste (fichiers statiques d'Angular, sondes de santé, page de confirmation du
 * lien magique) est public ; {@code /internal/**} est protégé par son propre jeton.
 */
@Configuration
@EnableWebSecurity
class SecurityConfig {

    @Bean
    Clock horloge() {
        return Clock.systemUTC();
    }

    /**
     * Jetons du lien magique en base ({@code one_time_tokens}, migration V3) : le service de
     * Spring Security, pas une implémentation maison (revue d'ingénierie, C1). Sa consommation
     * ne réussit que si son {@code DELETE} a supprimé la ligne (vérifié dans le bytecode de
     * 7.2.1 et par le test de concurrence {@code deux_POST_simultanes_…}, qui est la preuve à
     * rejouer à chaque montée de version).
     */
    @Bean
    OneTimeTokenService oneTimeTokenService(JdbcTemplate jdbc, Clock horloge) {
        JdbcOneTimeTokenService service = new JdbcOneTimeTokenService(jdbc);
        service.setClock(horloge);
        return service;
    }

    /** Refuse un compte désactivé même si son jeton est encore valide (M4). */
    @Bean
    AuthenticationProvider fournisseurLienMagique(
            OneTimeTokenService jetons, UserDetailsService comptes) {
        OneTimeTokenAuthenticationProvider fournisseur =
                new OneTimeTokenAuthenticationProvider(jetons, comptes);
        fournisseur.setUserDetailsChecker(new AccountStatusUserDetailsChecker());
        return fournisseur;
    }

    @Bean
    SecurityFilterChain filtres(
            HttpSecurity http,
            OneTimeTokenService jetons,
            AuthenticationProvider fournisseur,
            AuthenticationSuccessHandler succes,
            AuthenticationFailureHandler echec)
            throws Exception {
        http.authorizeHttpRequests(acces -> acces
                        .requestMatchers("/api/info", LienMagiqueController.CHEMIN)
                        .permitAll()
                        .requestMatchers("/api/**")
                        .authenticated()
                        .anyRequest()
                        .permitAll())
                .csrf(csrf -> csrf.csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                        .csrfTokenRequestHandler(new SpaCsrfTokenRequestHandler())
                        // Le cron n'a ni cookie ni session : il s'authentifie par jeton (C6).
                        .ignoringRequestMatchers("/internal/**"))
                .addFilterAfter(new CsrfCookieFilter(), BasicAuthenticationFilter.class)
                .oneTimeTokenLogin(ott -> ott.tokenService(jetons)
                        .authenticationProvider(fournisseur)
                        // Le point de génération fourni par Spring accepte n'importe quel nom
                        // et stocke un jeton pour lui : on le neutralise (résolveur toujours
                        // vide, le filtre passe la main). La génération passe par
                        // LienMagiqueService, qui ne stocke rien pour un email inconnu.
                        .generateRequestResolver(requete -> null)
                        .tokenGenerationSuccessHandler((requete, reponse, jeton) -> {})
                        // GET /login/ott : page de confirmation française
                        // (PageConfirmationController) ; seul le POST connecte.
                        .showDefaultSubmitPage(false)
                        .loginProcessingUrl(LienMagiqueService.CHEMIN_CONFIRMATION)
                        .authenticationSuccessHandler(succes)
                        .authenticationFailureHandler(echec))
                // Pas de « requête sauvegardée » : un appel anonyme à l'API créerait sinon une
                // session en base (30 jours glissants) à chaque essai. Après connexion, on
                // revient toujours à la racine.
                .requestCache(cache -> cache.disable())
                .logout(sortie -> sortie.logoutUrl("/api/auth/deconnexion")
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler()))
                .exceptionHandling(e -> e.authenticationEntryPoint(
                        new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)));
        return http.build();
    }

    @Bean
    AuthenticationSuccessHandler succesDeConnexion(UtilisateurRepository utilisateurs, Clock horloge) {
        return new ConnexionReussie(utilisateurs, horloge, "/");
    }

    @Bean
    AuthenticationFailureHandler echecDeConnexion() {
        return (requete, reponse, erreur) -> reponse.sendRedirect("/?lien=invalide");
    }
}
