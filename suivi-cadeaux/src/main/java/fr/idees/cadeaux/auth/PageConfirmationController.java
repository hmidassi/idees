package fr.idees.cadeaux.auth;

import java.nio.charset.StandardCharsets;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;

/**
 * Page de confirmation du lien magique (M3). Le lien du mail ouvre cette page, et c'est le
 * bouton qui envoie le jeton par POST : un simple GET ne connecte jamais, ce qui protège des
 * scanners de liens des messageries, qui ouvrent les liens et consommeraient le jeton.
 *
 * <p>Page en français et sans ressource externe, à la place de celle, en anglais, que fournit
 * Spring Security. Le jeton est échappé avant d'être réécrit dans le HTML.
 */
@RestController
class PageConfirmationController {

    private static final MediaType HTML_UTF8 = new MediaType("text", "html", StandardCharsets.UTF_8);

    @GetMapping(LienMagiqueService.CHEMIN_CONFIRMATION)
    ResponseEntity<String> page(
            @RequestParam(name = "token", required = false) String jeton, CsrfToken csrf) {
        String contenu = StringUtils.hasText(jeton) ? formulaire(jeton, csrf) : lienIncomplet();
        return ResponseEntity.ok()
                .contentType(HTML_UTF8)
                // Le jeton est dans l'URL : ni cache, ni fuite par l'en-tête Referer.
                .cacheControl(CacheControl.noStore())
                .header("Referrer-Policy", "no-referrer")
                .body(habiller(contenu));
    }

    private static String formulaire(String jeton, CsrfToken csrf) {
        return """
                <p>Confirme que tu veux te connecter à Suivi cadeaux.</p>
                <form method="post" action="%s">
                  <input type="hidden" name="token" value="%s">
                  <input type="hidden" name="%s" value="%s">
                  <button type="submit">Me connecter</button>
                </form>
                """.formatted(
                LienMagiqueService.CHEMIN_CONFIRMATION,
                HtmlUtils.htmlEscape(jeton),
                HtmlUtils.htmlEscape(csrf.getParameterName()),
                HtmlUtils.htmlEscape(csrf.getToken()));
    }

    private static String lienIncomplet() {
        return "<p>Ce lien est incomplet. Demande-en un nouveau sur <a href=\"/\">la page d'accueil</a>.</p>";
    }

    private static String habiller(String contenu) {
        return """
                <!doctype html>
                <html lang="fr">
                <head>
                  <meta charset="utf-8">
                  <meta name="viewport" content="width=device-width, initial-scale=1">
                  <meta name="robots" content="noindex">
                  <title>Confirmer la connexion · Suivi cadeaux</title>
                  <style>
                    body { font-family: system-ui, sans-serif; margin: 0; padding: 2rem 1rem; }
                    main { max-width: 28rem; margin: 0 auto; }
                    button { font: inherit; padding: .6rem 1.2rem; }
                  </style>
                </head>
                <body>
                  <main>
                    <h1>Suivi cadeaux</h1>
                %s  </main>
                </body>
                </html>
                """.formatted(contenu);
    }
}
