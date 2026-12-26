-- Suggestions IA (étape 3) : journal des générations, détail des idées, compteurs bornés.

-- Un lot réussi pour une Cible (M6 : un appel en échec n'enregistre rien). Les jetons
-- comprennent ceux d'un premier essai rejeté, pour refléter le coût réel de la demande.
create table generation (
    id             bigint generated always as identity primary key,
    cible_id       bigint      not null references cible (id) on delete restrict,
    modele         text        not null,
    jetons_entree  bigint      not null,
    jetons_sortie  bigint      not null,
    -- SHA-256 du contexte envoyé, pour savoir si deux lots partaient des mêmes données.
    empreinte      text        not null,
    cree_le        timestamptz not null default now(),
    constraint generation_jetons_positifs check (jetons_entree >= 0 and jetons_sortie >= 0)
);
create index generation_cible_ix on generation (cible_id);

-- Le prix de l'idée reste vide (c'est le prix constaté) ; l'IA ne donne qu'une fourchette.
alter table cadeau
    add column generation_id bigint references generation (id) on delete restrict,
    add column justification text,
    add column categorie     text,
    add column prix_min      numeric(10, 2),
    add column prix_max      numeric(10, 2),
    add constraint cadeau_fourchette_ck check (prix_min >= 0 and prix_min <= prix_max);
create index cadeau_generation_ix on cadeau (generation_id);

-- Compteurs à limite (D1 de l'amendement) : quota IA par jour ici, limite de demandes de lien
-- par heure ensuite (M3). fenetre = jour ou heure en Europe/Paris, ex. « 2026-12-26 ».
create table compteur (
    cle      text    not null,
    fenetre  text    not null,
    valeur   integer not null,
    primary key (cle, fenetre)
);
