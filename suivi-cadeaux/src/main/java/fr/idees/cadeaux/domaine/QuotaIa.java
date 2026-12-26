package fr.idees.cadeaux.domaine;

import fr.idees.cadeaux.ia.IaProperties;
import org.springframework.stereotype.Component;

/** Générations à la demande, par utilisateur et par jour (Europe/Paris) (M6). */
@Component
class QuotaIa {

    public record Etat(int limite, int restantes) {}

    private final Compteurs compteurs;
    private final Calendrier calendrier;
    private final int limite;

    QuotaIa(Compteurs compteurs, Calendrier calendrier, IaProperties proprietes) {
        this.compteurs = compteurs;
        this.calendrier = calendrier;
        this.limite = proprietes.limiteParJour();
    }

    /** Consomme une génération ; faux si la limite du jour est atteinte. */
    boolean prendre(long utilisateur) {
        return compteurs.incrementer(cle(utilisateur), jour(), limite);
    }

    Etat etat(long utilisateur) {
        return new Etat(limite, Math.max(0, limite - compteurs.valeur(cle(utilisateur), jour())));
    }

    private static String cle(long utilisateur) {
        return "ia-demande:" + utilisateur;
    }

    private String jour() {
        return calendrier.aujourdhui().toString();
    }
}
