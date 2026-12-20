package fr.idees.cadeaux.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** Horloge de test qu'on fait avancer à la main, pour éprouver les expirations sans attendre. */
final class HorlogeModifiable extends Clock {

    private volatile Instant maintenant = Instant.now();

    void avancer(Duration duree) {
        maintenant = maintenant.plus(duree);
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
        return this;
    }

    @Override
    public Instant instant() {
        return maintenant;
    }
}
