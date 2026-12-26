package fr.idees.cadeaux.domaine;

import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Compteurs à limite, en base et atomiques (table {@code compteur}, D1 de l'amendement). */
@Component
class Compteurs {

    private final JdbcClient jdbc;

    Compteurs(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Ajoute 1 si la limite n'est pas atteinte ; une seule requête, donc sûr en concurrence. */
    boolean incrementer(String cle, String fenetre, int limite) {
        if (limite <= 0) {
            return false;
        }
        return jdbc.sql("insert into compteur (cle, fenetre, valeur) values (:c, :f, 1)"
                        + " on conflict (cle, fenetre) do update set valeur = compteur.valeur + 1"
                        + " where compteur.valeur < :limite returning valeur")
                .params(Map.of("c", cle, "f", fenetre, "limite", limite))
                .query(Integer.class)
                .optional()
                .isPresent();
    }

    int valeur(String cle, String fenetre) {
        return jdbc.sql("select valeur from compteur where cle = :c and fenetre = :f")
                .params(Map.of("c", cle, "f", fenetre))
                .query(Integer.class)
                .optional()
                .orElse(0);
    }
}
