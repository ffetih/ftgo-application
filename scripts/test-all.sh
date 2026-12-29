#!/bin/bash
# Runs every test, then compares the test names with scripts/baseline-tests.txt
# WARNING: removes the existing containers and their data
source "$(dirname "$0")/common.sh"
failed=0

java=$(grep -oP '(?<=<maven.compiler.release>)\d+' pom.xml)
mvn -v | grep -q "Java version: $java" || { echo "Maven does not use Java $java:"; mvn -v | grep 'Java version'; exit 1; }
# or a build that stops early counts the reports of the last run
find . -type d \( -name surefire-reports -o -name failsafe-reports \) -path '*/target/*' -prune -exec rm -rf {} +

dc down >/dev/null 2>&1
dc up -d --build mysql kafka dynamodblocal dynamodblocal-init >/dev/null 2>&1
wait_for_mysql || exit 1
sleep 15
mvn -B -fae clean verify -DskipITs=false > logs/unit-integration.log 2>&1; rc=$?
echo "unit + integration: mvn=$rc"; [ $rc = 0 ] || failed=1

scripts/up.sh || failed=1
scripts/test-e2e.sh > logs/e2e.log 2>&1; rc=$?
echo "end-to-end: mvn=$rc"; [ $rc = 0 ] || failed=1

for s in delivery order; do scripts/test-component.sh $s || failed=1; done
python3 scripts/compare_tests.py || failed=1
[ $failed = 0 ] && echo "ALL GREEN" || echo "FAILED"
echo "only the order service is running now, scripts/up.sh starts all of them"
exit $failed
