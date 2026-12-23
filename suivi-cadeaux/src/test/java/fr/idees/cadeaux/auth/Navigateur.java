package fr.idees.cadeaux.auth;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Client HTTP de test avec son propre pot de cookies. Il garde aussi les en-têtes Set-Cookie
 * bruts pour vérifier les attributs (Max-Age, Secure…), et envoie les cookies même sans HTTPS
 * (le CookieManager du JDK refuserait d'envoyer un cookie Secure vers http://localhost).
 */
final class Navigateur {

    private static final Pattern CHAMP_CSRF =
            Pattern.compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"|value=\"([^\"]+)\"[^>]*name=\"_csrf\"");

    private final HttpClient http =
            HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();
    private final String base;
    private final Map<String, String> cookies = new LinkedHashMap<>();
    final List<String> setCookies = new ArrayList<>();

    Navigateur(int port) {
        this.base = "http://localhost:" + port;
    }

    record Reponse(int statut, String corps, String emplacement) {}

    Reponse get(String chemin) {
        return envoyer(requete(chemin).GET().build());
    }

    /** POST JSON avec l'en-tête CSRF d'Angular (valeur brute du cookie XSRF-TOKEN). */
    Reponse postJson(String chemin, String json, boolean avecCsrf) {
        HttpRequest.Builder b = requete(chemin)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json));
        if (avecCsrf && cookies.containsKey("XSRF-TOKEN")) {
            b.header("X-XSRF-TOKEN", cookies.get("XSRF-TOKEN"));
        }
        return envoyer(b.build());
    }

    Reponse postFormulaire(String chemin, Map<String, String> champs) {
        StringBuilder corps = new StringBuilder();
        champs.forEach((k, v) -> {
            if (corps.length() > 0) {
                corps.append('&');
            }
            corps.append(URLEncoder.encode(k, StandardCharsets.UTF_8))
                    .append('=')
                    .append(URLEncoder.encode(v, StandardCharsets.UTF_8));
        });
        return envoyer(requete(chemin)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(corps.toString()))
                .build());
    }

    /** Affiche la page de confirmation et renvoie le champ _csrf masqué du formulaire. */
    String csrfDuFormulaire(Reponse page) {
        Matcher m = CHAMP_CSRF.matcher(page.corps());
        if (!m.find()) {
            throw new IllegalStateException("Pas de champ _csrf dans la page : " + page.corps());
        }
        return m.group(1) != null ? m.group(1) : m.group(2);
    }

    boolean aCookie(String nom) {
        return cookies.containsKey(nom);
    }

    private HttpRequest.Builder requete(String chemin) {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base + chemin));
        if (!cookies.isEmpty()) {
            StringBuilder entete = new StringBuilder();
            cookies.forEach((k, v) -> entete.append(entete.length() == 0 ? "" : "; ").append(k).append('=').append(v));
            b.header("Cookie", entete.toString());
        }
        return b;
    }

    private Reponse envoyer(HttpRequest requete) {
        try {
            HttpResponse<String> r = http.send(requete, HttpResponse.BodyHandlers.ofString());
            for (String cookie : r.headers().allValues("Set-Cookie")) {
                setCookies.add(cookie);
                String nomValeur = cookie.split(";", 2)[0];
                int egal = nomValeur.indexOf('=');
                String nom = nomValeur.substring(0, egal);
                String valeur = nomValeur.substring(egal + 1);
                boolean supprime = cookie.toLowerCase().contains("max-age=0") || valeur.isEmpty();
                if (supprime) {
                    cookies.remove(nom);
                } else {
                    cookies.put(nom, valeur);
                }
            }
            return new Reponse(r.statusCode(), r.body(), r.headers().firstValue("Location").orElse(null));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
