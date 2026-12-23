package fr.idees.cadeaux.auth;

import fr.idees.cadeaux.AppProperties;
import fr.idees.cadeaux.identite.Emails;
import fr.idees.cadeaux.identite.Utilisateur;
import fr.idees.cadeaux.identite.UtilisateurRepository;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.authentication.ott.GenerateOneTimeTokenRequest;
import org.springframework.security.authentication.ott.OneTimeToken;
import org.springframework.security.authentication.ott.OneTimeTokenService;
import org.springframework.stereotype.Service;

/**
 * Demande de lien magique (M3).
 *
 * <ul>
 *   <li>Email inconnu, inactif ou mal formé : <strong>aucun jeton n'est stocké</strong> et aucun
 *       mail n'est envoyé ; l'appelant ne peut pas le distinguer d'un email connu.
 *   <li>Le jeton vaut 15 minutes, fixées explicitement (la durée par défaut de Spring Security
 *       n'est pas un contrat).
 *   <li>L'URL du lien vient de la configuration, jamais de la requête.
 *   <li>Le mail part avant la réponse HTTP : en serverless, le CPU peut être coupé après elle.
 * </ul>
 */
@Service
public class LienMagiqueService {

    /** Durée de validité d'un lien magique. */
    public static final Duration DUREE_JETON = Duration.ofMinutes(15);

    /** Chemin de la page de confirmation, qui envoie le jeton par POST. */
    static final String CHEMIN_CONFIRMATION = "/login/ott";

    static final String SUJET = "Ton lien de connexion à Suivi cadeaux";

    private static final Logger LOG = LoggerFactory.getLogger(LienMagiqueService.class);

    private final UtilisateurRepository utilisateurs;
    private final OneTimeTokenService jetons;
    private final JavaMailSender mailSender;
    private final AppProperties props;

    LienMagiqueService(
            UtilisateurRepository utilisateurs,
            OneTimeTokenService jetons,
            JavaMailSender mailSender,
            AppProperties props) {
        this.utilisateurs = utilisateurs;
        this.jetons = jetons;
        this.mailSender = mailSender;
        this.props = props;
    }

    /** Traite la demande ; ne révèle jamais, par sa valeur de retour, si le compte existe. */
    public void demander(String saisie) {
        String email = Emails.normaliser(saisie);
        if (email == null) {
            return;
        }
        Optional<Utilisateur> compte = utilisateurs.trouverActifParEmail(email);
        if (compte.isEmpty()) {
            return;
        }
        Utilisateur u = compte.get();
        OneTimeToken jeton =
                jetons.generate(new GenerateOneTimeTokenRequest(String.valueOf(u.id()), DUREE_JETON));
        try {
            mailSender.send(message(u, jeton));
        } catch (MailException e) {
            // Le compteur de liens non envoyés (revue CEO D4) viendra avec la tâche C-T3.
            LOG.error("Échec d'envoi du lien magique (utilisateur {}) : {}", u.id(), e.getMessage());
        }
    }

    String lien(OneTimeToken jeton) {
        return props.publicUrl() + CHEMIN_CONFIRMATION + "?token="
                + URLEncoder.encode(jeton.getTokenValue(), StandardCharsets.UTF_8);
    }

    private SimpleMailMessage message(Utilisateur u, OneTimeToken jeton) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(props.mail().from());
        message.setTo(u.email());
        message.setSubject(SUJET);
        message.setText("""
                Bonjour %s,

                Voici ton lien pour te connecter à Suivi cadeaux :

                %s

                Il est valable %d minutes et ne sert qu'une fois. Une page te demandera de
                confirmer la connexion.

                Si tu n'as rien demandé, ignore ce mail : personne ne peut se connecter sans lui.
                """.formatted(u.nomAffiche(), lien(jeton), DUREE_JETON.toMinutes()));
        return message;
    }
}
