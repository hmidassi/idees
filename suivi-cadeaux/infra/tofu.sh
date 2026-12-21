#!/usr/bin/env bash
# Lance OpenTofu avec les secrets lus dans KeePassXC : rien n'est écrit en clair sur le disque,
# les valeurs ne vivent que dans l'environnement de ce processus.
#
#   export KEEPASS_DB=~/secrets/perso.kdbx        # obligatoire
#   export KEEPASS_KEYFILE=~/secrets/perso.key    # facultatif
#   ./tofu.sh plan            ./tofu.sh -chdir=bootstrap apply
#
# Entrées attendues dans la base (groupe modifiable par KEEPASS_GROUPE, défaut suivi-cadeaux) :
#   suivi-cadeaux/scaleway-api   UserName = access key, Password = secret key
#   suivi-cadeaux/smtp           UserName = identifiant SMTP, Password = mot de passe SMTP
#   suivi-cadeaux/tofu-etat      Password = phrase de passe du chiffrement de l'état (≥ 32 car.)
set -euo pipefail

: "${KEEPASS_DB:?définir KEEPASS_DB (chemin du fichier .kdbx)}"
command -v keepassxc-cli >/dev/null || { echo "keepassxc-cli introuvable (KeePassXC)" >&2; exit 1; }
command -v tofu >/dev/null || { echo "tofu introuvable (OpenTofu >= 1.11)" >&2; exit 1; }

GROUPE="${KEEPASS_GROUPE:-suivi-cadeaux}"
OPTS_CLE=()
[[ -n "${KEEPASS_KEYFILE:-}" ]] && OPTS_CLE=(-k "$KEEPASS_KEYFILE")

read -rsp "Mot de passe KeePass : " MDP_KEEPASS
echo >&2

lire() { # lire <entrée> <attribut>
  printf '%s\n' "$MDP_KEEPASS" \
    | keepassxc-cli show -q -s "${OPTS_CLE[@]}" -a "$2" "$KEEPASS_DB" "$GROUPE/$1"
}

SCW_ACCESS_KEY="$(lire scaleway-api UserName)"
SCW_SECRET_KEY="$(lire scaleway-api Password)"
export SCW_ACCESS_KEY SCW_SECRET_KEY
# Le backend S3 lit les identifiants AWS standard : ce sont les mêmes clés Scaleway.
export AWS_ACCESS_KEY_ID="$SCW_ACCESS_KEY" AWS_SECRET_ACCESS_KEY="$SCW_SECRET_KEY"

TF_VAR_smtp_user="$(lire smtp UserName)"
TF_VAR_smtp_password="$(lire smtp Password)"
TF_VAR_state_passphrase="$(lire tofu-etat Password)"
export TF_VAR_smtp_user TF_VAR_smtp_password TF_VAR_state_passphrase

unset MDP_KEEPASS
cd "$(dirname "$0")"
exec tofu "$@"
