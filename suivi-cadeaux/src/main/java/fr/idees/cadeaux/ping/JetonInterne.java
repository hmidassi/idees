package fr.idees.cadeaux.ping;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Vérifie le jeton secret envoyé par le déclencheur cron.
 *
 * <p>Les deux valeurs sont hachées avant comparaison à temps constant, pour ne divulguer ni le
 * contenu ni la longueur du jeton attendu.
 */
final class JetonInterne {

    private final byte[] empreinteAttendue;

    JetonInterne(String jetonAttendu) {
        this.empreinteAttendue = sha256(jetonAttendu);
    }

    boolean accepte(String jetonRecu) {
        if (jetonRecu == null || jetonRecu.isEmpty()) {
            return false;
        }
        return MessageDigest.isEqual(empreinteAttendue, sha256(jetonRecu));
    }

    private static byte[] sha256(String valeur) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(valeur.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponible", e);
        }
    }
}
