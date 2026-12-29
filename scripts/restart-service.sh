#! /bin/bash -e

cd "$(dirname "$0")/.."
for SN in $* ; do

    mvn -pl :${SN?} -am package -DskipTests
    touch services/*/target/*.jar # see up.sh
    docker compose build ${SN?}
    docker compose up -d ${SN?}
done

docker compose logs -f $*

