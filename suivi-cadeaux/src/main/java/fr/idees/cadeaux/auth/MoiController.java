package fr.idees.cadeaux.auth;

import fr.idees.cadeaux.identite.Utilisateur;
import fr.idees.cadeaux.identite.UtilisateurRepository;
import jakarta.servlet.http.HttpSession;
import java.security.Principal;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Permet au front de savoir qui est connecté. */
@RestController
class MoiController {

    private final UtilisateurRepository utilisateurs;

    MoiController(UtilisateurRepository utilisateurs) {
        this.utilisateurs = utilisateurs;
    }

    @GetMapping("/api/moi")
    ResponseEntity<Map<String, Object>> moi(Principal principal, HttpSession session) {
        Utilisateur u = utilisateurs.trouverParId(Long.parseLong(principal.getName())).orElse(null);
        if (u == null || !u.actif()) {
            // Compte supprimé ou désactivé depuis l'ouverture de la session : on la ferme.
            session.invalidate();
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(Map.of(
                "id", u.id(),
                "email", u.email(),
                "nomAffiche", u.nomAffiche(),
                "operateur", u.operateur()));
    }
}
