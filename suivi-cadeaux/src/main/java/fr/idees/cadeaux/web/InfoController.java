package fr.idees.cadeaux.web;

import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Point d'API minimal utilisé par le front pour vérifier qu'il parle au bon conteneur. */
@RestController
class InfoController {

    private final String version;

    InfoController(ObjectProvider<BuildProperties> build) {
        BuildProperties props = build.getIfAvailable();
        this.version = props != null ? props.getVersion() : "dev";
    }

    @GetMapping("/api/info")
    Map<String, String> info() {
        return Map.of("application", "suivi-cadeaux", "version", version);
    }
}
