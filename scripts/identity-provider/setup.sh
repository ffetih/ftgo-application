#!/bin/bash
# usage: TENANT_SECRET=... scripts/identity-provider/setup.sh
# Creates the client, the roles and the users of FTGO in https://github.com/ffetih/identity-provider
# An operator has to create the tenant "ftgo" first. Safe to run again.
set -euo pipefail
: "${TENANT_SECRET:?the secret of tenant-management, the operator gets it once when the tenant is created}"
BASE=${IDENTITY_PROVIDER_URL:-http://id.localtest.me:8080}
API=$BASE/v1/tenants/ftgo

TOKEN=$(curl -fsS "$BASE/realms/ftgo/protocol/openid-connect/token" -d grant_type=client_credentials \
  -d client_id=tenant-management --data-urlencode "client_secret=$TENANT_SECRET" | jq -r .access_token)
body=$(mktemp); trap 'rm -f "$body"' EXIT

# create <path> <json> <what>: "exists" (409) is fine, everything else stops the script
create() {
  local code
  code=$(curl -sS -o "$body" -w '%{http_code}' -X POST "$API/$1" -H "Authorization: Bearer $TOKEN" \
    -H 'Content-Type: application/json' -d "$2")
  case $code in
    201) echo "created  $3";;
    409) echo "exists   $3";;
    *) echo "HTTP $code for $3:" >&2; cat "$body" >&2; exit 1;;
  esac
}

create clients '{"clientId":"ftgo-login","displayName":"FTGO login","type":"PUBLIC_PKCE","redirectUris":["http://localhost:8765/callback"]}' "client ftgo-login"
# The API gateway logs in with this client, for the web pages. Its secret is shown only once,
# so it goes to a file that Git ignores. If the client exists, it gets a new secret.
create clients '{"clientId":"ftgo-web","displayName":"FTGO web","type":"WEB_CONFIDENTIAL","redirectUris":["http://localhost:8087/login/oauth2/code/ftgo"],"postLogoutRedirectUris":["http://localhost:8087/"]}' "client ftgo-web"
secret=$(jq -r '.clientSecret // empty' "$body")
[ -n "$secret" ] || secret=$(curl -fsS -X POST "$API/clients/ftgo-web/credentials/rotate" -H "Authorization: Bearer $TOKEN" | jq -r '.clientSecret // empty')
[ -n "$secret" ] || { echo "no secret for ftgo-web" >&2; exit 1; }
(umask 077; echo "SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_FTGO_CLIENTSECRET=$secret" > "$(dirname "$0")/ftgo-web.env")
echo "         secret in scripts/identity-provider/ftgo-web.env"

create roles '{"name":"restaurant","description":"Creates restaurants and accepts tickets"}' "role restaurant"
create roles '{"name":"courier","description":"Reports availability and sees deliveries"}' "role courier"

id_of() {
  curl -fsS "$API/users?search=$1" -H "Authorization: Bearer $TOKEN" |
    jq -r --arg u "$1" '.users[] | select(.username == $u) | .id'
}

# user <name> <first name> [role]
user() {
  local id
  id=$(id_of "$1")
  if [ -n "$id" ]; then
    echo "exists   user $1"
  else
    # only for the first login, then everybody has to choose a new one
    [ -n "${TEMPORARY_PASSWORD:-}" ] || { read -rsp "temporary password for the new users: " TEMPORARY_PASSWORD; echo; }
    create users "$(jq -n --arg u "$1" --arg f "$2" --arg p "$TEMPORARY_PASSWORD" \
      '{username:$u, email:($u+"@example.com"), firstName:$f, lastName:"Doe", temporaryPassword:$p}')" "user $1"
    id=$(id_of "$1")
  fi
  [ -n "${3:-}" ] || return 0
  curl -fsS -o /dev/null -X PUT "$API/users/$id/roles/$3" -H "Authorization: Bearer $TOKEN"
  echo "         $1 is a $3"
}
user alice Alice
user bob Bob
user rita Rita restaurant
user ron Ron restaurant
user carl Carl courier
