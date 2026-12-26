package fr.idees.cadeaux.domaine;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Ressource absente <strong>ou appartenant à un autre utilisateur</strong> : les deux cas
 * répondent 404, pour ne pas confirmer qu'une ressource d'autrui existe (M2).
 */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class Introuvable extends RuntimeException {

    public Introuvable() {
        super(null, null, false, false);
    }
}
