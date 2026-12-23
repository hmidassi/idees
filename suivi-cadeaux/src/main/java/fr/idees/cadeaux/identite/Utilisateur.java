package fr.idees.cadeaux.identite;

/** Une personne qui a un compte (M1). */
public record Utilisateur(long id, String email, String nomAffiche, boolean actif, boolean operateur) {}
