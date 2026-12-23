package fr.idees.cadeaux.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.ServerSetupTest;
import fr.idees.cadeaux.SupportTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** M1 : les garanties du modèle d'identité tiennent en base, pas seulement dans le code. */
@SpringBootTest
class SchemaIdentiteTest {

    @RegisterExtension
    static final GreenMailExtension SMTP = new GreenMailExtension(ServerSetupTest.SMTP);

    @DynamicPropertySource
    static void proprietes(DynamicPropertyRegistry registry) {
        SupportTest.proprietes(registry);
    }

    @Autowired
    JdbcClient jdbc;

    @AfterEach
    void viderLesComptes() {
        SupportTest.viderComptes(jdbc);
    }

    @BeforeEach
    void vider() {
        jdbc.sql("delete from identite").update();
        jdbc.sql("delete from utilisateur").update();
    }

    @Test
    void email_unique() {
        inserer("alice@exemple.test", false);

        assertThatThrownBy(() -> inserer("alice@exemple.test", false))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void email_doit_etre_normalise() {
        assertThatThrownBy(() -> inserer("Alice@Exemple.test", false))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> inserer(" alice@exemple.test", false))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void au_plus_un_operateur() {
        inserer("a@exemple.test", true);
        inserer("b@exemple.test", false);
        inserer("c@exemple.test", false);

        assertThatThrownBy(() -> inserer("d@exemple.test", true))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void une_identite_appartient_a_un_seul_utilisateur() {
        long a = inserer("a@exemple.test", false);
        long b = inserer("b@exemple.test", false);
        jdbc.sql("insert into identite (utilisateur_id, fournisseur, sujet) values (?, 'EMAIL', 'a@exemple.test')")
                .param(a)
                .update();

        assertThatThrownBy(() -> jdbc.sql(
                                "insert into identite (utilisateur_id, fournisseur, sujet) values (?, 'EMAIL', 'a@exemple.test')")
                        .param(b)
                        .update())
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(jdbc.sql("select count(*) from identite").query(Long.class).single()).isEqualTo(1);
    }

    private long inserer(String email, boolean operateur) {
        return jdbc.sql("insert into utilisateur (email, nom_affiche, operateur) values (?, 'Nom', ?) returning id")
                .param(email)
                .param(operateur)
                .query(Long.class)
                .single();
    }
}
