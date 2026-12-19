package fr.idees.cadeaux;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * PostgreSQL des tests : Testcontainers par défaut ; si TEST_DB_URL est défini (machine sans
 * Docker), la base indiquée est utilisée à la place, avec TEST_DB_USER et TEST_DB_PASSWORD.
 */
public final class BaseDeTest {

    private static PostgreSQLContainer conteneur;

    private BaseDeTest() {}

    public static synchronized void enregistrer(DynamicPropertyRegistry registry) {
        String url = System.getenv("TEST_DB_URL");
        if (url != null && !url.isBlank()) {
            registry.add("spring.datasource.url", () -> url);
            registry.add("spring.datasource.username", () -> System.getenv("TEST_DB_USER"));
            registry.add("spring.datasource.password", () -> System.getenv("TEST_DB_PASSWORD"));
            return;
        }
        if (conteneur == null) {
            conteneur = new PostgreSQLContainer("postgres:16-alpine");
            conteneur.start();
        }
        registry.add("spring.datasource.url", conteneur::getJdbcUrl);
        registry.add("spring.datasource.username", conteneur::getUsername);
        registry.add("spring.datasource.password", conteneur::getPassword);
    }
}
