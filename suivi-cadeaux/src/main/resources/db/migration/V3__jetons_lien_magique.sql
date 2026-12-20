-- M3 : jetons du lien magique, stockés en base (le stockage mémoire par défaut les perdrait au
-- passage à zéro du conteneur). Structure imposée par JdbcOneTimeTokenService de Spring
-- Security, à deux écarts près : timestamptz (le type timestamp du schéma fourni est ambigu
-- au changement d'heure) et varchar normal (varchar_ignorecase n'existe que sous H2).
-- username = identifiant de l'Utilisateur, jamais son email (voir TODOS.md, règle d'email).

create table one_time_tokens (
    token_value varchar(36) not null primary key,
    username    varchar(50) not null,
    expires_at  timestamptz not null
);

create index one_time_tokens_expires_at_ix on one_time_tokens (expires_at);
