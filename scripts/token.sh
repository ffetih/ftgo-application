#!/bin/bash
# usage: scripts/token.sh alice|bob|rita|ron|carl
# prints an access token of the test user, for example:
#   curl -H "Authorization: Bearer $(scripts/token.sh alice)" http://localhost:8087/orders/1
json=$(curl -sf http://localhost:8190/realms/ftgo/protocol/openid-connect/token \
  -d grant_type=password -d client_id=ftgo-tests -d scope=openid -d "username=$1" -d "password=$1") \
  || { echo "no token for '$1'" >&2; exit 1; }
python3 -c 'import json, sys; print(json.loads(sys.argv[1])["access_token"])' "$json"
