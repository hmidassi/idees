package fr.idees.cadeaux.identite;

import java.util.Locale;

/** Normalisation des adresses : la forme stockée et comparée est en minuscules, sans espaces. */
public final class Emails {

    /** Longueur maximale d'une adresse (RFC 5321). */
    private static final int LONGUEUR_MAX = 254;

    private Emails() {}

    /** Forme normalisée, ou {@code null} si la saisie ne ressemble pas à une adresse. */
    public static String normaliser(String saisie) {
        if (saisie == null) {
            return null;
        }
        String email = saisie.strip().toLowerCase(Locale.ROOT);
        int arobase = email.indexOf('@');
        boolean plausible = !email.isEmpty()
                && email.length() <= LONGUEUR_MAX
                && arobase > 0
                && arobase == email.lastIndexOf('@')
                && arobase < email.length() - 1
                && email.chars().noneMatch(c -> Character.isWhitespace(c) || Character.isISOControl(c));
        return plausible ? email : null;
    }
}
