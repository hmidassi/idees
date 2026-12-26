package fr.idees.cadeaux.domaine;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import com.jayway.jsonpath.JsonPath;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** Appels de l'API au nom d'un utilisateur (nom de principal = son id, comme en production). */
final class Api {

    record Reponse(int statut, String corps) {
        <T> T lire(String chemin) {
            return JsonPath.read(corps, chemin);
        }

        long id(String chemin) {
            return ((Number) lire(chemin)).longValue();
        }
    }

    private final MockMvc mvc;
    private final long utilisateur;

    Api(MockMvc mvc, long utilisateur) {
        this.mvc = mvc;
        this.utilisateur = utilisateur;
    }

    Reponse get(String chemin) {
        return envoyer(HttpMethod.GET, chemin, null);
    }

    Reponse post(String chemin, String json) {
        return envoyer(HttpMethod.POST, chemin, json);
    }

    Reponse put(String chemin, String json) {
        return envoyer(HttpMethod.PUT, chemin, json);
    }

    Reponse delete(String chemin) {
        return envoyer(HttpMethod.DELETE, chemin, null);
    }

    Reponse envoyer(HttpMethod methode, String chemin, String json) {
        MockHttpServletRequestBuilder requete = MockMvcRequestBuilders.request(methode, chemin)
                .with(user(String.valueOf(utilisateur)).roles("UTILISATEUR"))
                .with(csrf());
        if (json != null) {
            requete.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        try {
            MockHttpServletResponse r = mvc.perform(requete).andReturn().getResponse();
            return new Reponse(r.getStatus(), r.getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
