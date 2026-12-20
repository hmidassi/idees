package fr.idees.cadeaux.identite;

import java.time.Instant;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Accès aux Utilisateurs et à leurs Identités. */
@Repository
public class UtilisateurRepository {

    /** Fournisseur de l'identité par lien magique (M1). */
    public static final String FOURNISSEUR_EMAIL = "EMAIL";

    private static final String COLONNES = "u.id, u.email, u.nom_affiche, u.actif, u.operateur";

    private final JdbcClient jdbc;

    UtilisateurRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Utilisateur actif dont l'Identité EMAIL porte cette adresse (déjà normalisée). */
    public Optional<Utilisateur> trouverActifParEmail(String emailNormalise) {
        return jdbc.sql("select " + COLONNES + " from utilisateur u"
                        + " join identite i on i.utilisateur_id = u.id"
                        + " where i.fournisseur = :fournisseur and i.sujet = :email and u.actif")
                .param("fournisseur", FOURNISSEUR_EMAIL)
                .param("email", emailNormalise)
                .query(UtilisateurRepository::lire)
                .optional();
    }

    public Optional<Utilisateur> trouverParId(long id) {
        return jdbc.sql("select " + COLONNES + " from utilisateur u where u.id = :id")
                .param("id", id)
                .query(UtilisateurRepository::lire)
                .optional();
    }

    public void marquerConnexion(long id, Instant quand) {
        jdbc.sql("update utilisateur set derniere_connexion = :quand where id = :id")
                .param("quand", java.sql.Timestamp.from(quand))
                .param("id", id)
                .update();
    }

    private static Utilisateur lire(java.sql.ResultSet rs, int ligne) throws java.sql.SQLException {
        return new Utilisateur(
                rs.getLong("id"),
                rs.getString("email"),
                rs.getString("nom_affiche"),
                rs.getBoolean("actif"),
                rs.getBoolean("operateur"));
    }
}
