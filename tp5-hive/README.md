# Hive / TP5 — Démonstration sur Hadoop

## Objectif

Démarrer Hive Metastore et HiveServer2 avec PostgreSQL, utiliser Tez comme
moteur d'exécution sur YARN, puis charger et agréger le fichier de transactions
fourni.

Le cluster HDFS partagé est défini dans `hadoop-cluster/`. Les services Hive,
leur configuration et le jeu de données de démonstration sont dans `tp5-hive/`.

## Prérequis

- Docker Desktop et `docker compose`.
- Le cluster HDFS/YARN des dossiers `hadoop-cluster/` et
  `tp4-mapreduce-yarn/`.
- L'archive `tp5-hive/hive/downloads/apache-tez-0.10.5-bin.tar.gz`.

## Démarrer HDFS/YARN et installer Tez dans HDFS

Dans PowerShell, depuis la racine du dépôt :

```powershell
Set-Location .\hadoop-cluster
docker compose -f compose.yaml -f ..\tp4-mapreduce-yarn\compose.yarn.yaml up -d
docker exec namenode hdfs dfs -mkdir -p /apps/tez
docker cp ..\tp5-hive\hive\downloads\apache-tez-0.10.5-bin.tar.gz namenode:/tmp/apache-tez-0.10.5-bin.tar.gz
docker exec namenode hdfs dfs -put -f /tmp/apache-tez-0.10.5-bin.tar.gz /apps/tez/
docker exec namenode hdfs dfs -ls /apps/tez
```

## Démarrer Hive

Toujours depuis `hadoop-cluster`, ajouter les services Hive au même réseau Docker :

```powershell
docker compose -f compose.yaml -f ..\tp4-mapreduce-yarn\compose.yarn.yaml -f ..\tp5-hive\compose.yaml config --quiet
docker compose -f compose.yaml -f ..\tp4-mapreduce-yarn\compose.yarn.yaml -f ..\tp5-hive\compose.yaml up -d
docker compose -f compose.yaml -f ..\tp4-mapreduce-yarn\compose.yarn.yaml -f ..\tp5-hive\compose.yaml ps
```

Attendre que HiveServer2 ait fini son démarrage avant de se connecter :

```powershell
docker compose -f compose.yaml -f ..\tp4-mapreduce-yarn\compose.yarn.yaml -f ..\tp5-hive\compose.yaml logs -f tp-hiveserver2
```

Arrêter l'affichage des journaux avec `Ctrl+C` (les conteneurs restent lancés).
HiveServer2 écoute sur `localhost:10000`; son interface web est sur
<http://localhost:10002>.

## Démonstration SQL

Ouvrir Beeline dans le conteneur HiveServer2 :

```powershell
docker exec -it tp-hiveserver2 beeline -u jdbc:hive2://localhost:10000 -n hive
```

À l'invite Beeline, créer une table correspondant aux trois colonnes du fichier
CSV, charger le jeu d'exemple, puis agréger les montants par type :

```sql
CREATE DATABASE IF NOT EXISTS tp5_demo;
USE tp5_demo;
CREATE TABLE IF NOT EXISTS transactions (
  id INT,
  type STRING,
  montant INT
)
ROW FORMAT DELIMITED
FIELDS TERMINATED BY ','
STORED AS TEXTFILE;
LOAD DATA LOCAL INPATH '/work/test_transactions.csv'
OVERWRITE INTO TABLE transactions;
SELECT type, COUNT(*) AS nombre_operations, SUM(montant) AS total
FROM transactions
GROUP BY type
ORDER BY type;
```

Le fichier `tp5-hive/data/test_transactions.csv` est monté dans le conteneur sous
`/work/test_transactions.csv`. `OVERWRITE` rend le chargement répétable. Quitter
Beeline avec `!quit`.

## Extension facultative : troisième DataNode

Le fichier `hadoop-cluster/compose.datanode3.yaml` ajoute un DataNode au cluster
HDFS. Depuis `hadoop-cluster` :

```powershell
docker compose -f compose.yaml -f compose.datanode3.yaml up -d datanode3
docker exec namenode hdfs dfsadmin -report
```

Vérifier que le rapport affiche trois DataNodes vivants.

## Arrêt

Depuis `hadoop-cluster`, arrêter d'abord Hive, puis HDFS/YARN :

```powershell
docker compose -f compose.yaml -f ..\tp4-mapreduce-yarn\compose.yarn.yaml -f ..\tp5-hive\compose.yaml down
docker compose -f compose.yaml -f ..\tp4-mapreduce-yarn\compose.yarn.yaml down
```

Ces commandes conservent les volumes de données. Ne pas ajouter `-v` si le
metastore et les autres données doivent être gardés.
