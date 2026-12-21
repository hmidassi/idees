package fr.idees.cadeaux.ping;

import fr.idees.cadeaux.AppProperties;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.MailException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * Point d'entrée appelé par n'importe quel cron externe (trigger Scaleway, Cloud Scheduler,
 * crontab + curl…). Toute la logique reste dans l'application, jamais dans le planificateur.
 *
 * <p>Réponses : 401 jeton absent ou faux ; 200 mail accepté par le SMTP ; 502 SMTP en échec.
 * Le traitement est synchrone : en serverless, le CPU peut être coupé après la réponse HTTP.
 */
@RestController
class JobController {

    static final String EN_TETE_JETON = "X-Job-Token";

    private static final Logger LOG = LoggerFactory.getLogger(JobController.class);

    private final JetonInterne jeton;
    private final PingService ping;

    JobController(AppProperties props, PingService ping) {
        this.jeton = new JetonInterne(props.jobToken());
        this.ping = ping;
    }

    @PostMapping("/internal/jobs/weekly-digest")
    ResponseEntity<Map<String, String>> declencher(
            @RequestHeader(name = EN_TETE_JETON, required = false) String jetonRecu) {
        if (!jeton.accepte(jetonRecu)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        try {
            String schema = ping.envoyer();
            LOG.info("Mail ping envoyé (schéma {})", schema);
            return ResponseEntity.ok(Map.of("statut", "ENVOYÉ", "schema", schema));
        } catch (MailException e) {
            LOG.error("Échec SMTP du mail ping", e);
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("statut", "ÉCHEC"));
        }
    }
}
