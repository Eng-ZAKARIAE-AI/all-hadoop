#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/../.."
CLIENT=${CLIENT:-namenode}
mkdir -p tp4/jars tp4/lib
docker exec "$CLIENT" mkdir -p /tmp/tp4
if docker exec "$CLIENT" javac -version >/dev/null 2>&1; then
  for paire in WordCountTP4:wordcount VentesMagasins:ventes TransactionsFinancieres:transactions; do
    CLASSE=${paire%:*}; JAR=${paire#*:}
    docker cp "tp4/src/$CLASSE.java" "$CLIENT:/tmp/tp4/"
    docker exec -e CLASSE="$CLASSE" -e JAR="$JAR" "$CLIENT" bash -c '
      set -e
      mkdir -p "/tmp/tp4/classes/$JAR"
      javac -encoding UTF-8 -cp "$(hadoop classpath --glob)" -d "/tmp/tp4/classes/$JAR" "/tmp/tp4/$CLASSE.java"
      jar cf "/tmp/tp4/$JAR.jar" -C "/tmp/tp4/classes/$JAR" .
    '
    docker cp "$CLIENT:/tmp/tp4/$JAR.jar" "tp4/jars/$JAR.jar"
  done
else
  docker cp "$CLIENT:/opt/hadoop/share/hadoop" tp4/lib/
  docker pull eclipse-temurin:17-jdk
  for paire in WordCountTP4:wordcount VentesMagasins:ventes TransactionsFinancieres:transactions; do
    CLASSE=${paire%:*}; JAR=${paire#*:}
    docker run --rm --user "$(id -u):$(id -g)" -v "$PWD/tp4:/work" \
      -v "$PWD/tp4/lib/hadoop:/opt/hadoop/share/hadoop:ro" -w /work \
      -e CLASSE="$CLASSE" -e JAR="$JAR" eclipse-temurin:17-jdk bash -c '
        set -e
        CP=$(find /opt/hadoop/share/hadoop -name "*.jar" -printf "%p:")
        mkdir -p "build/$JAR"
        javac -encoding UTF-8 -cp "$CP" -d "build/$JAR" "src/$CLASSE.java"
        jar cf "jars/$JAR.jar" -C "build/$JAR" .
      '
    docker cp "tp4/jars/$JAR.jar" "$CLIENT:/tmp/tp4/$JAR.jar"
  done
fi
