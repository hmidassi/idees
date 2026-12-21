package fr.idees.cadeaux.ping;

import fr.idees.cadeaux.AppProperties;
import java.time.OffsetDateTime;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * Job factice de T1 : prouve la chaîne complète cron → conteneur → PostgreSQL → SMTP.
 *
 * <p>Il lit l'heure et la version du schéma en base (donc la base répond et Flyway est passé),
 * puis envoie un mail « ping ». Il sera remplacé par le job récap (T5).
 */
@Service
class PingService {

    static final String SUJET = "[suivi-cadeaux] ping";

    private final JdbcTemplate jdbc;
    private final JavaMailSender mailSender;
    private final AppProperties props;

    PingService(JdbcTemplate jdbc, JavaMailSender mailSender, AppProperties props) {
        this.jdbc = jdbc;
        this.mailSender = mailSender;
        this.props = props;
    }

    /** Envoie le mail ping ; une erreur SMTP remonte en {@link org.springframework.mail.MailException}. */
    String envoyer() {
        OffsetDateTime heureBase = jdbc.queryForObject("select now()", OffsetDateTime.class);
        String schema = jdbc.queryForObject(
                "select version from flyway_schema_history where success"
                        + " order by installed_rank desc limit 1",
                String.class);

        String corps = """
                Le déclencheur planifié a bien appelé l'application.

                Heure de la base : %s
                Version du schéma : %s

                Ce mail factice sera remplacé par le récapitulatif des cadeaux.
                """.formatted(heureBase, schema);

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(props.mail().from());
        message.setTo(props.mail().to());
        message.setSubject(SUJET);
        message.setText(corps);
        mailSender.send(message);
        return schema;
    }
}
