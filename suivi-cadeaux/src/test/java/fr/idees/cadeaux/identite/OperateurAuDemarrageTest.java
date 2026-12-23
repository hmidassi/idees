package fr.idees.cadeaux.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.ServerSetupTest;
import fr.idees.cadeaux.SupportTest;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** M4, revue D5 : rapprochement du compte opérateur au démarrage (A-T3, trois cas + base partielle). */
@SpringBootTest
class OperateurAuDemarrageTest {

    @RegisterExtension
    static final GreenMailExtension SMTP = new GreenMailExtension(ServerSetupTest.SMTP);

    @DynamicPropertySource
    static void proprietes(DynamicPropertyRegistry registry) {
        SupportTest.proprietes(registry);
    }

    @Autowired
    JdbcClient jdbc;

    @Autowired
    OperateurAuDemarrage operateur;

    @AfterEach
    void viderLesComptes() {
        SupportTest.viderComptes(jdbc);
    }

    @BeforeEach
    void vider() {
        jdbc.sql("delete from one_time_tokens").update();
        jdbc.sql("delete from spring_session").update();
        jdbc.sql("delete from identite").update();
        jdbc.sql("delete from utilisateur").update();
    }

    @Test
    void base_vide_cree_l_operateur_et_son_identite_email() {
        long id = operateur.rapprocher("moi@exemple.test", "Moi");

        assertThat(operateurs()).containsExactly("moi@exemple.test");
        assertThat(jdbc.sql("select sujet from identite where utilisateur_id = :id and fournisseur = 'EMAIL'")
                        .param("id", id)
                        .query(String.class)
                        .list())
                .containsExactly("moi@exemple.test");
    }

    @Test
    void email_existant_devient_operateur_et_les_autres_perdent_l_indicateur() {
        inserer("ancien@exemple.test", true);
        inserer("moi@exemple.test", false);

        operateur.rapprocher("moi@exemple.test", "ignoré");

        assertThat(operateurs()).containsExactly("moi@exemple.test");
        assertThat(nombreUtilisateurs()).isEqualTo(2);
    }

    @Test
    void redemarrage_avec_le_meme_email_ne_change_rien() {
        long premier = operateur.rapprocher("moi@exemple.test", "Moi");
        long second = operateur.rapprocher("moi@exemple.test", "Moi");

        assertThat(second).isEqualTo(premier);
        assertThat(nombreUtilisateurs()).isEqualTo(1);
    }

    @Test
    void email_introuvable_alors_qu_un_operateur_existe_refuse_le_demarrage() {
        inserer("moi@exemple.test", true);

        assertThatThrownBy(() -> operateur.rapprocher("faute-de-frappe@exemple.test", "X"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("OPERATEUR_EMAIL")
                .hasMessageContaining("moi@exemple.test");
        assertThat(nombreUtilisateurs()).isEqualTo(1);
        assertThat(operateurs()).containsExactly("moi@exemple.test");
    }

    @Test
    void comptes_sans_operateur_et_email_inconnu_cree_l_operateur() {
        inserer("autre@exemple.test", false);

        operateur.rapprocher("moi@exemple.test", "Moi");

        assertThat(operateurs()).containsExactly("moi@exemple.test");
    }

    private void inserer(String email, boolean estOperateur) {
        long id = jdbc.sql("insert into utilisateur (email, nom_affiche, operateur) values (:e, 'X', :o) returning id")
                .param("e", email)
                .param("o", estOperateur)
                .query(Long.class)
                .single();
        jdbc.sql("insert into identite (utilisateur_id, fournisseur, sujet) values (:id, 'EMAIL', :e)")
                .param("id", id)
                .param("e", email)
                .update();
    }

    private List<String> operateurs() {
        return jdbc.sql("select email from utilisateur where operateur").query(String.class).list();
    }

    private long nombreUtilisateurs() {
        return jdbc.sql("select count(*) from utilisateur").query(Long.class).single();
    }
}
