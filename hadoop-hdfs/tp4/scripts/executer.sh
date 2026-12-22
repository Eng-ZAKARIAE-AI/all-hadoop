#!/usr/bin/env bash
# Le cluster HDFS/YARN doit être démarré selon le TP. Aucune suppression HDFS.
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/../.."
MODE=${1:-validation}
case "$MODE" in validation|volume) ;; *) echo 'Usage: bash tp4/scripts/executer.sh [validation|volume]' >&2; exit 2;; esac
CLIENT=${CLIENT:-namenode}
ESSAI="$(date +%Y%m%d-%H%M%S)-$$-$MODE"
BASE="/tp4/entrees/pack-$ESSAI"
SORTIE="/tp4/sorties/$ESSAI"
LOCAL="tp4/resultats/$ESSAI"
mkdir -p "$LOCAL" tp4/journaux
docker exec "$CLIENT" mkdir -p /tmp/tp4
docker exec "$CLIENT" hdfs dfs -mkdir -p "$BASE" "$SORTIE"
for jar in wordcount ventes transactions; do
  test -f "tp4/jars/$jar.jar"
  docker cp "tp4/jars/$jar.jar" "$CLIENT:/tmp/tp4/"
done
for nom in wordcount ventes transactions; do
  docker exec "$CLIENT" hdfs dfs -mkdir -p "$BASE/$nom"
  if [ "$MODE" = validation ]; then
    fichier="$nom.csv"; [ "$nom" != wordcount ] || fichier=texte.txt
    docker cp "tp4/donnees/$fichier" "$CLIENT:/tmp/tp4/$fichier"
    docker exec "$CLIENT" hdfs dfs -put "/tmp/tp4/$fichier" "$BASE/$nom/"
  else
    test -d "tp4/donnees/volume/$nom"
    for fichier in tp4/donnees/volume/"$nom"/part-*.txt; do
      test -f "$fichier"
      docker cp "$fichier" "$CLIENT:/tmp/tp4/$(basename "$fichier")"
      docker exec "$CLIENT" hdfs dfs -put "/tmp/tp4/$(basename "$fichier")" "$BASE/$nom/"
    done
  fi
done
run_job() {
  local nom=$1; shift
  docker exec "$CLIENT" hadoop jar "$@" "$SORTIE/$nom" 2>&1 | tee "tp4/journaux/$ESSAI-$nom.log"
  docker exec "$CLIENT" hdfs dfs -test -e "$SORTIE/$nom/_SUCCESS"
  docker exec "$CLIENT" hdfs dfs -cat "$SORTIE/$nom/part-r-*" | LC_ALL=C sort > "$LOCAL/$nom.tsv"
}
run_job wordcount-hadoop /opt/hadoop/share/hadoop/mapreduce/hadoop-mapreduce-examples-3.5.0.jar \
  wordcount -D mapreduce.job.reduces=2 "$BASE/wordcount"
run_job wordcount-java /tmp/tp4/wordcount.jar ma.eniad.bigdata.WordCountTP4 "$BASE/wordcount"
run_job ventes /tmp/tp4/ventes.jar ma.eniad.bigdata.VentesMagasins "$BASE/ventes"
run_job transactions /tmp/tp4/transactions.jar ma.eniad.bigdata.TransactionsFinancieres "$BASE/transactions"
ATTENDUS=tp4/attendus/validation
[ "$MODE" != volume ] || ATTENDUS=tp4/donnees/volume/attendus
for nom in wordcount-hadoop wordcount-java ventes transactions; do
  diff -u "$ATTENDUS/$nom.tsv" "$LOCAL/$nom.tsv"
done
printf 'Quatre résultats conformes. Dossier local : %s\nSortie HDFS : %s\n' "$LOCAL" "$SORTIE"
