-- M1 : modèle d'identité indépendant du fournisseur de connexion.
-- Un Utilisateur est une personne ; une Identité dit comment elle se connecte.
-- Au MVP, un seul fournisseur, EMAIL, dont le sujet est l'email (lien magique, M3).
-- OIDC s'ajoutera plus tard comme nouveau fournisseur, sans migration de données.

create table utilisateur (
    id                 bigint generated always as identity primary key,
    -- Normalisé (minuscules, sans espaces autour) : l'unicité porte sur la forme normalisée.
    email              text        not null,
    nom_affiche        text        not null,
    actif              boolean     not null default true,
    -- Au plus un opérateur (index unique partiel ci-dessous). Sa désignation au démarrage
    -- (OPERATEUR_EMAIL, M4) arrive avec la tâche T3.
    operateur          boolean     not null default false,
    cree_le            timestamptz not null default now(),
    -- Mise à jour à chaque connexion réussie par lien magique.
    derniere_connexion timestamptz,
    constraint utilisateur_email_normalise check (email <> '' and email = lower(btrim(email))),
    constraint utilisateur_nom_non_vide check (btrim(nom_affiche) <> '')
);

create unique index utilisateur_email_uq on utilisateur (email);
create unique index utilisateur_operateur_uq on utilisateur (operateur) where operateur;

create table identite (
    id             bigint generated always as identity primary key,
    utilisateur_id bigint not null references utilisateur (id),
    fournisseur    text   not null,
    sujet          text   not null,
    constraint identite_fournisseur_sujet_uq unique (fournisseur, sujet)
);

create index identite_utilisateur_ix on identite (utilisateur_id);
