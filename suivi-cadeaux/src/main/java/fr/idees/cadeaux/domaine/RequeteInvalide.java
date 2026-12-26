package fr.idees.cadeaux.domaine;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Saisie refusée (400), avec un message lisible par l'utilisateur. */
public class RequeteInvalide extends ResponseStatusException {

    public RequeteInvalide(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}
