package fr.idees.cadeaux.identite;

import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Rapproche le compte opérateur de {@code OPERATEUR_EMAIL} à chaque démarrage (M4, revue D5),
 * dans une seule transaction :
 *
 * <ul>
 *   <li>un Utilisateur a cet email : il devient opérateur, tous les autres perdent l'indicateur ;
 *   <li>aucun Utilisateur n'a cet email et aucun opérateur n'existe (base neuve, ou comptes
 *       créés à la main sans opérateur) : l'opérateur est créé avec son Identité {@code EMAIL} ;
 *   <li>aucun Utilisateur n'a cet email alors qu'un opérateur existe : démarrage refusé. Une
 *       faute de frappe dans la variable ne doit pas créer un second compte en silence.
 * </ul>
 *
 * Le propriétaire se connecte ensuite par lien magique : aucune commande SQL n'est nécessaire.
 */
@Component
public class OperateurAuDemarrage implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(OperateurAuDemarrage.class);

    private final JdbcClient jdbc;
    private final OperateurProperties operateur;

    OperateurAuDemarrage(JdbcClient jdbc, OperateurProperties operateur) {
        this.jdbc = jdbc;
        this.operateur = operateur;
    }

    @Override
    public void run(ApplicationArguments args) {
        rapprocher(operateur.email(), operateur.nom());
    }

    /** Applique la règle ci-dessus ; renvoie l'id de l'opérateur. */
    @Transactional
    public long rapprocher(String email, String nom) {
        Optional<Long> existant = jdbc.sql("select id from utilisateur where email = :email")
                .param("email", email)
                .query(Long.class)
                .optional();
        if (existant.isPresent()) {
            long id = existant.get();
            jdbc.sql("update utilisateur set operateur = false where operateur and id <> :id")
                    .param("id", id)
                    .update();
            jdbc.sql("update utilisateur set operateur = true where id = :id and not operateur")
                    .param("id", id)
                    .update();
            LOG.info("Opérateur : utilisateur {} ({})", id, email);
            return id;
        }
        Optional<String> autreOperateur = jdbc.sql("select email from utilisateur where operateur")
                .query(String.class)
                .optional();
        if (autreOperateur.isPresent()) {
            throw new IllegalStateException("OPERATEUR_EMAIL (" + email + ") ne correspond à aucun compte,"
                    + " alors que l'opérateur actuel est " + autreOperateur.get()
                    + ". Corriger la variable, ou créer d'abord ce compte.");
        }
        long id = jdbc.sql("insert into utilisateur (email, nom_affiche, operateur)"
                        + " values (:email, :nom, true) returning id")
                .param("email", email)
                .param("nom", nom)
                .query(Long.class)
                .single();
        jdbc.sql("insert into identite (utilisateur_id, fournisseur, sujet) values (:id, :fournisseur, :email)")
                .param("id", id)
                .param("fournisseur", UtilisateurRepository.FOURNISSEUR_EMAIL)
                .param("email", email)
                .update();
        LOG.info("Opérateur créé : utilisateur {} ({})", id, email);
        return id;
    }
}
