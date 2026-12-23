-- Domaine de l'étape A (plan d'origine) avec l'étanchéité multi-utilisateur (M2).
--
-- Chemin de propriété unique : Cadeau → Cible → Occasion_Personne → utilisateur.
-- Occasion_Personne référence Personne et Occasion par des clés composites (id, utilisateur_id) :
-- la base interdit de lier l'Occasion d'un utilisateur à la Personne d'un autre.
--
-- Statuts stockés sans accents (IDEE, A_ACHETER, PRET, OFFERT, ECARTE) : mêmes états que
-- le plan (IDÉE, À_ACHETER, PRÊT, OFFERT, ÉCARTÉ), noms sûrs en Java comme en SQL.

create table personne (
    id               bigint generated always as identity primary key,
    utilisateur_id   bigint        not null references utilisateur (id),
    nom              text          not null,
    -- Texte libre court (« 60-70 ans », « enfant ») : seule donnée d'âge envoyée à l'IA (D7).
    tranche_age      text,
    budget_habituel  numeric(10, 2),
    notes            text          not null default '',
    cree_le          timestamptz   not null default now(),
    constraint personne_nom_non_vide check (btrim(nom) <> ''),
    constraint personne_budget_positif check (budget_habituel is null or budget_habituel >= 0),
    constraint personne_id_utilisateur_uq unique (id, utilisateur_id)
);
create index personne_utilisateur_ix on personne (utilisateur_id);

create table occasion (
    id              bigint generated always as identity primary key,
    utilisateur_id  bigint      not null references utilisateur (id),
    libelle         text        not null,
    type            text        not null,
    date_reference  date        not null,
    -- D17 : une Occasion UNIQUE ne produit qu'une Cible, l'année de sa date de référence.
    recurrence      text        not null default 'ANNUELLE',
    cree_le         timestamptz not null default now(),
    constraint occasion_libelle_non_vide check (btrim(libelle) <> ''),
    constraint occasion_type_ck check (type in ('ANNIVERSAIRE', 'NOEL', 'SAINT_VALENTIN', 'PERSONNALISEE')),
    constraint occasion_recurrence_ck check (recurrence in ('ANNUELLE', 'UNIQUE')),
    constraint occasion_id_utilisateur_uq unique (id, utilisateur_id)
);
create index occasion_utilisateur_ix on occasion (utilisateur_id);

create table occasion_personne (
    id              bigint generated always as identity primary key,
    utilisateur_id  bigint         not null,
    occasion_id     bigint         not null,
    personne_id     bigint         not null,
    -- Budget récurrent pour cette personne à cette occasion (sinon budget habituel).
    budget          numeric(10, 2),
    -- Retirer la personne de l'occasion passe le lien à faux : l'historique reste (M2).
    actif           boolean        not null default true,
    constraint occasion_personne_uq unique (occasion_id, personne_id),
    constraint occasion_personne_budget_positif check (budget is null or budget >= 0),
    constraint occasion_personne_occasion_fk foreign key (occasion_id, utilisateur_id)
        references occasion (id, utilisateur_id),
    constraint occasion_personne_personne_fk foreign key (personne_id, utilisateur_id)
        references personne (id, utilisateur_id)
);
create index occasion_personne_personne_ix on occasion_personne (personne_id);
create index occasion_personne_utilisateur_ix on occasion_personne (utilisateur_id);

-- Occurrence annuelle d'une Occasion pour une Personne : l'unité de travail (D3).
create table cible (
    id                    bigint generated always as identity primary key,
    occasion_personne_id  bigint         not null references occasion_personne (id) on delete restrict,
    annee                 integer        not null,
    date_effective        date           not null,
    -- Surcharge pour cette année (sinon budget du lien, sinon budget habituel).
    budget                numeric(10, 2),
    cree_le               timestamptz    not null default now(),
    constraint cible_uq unique (occasion_personne_id, annee),
    constraint cible_budget_positif check (budget is null or budget >= 0)
);
create index cible_date_ix on cible (date_effective);

create table cadeau (
    id          bigint generated always as identity primary key,
    cible_id    bigint         not null references cible (id),
    libelle     text           not null,
    prix        numeric(10, 2),
    statut      text           not null default 'IDEE',
    source      text           not null default 'MOI',
    cree_le     timestamptz    not null default now(),
    modifie_le  timestamptz    not null default now(),
    constraint cadeau_libelle_non_vide check (btrim(libelle) <> ''),
    constraint cadeau_prix_positif check (prix is null or prix >= 0),
    constraint cadeau_statut_ck check (statut in ('IDEE', 'A_ACHETER', 'PRET', 'OFFERT', 'ECARTE')),
    constraint cadeau_source_ck check (source in ('MOI', 'IA'))
);
create index cadeau_cible_ix on cadeau (cible_id);
