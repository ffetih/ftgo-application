#!/bin/bash
# Starts everything from scratch. Build the jars first: mvn clean verify
# WARNING: removes the existing containers and their data
source "$(dirname "$0")/common.sh"

dc down >/dev/null 2>&1
# every build gives the jar the same date (1980), Docker then misses a change of the same size
touch services/*/target/*.jar
dc build > logs/compose-build-all.log 2>&1 || { echo "image build failed, see logs/compose-build-all.log"; exit 1; }
dc up -d mysql kafka >/dev/null 2>&1
wait_for_mysql || exit 1
dc up -d > logs/compose-up.log 2>&1 || { echo "containers did not start:"; tail -3 logs/compose-up.log; exit 1; }

failed=0
for x in consumer-service:8081 order-service:8082 kitchen-service:8083 restaurant-service:8084 \
         accounting-service:8085 order-history-service:8086 api-gateway:8087 delivery-service:8089; do
  s=ftgo-${x%:*}; code=$(wait_for_health ${x#*:})
  # is the container really running the jar we just built?
  a=$(sha256sum < services/$s/target/$s.jar); b=$(dc exec -T $s sha256sum service.jar)
  [ "${a:0:64}" = "${b:0:64}" ] && jar=current || jar=OLD-JAR
  echo "$code $jar $s"
  [ "$code $jar" = "200 current" ] || failed=1
done
code=$(wait_for_url http://localhost:8190/realms/ftgo/.well-known/openid-configuration)
echo "$code keycloak"; [ "$code" = 200 ] || failed=1
code=$(wait_for_url http://localhost:8087/)
echo "$code web, http://localhost:8087"; [ "$code" = 200 ] || failed=1
exit $failed
