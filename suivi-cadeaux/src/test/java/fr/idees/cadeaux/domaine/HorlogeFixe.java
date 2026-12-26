package fr.idees.cadeaux.domaine;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** Horloge de test réglable sur un jour donné (midi, heure de Paris). */
final class HorlogeFixe extends Clock {

    private volatile Instant maintenant = Instant.now();

    void fixer(LocalDate jour) {
        maintenant = jour.atTime(12, 0).atZone(Calendrier.FUSEAU).toInstant();
    }

    void recaler() {
        maintenant = Instant.now();
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return Clock.fixed(maintenant, zone);
    }

    @Override
    public Instant instant() {
        return maintenant;
    }
}
