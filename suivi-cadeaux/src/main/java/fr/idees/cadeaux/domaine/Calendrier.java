package fr.idees.cadeaux.domaine;

import java.time.Clock;
import java.time.LocalDate;
import java.time.MonthDay;
import java.time.ZoneId;
import org.springframework.stereotype.Component;

/**
 * Dates du domaine, toujours en Europe/Paris (D8).
 *
 * <p>Règle du 29 février (R3-12, tranchée ici) : une occasion annuelle datée du 29 février
 * tombe le 28 février les années non bissextiles.
 */
@Component
public class Calendrier {

    public static final ZoneId FUSEAU = ZoneId.of("Europe/Paris");

    private final Clock horloge;

    Calendrier(Clock horloge) {
        this.horloge = horloge;
    }

    public LocalDate aujourdhui() {
        return LocalDate.now(horloge.withZone(FUSEAU));
    }

    public static LocalDate dateEffective(LocalDate reference, int annee) {
        return MonthDay.from(reference).atYear(annee);
    }
}
