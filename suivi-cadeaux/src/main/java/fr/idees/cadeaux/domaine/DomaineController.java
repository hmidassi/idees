package fr.idees.cadeaux.domaine;

import static fr.idees.cadeaux.domaine.Saisies.utilisateur;

import java.security.Principal;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * API REST du domaine. Chaque route lit l'utilisateur de la session et le passe au service,
 * qui filtre toute lecture et écriture par lui ; une ressource d'autrui répond 404 (M2).
 * Toute nouvelle route doit être ajoutée au test d'étanchéité ({@code EtancheiteTest}).
 */
@RestController
@RequestMapping("/api")
class DomaineController {

    private final Personnes personnes;
    private final Occasions occasions;
    private final Cibles cibles;
    private final Cadeaux cadeaux;
    private final Suggestions suggestions;

    DomaineController(
            Personnes personnes, Occasions occasions, Cibles cibles, Cadeaux cadeaux, Suggestions suggestions) {
        this.personnes = personnes;
        this.occasions = occasions;
        this.cibles = cibles;
        this.cadeaux = cadeaux;
        this.suggestions = suggestions;
    }

    // ---- Personnes

    @GetMapping("/personnes")
    List<Personnes.Personne> listerPersonnes(Principal p) {
        return personnes.lister(utilisateur(p));
    }

    @PostMapping("/personnes")
    @ResponseStatus(HttpStatus.CREATED)
    Personnes.Personne creerPersonne(Principal p, @RequestBody Personnes.Saisie saisie) {
        return personnes.creer(utilisateur(p), saisie);
    }

    @GetMapping("/personnes/{id}")
    Personnes.Personne personne(Principal p, @PathVariable long id) {
        return personnes.trouver(utilisateur(p), id);
    }

    @PutMapping("/personnes/{id}")
    Personnes.Personne modifierPersonne(Principal p, @PathVariable long id, @RequestBody Personnes.Saisie saisie) {
        return personnes.modifier(utilisateur(p), id, saisie);
    }

    /** Nombre de cadeaux qu'effacerait la suppression, pour la confirmation. */
    @GetMapping("/personnes/{id}/suppression")
    Map<String, Long> avantSuppressionPersonne(Principal p, @PathVariable long id) {
        return Map.of("cadeaux", personnes.compterCadeaux(utilisateur(p), id));
    }

    @DeleteMapping("/personnes/{id}")
    Map<String, Long> supprimerPersonne(Principal p, @PathVariable long id) {
        return Map.of("cadeauxSupprimes", personnes.supprimer(utilisateur(p), id));
    }

    @GetMapping("/personnes/{id}/cibles")
    List<Cibles.Resume> ciblesDePersonne(Principal p, @PathVariable long id) {
        long u = utilisateur(p);
        personnes.trouver(u, id);
        return cibles.pourPersonne(u, id);
    }

    // ---- Occasions

    @GetMapping("/occasions")
    List<Occasions.Occasion> listerOccasions(Principal p) {
        return occasions.lister(utilisateur(p));
    }

    @PostMapping("/occasions")
    @ResponseStatus(HttpStatus.CREATED)
    Occasions.Occasion creerOccasion(Principal p, @RequestBody Occasions.Saisie saisie) {
        return occasions.creer(utilisateur(p), saisie);
    }

    @GetMapping("/occasions/{id}")
    Occasions.Occasion occasion(Principal p, @PathVariable long id) {
        return occasions.trouver(utilisateur(p), id);
    }

    @PutMapping("/occasions/{id}")
    Occasions.Occasion modifierOccasion(Principal p, @PathVariable long id, @RequestBody Occasions.Saisie saisie) {
        return occasions.modifier(utilisateur(p), id, saisie);
    }

    @GetMapping("/occasions/{id}/suppression")
    Map<String, Long> avantSuppressionOccasion(Principal p, @PathVariable long id) {
        return Map.of("cadeaux", occasions.compterCadeaux(utilisateur(p), id));
    }

    @DeleteMapping("/occasions/{id}")
    Map<String, Long> supprimerOccasion(Principal p, @PathVariable long id) {
        return Map.of("cadeauxSupprimes", occasions.supprimer(utilisateur(p), id));
    }

    @PostMapping("/occasions/{id}/personnes")
    Occasions.Occasion lier(Principal p, @PathVariable long id, @RequestBody Occasions.SaisieLien saisie) {
        return occasions.lier(utilisateur(p), id, saisie);
    }

    @DeleteMapping("/occasions/{id}/personnes/{personneId}")
    Occasions.Occasion retirer(Principal p, @PathVariable long id, @PathVariable long personneId) {
        return occasions.retirer(utilisateur(p), id, personneId);
    }

    // ---- Cibles

    @GetMapping("/prochaines")
    List<Cibles.Resume> prochaines(Principal p, @RequestParam(defaultValue = "60") int jours) {
        return cibles.prochaines(utilisateur(p), jours);
    }

    @PostMapping("/cibles")
    Cibles.Detail ouvrirCible(Principal p, @RequestBody Cibles.Ouverture saisie) {
        return cibles.ouvrir(utilisateur(p), saisie);
    }

    @GetMapping("/cibles/{id}")
    Cibles.Detail cible(Principal p, @PathVariable long id) {
        return cibles.detail(utilisateur(p), id);
    }

    @PutMapping("/cibles/{id}/budget")
    Cibles.Detail budgetCible(Principal p, @PathVariable long id, @RequestBody Cibles.SaisieBudget saisie) {
        return cibles.modifierBudget(utilisateur(p), id, saisie);
    }

    @PostMapping("/cibles/{id}/cadeaux")
    @ResponseStatus(HttpStatus.CREATED)
    Cadeaux.Cadeau ajouterCadeau(Principal p, @PathVariable long id, @RequestBody Cadeaux.Saisie saisie) {
        long u = utilisateur(p);
        cibles.verifier(u, id);
        return cadeaux.ajouter(u, id, saisie);
    }

    /** Génère un lot d'idées par l'IA : 409 lien inactif, 429 quota du jour, 503 IA indisponible. */
    @PostMapping("/cibles/{id}/suggestions")
    Cibles.Detail suggerer(Principal p, @PathVariable long id) {
        return suggestions.generer(utilisateur(p), id);
    }

    // ---- Cadeaux

    @PutMapping("/cadeaux/{id}")
    Cadeaux.Cadeau modifierCadeau(Principal p, @PathVariable long id, @RequestBody Cadeaux.Saisie saisie) {
        return cadeaux.modifier(utilisateur(p), id, saisie);
    }

    @PostMapping("/cadeaux/{id}/statut")
    Cadeaux.Cadeau statutCadeau(Principal p, @PathVariable long id, @RequestBody Cadeaux.SaisieStatut saisie) {
        return cadeaux.changerStatut(utilisateur(p), id, saisie);
    }

    @DeleteMapping("/cadeaux/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void supprimerCadeau(Principal p, @PathVariable long id) {
        cadeaux.supprimer(utilisateur(p), id);
    }
}
