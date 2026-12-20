package fr.idees.cadeaux.auth;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Formulaire public de demande de lien magique. Réponse identique que le compte existe ou non
 * (202), pour ne pas servir à deviner qui a un compte.
 */
@RestController
class LienMagiqueController {

    static final String CHEMIN = "/api/auth/lien-magique";

    static final String MESSAGE = "Si ce compte existe, un lien de connexion vient d'être envoyé.";

    private final LienMagiqueService service;

    LienMagiqueController(LienMagiqueService service) {
        this.service = service;
    }

    record Demande(String email) {}

    @PostMapping(CHEMIN)
    ResponseEntity<Map<String, String>> demander(@RequestBody Demande demande) {
        service.demander(demande.email());
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of("message", MESSAGE));
    }
}
