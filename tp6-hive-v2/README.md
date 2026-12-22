# TP6 — Apache Hive : guide des commandes de démonstration

Ce guide accompagne [l'énoncé du TP](./taf.md). Il donne les commandes
d'environnement, les étapes HiveQL du cas bancaire et la préparation du cas
MovieLens. Les commandes sont à exécuter par l'étudiant; elles n'ont pas été
exécutées lors de la préparation de ce README.

## 1. Prérequis et données disponibles

- Docker Desktop avec le plugin `docker compose`.
- Le cluster HDFS/YARN commun du dépôt, ainsi que HiveServer2, le Metastore et
  Tez.
- PowerShell pour les commandes hôte; les requêtes SQL se saisissent dans
  Beeline.
- `hive-donne/clients.csv` et `hive-donne/transactions.csv` sont les données
  synthétiques prêtes à charger : 10 000 clients et 1 000 000 transactions,
  sans en-tête.
- Les fichiers `ml-1m/*.dat` sont également présents. Consulter
  `ml-1m/README` et respecter les conditions d'utilisation de GroupLens.

Les étapes ci-dessous ne formatent pas HDFS. Ne lancez jamais
`namenode -format` sur le cluster existant. Les chargements initiaux avec `hdfs dfs -put`
ne sont pas faits pour être répétés tels quels; vérifiez HDFS avant de
recommencer un TP.

## 2. Démarrer le cluster de démonstration

Depuis la racine du dépôt, démarrer HDFS avec trois DataNodes et les services
YARN :

```powershell
Set-Location .\hadoop-cluster
docker compose -f compose.yaml -f compose.datanode3.yaml -f ..\tp4-mapreduce-yarn\compose.yarn.yaml up -d
docker compose -f compose.yaml -f compose.datanode3.yaml -f ..\tp4-mapreduce-yarn\compose.yarn.yaml ps
docker exec namenode hdfs dfsadmin -report
docker exec namenode yarn node -list
```

Le rapport HDFS doit montrer trois DataNodes. Deux NodeManagers sont définis
dans la configuration YARN actuelle.

Hive exécute les requêtes sur Tez. Installer son archive dans HDFS, puis
démarrer Hive :

```powershell
docker exec namenode hdfs dfs -mkdir -p /apps/tez
docker cp ..\tp5-hive\hive\downloads\apache-tez-0.10.5-bin.tar.gz namenode:/tmp/apache-tez-0.10.5-bin.tar.gz
docker exec namenode hdfs dfs -put -f /tmp/apache-tez-0.10.5-bin.tar.gz /apps/tez/
docker compose -f compose.yaml -f compose.datanode3.yaml -f ..\tp4-mapreduce-yarn\compose.yarn.yaml -f ..\tp5-hive\compose.yaml up -d
docker compose -f compose.yaml -f compose.datanode3.yaml -f ..\tp4-mapreduce-yarn\compose.yarn.yaml -f ..\tp5-hive\compose.yaml ps
docker compose -f compose.yaml -f compose.datanode3.yaml -f ..\tp4-mapreduce-yarn\compose.yarn.yaml -f ..\tp5-hive\compose.yaml logs -f tp-hiveserver2
```

Attendez que HiveServer2 annonce qu'il est prêt, puis arrêtez l'affichage des
journaux avec `Ctrl+C` (les conteneurs restent lancés). Le ResourceManager est
sur <http://localhost:8088>; Beeline est disponible dans HiveServer2 :

```powershell
docker exec -it tp-hiveserver2 beeline -u jdbc:hive2://localhost:10000/default
```

Dans Beeline, vérifiez la connexion et le moteur :

```sql
SHOW DATABASES;
SELECT 1;
SET hive.execution.engine;
```

## 3. Cas bancaire — préparer HDFS

Exécutez les commandes PowerShell depuis `hadoop-cluster`. La source locale
reste dans `tp6-hive-v2/hive-donne/`; `docker cp` la copie dans le NameNode,
puis `hdfs dfs -put` la charge dans HDFS.

```powershell
docker exec namenode hdfs dfs -mkdir -p /tmp/tp_hive/raw/transactions /tmp/tp_hive/staging
docker cp ..\tp6-hive-v2\hive-donne\transactions.csv namenode:/tmp/transactions.csv
docker cp ..\tp6-hive-v2\hive-donne\clients.csv namenode:/tmp/clients.csv
docker exec namenode hdfs dfs -put /tmp/transactions.csv /tmp/tp_hive/raw/transactions/
docker exec namenode hdfs dfs -put /tmp/clients.csv /tmp/tp_hive/staging/
docker exec namenode hdfs dfs -ls -R /tmp/tp_hive
docker exec namenode hdfs dfs -du -h /tmp/tp_hive/raw/transactions
```

Les commandes HiveQL suivantes se saisissent dans la session Beeline ouverte
plus haut. Le chargement initial des clients avec `LOAD DATA INPATH` déplace
leur fichier HDFS depuis `staging`.

## 4. Cas bancaire — tables et analyses HiveQL

### Base et tables sources

```sql
CREATE DATABASE IF NOT EXISTS banque_db;
USE banque_db;

CREATE EXTERNAL TABLE transactions_ext (
  id_transaction BIGINT,
  id_client INT,
  date_transaction DATE,
  type_transaction STRING,
  montant DECIMAL(12,2),
  canal STRING,
  statut STRING
)
ROW FORMAT DELIMITED
FIELDS TERMINATED BY ','
STORED AS TEXTFILE
LOCATION '/tmp/tp_hive/raw/transactions';

SHOW TABLES;
DESCRIBE FORMATTED transactions_ext;
SELECT * FROM transactions_ext LIMIT 10;
SELECT COUNT(*) FROM transactions_ext;
```

Résultat attendu : `1000000` transactions.

Créer une table gérée ORC et une table externe temporaire pour observer la
différence de cycle de vie :

```sql
CREATE TABLE transactions_managed (
  id_transaction BIGINT,
  id_client INT,
  date_transaction DATE,
  type_transaction STRING,
  montant DECIMAL(12,2),
  canal STRING,
  statut STRING
)
STORED AS ORC;

INSERT OVERWRITE TABLE transactions_managed
SELECT * FROM transactions_ext;
SELECT COUNT(*) FROM transactions_managed;
DESCRIBE FORMATTED transactions_managed;

CREATE EXTERNAL TABLE test_externe
LIKE transactions_ext
LOCATION '/tmp/tp_hive/raw/transactions';
ALTER TABLE test_externe
SET TBLPROPERTIES ('external.table.purge'='false');
DROP TABLE test_externe;
```

Après la suppression de `test_externe`, vérifier que les fichiers sources sont
toujours présents :

```powershell
docker exec namenode hdfs dfs -ls /tmp/tp_hive/raw/transactions
```

Créer la table externe des clients et charger le fichier depuis le répertoire
HDFS de staging :

```sql
CREATE EXTERNAL TABLE clients (
  id_client INT,
  nom STRING,
  ville STRING,
  segment STRING
)
ROW FORMAT DELIMITED
FIELDS TERMINATED BY ','
STORED AS TEXTFILE
LOCATION '/tmp/tp_hive/raw/clients';

LOAD DATA INPATH '/tmp/tp_hive/staging/clients.csv'
INTO TABLE clients;
SELECT * FROM clients LIMIT 10;
SELECT COUNT(*) FROM clients;
```

Résultat attendu : `10000` clients. Vérifier le déplacement du fichier :

```powershell
docker exec namenode hdfs dfs -ls /tmp/tp_hive/staging
docker exec namenode hdfs dfs -ls /tmp/tp_hive/raw/clients
```

### Requêtes d'analyse

Dans Beeline, exécuter les requêtes de sélection, de filtrage et d'agrégation :

```sql
SELECT id_transaction, type_transaction, montant
FROM transactions_ext
LIMIT 10;

SELECT *
FROM transactions_ext
WHERE montant > 10000 AND statut = 'VALIDEE'
LIMIT 20;

SELECT *
FROM transactions_ext
WHERE date_transaction >= '2026-01-01'
  AND date_transaction < '2026-02-01'
LIMIT 20;

SELECT COUNT(*) AS nombre_transactions,
       SUM(montant) AS montant_total,
       ROUND(AVG(montant), 2) AS montant_moyen,
       MIN(montant) AS montant_minimum,
       MAX(montant) AS montant_maximum
FROM transactions_ext
WHERE statut = 'VALIDEE';

SELECT type_transaction, COUNT(*) AS nombre_transactions,
       SUM(montant) AS montant_total
FROM transactions_ext
WHERE statut = 'VALIDEE'
GROUP BY type_transaction;

SELECT canal, COUNT(*) AS nombre_transactions
FROM transactions_ext
GROUP BY canal
ORDER BY nombre_transactions DESC;

SELECT id_client, SUM(montant) AS montant_total
FROM transactions_ext
WHERE statut = 'VALIDEE'
GROUP BY id_client
HAVING SUM(montant) > 2000000
ORDER BY montant_total DESC;

SELECT COUNT(*) AS total_transactions,
       SUM(CASE WHEN statut = 'REJETEE' THEN 1 ELSE 0 END) AS nombre_rejetees,
       ROUND(100.0 * SUM(CASE WHEN statut = 'REJETEE' THEN 1 ELSE 0 END)
             / COUNT(*), 2) AS taux_rejet
FROM transactions_ext;

SELECT c.ville, COUNT(*) AS nombre_transactions,
       SUM(t.montant) AS montant_total
FROM transactions_ext t
JOIN clients c ON t.id_client = c.id_client
WHERE t.statut = 'VALIDEE'
GROUP BY c.ville
ORDER BY montant_total DESC;

SELECT c.id_client, c.nom, c.ville,
       COUNT(*) AS nombre_transactions,
       SUM(t.montant) AS montant_total
FROM transactions_ext t
JOIN clients c ON t.id_client = c.id_client
WHERE t.statut = 'VALIDEE'
GROUP BY c.id_client, c.nom, c.ville
ORDER BY montant_total DESC
LIMIT 10;

SELECT SUBSTR(CAST(date_transaction AS STRING), 1, 7) AS mois,
       COUNT(*) AS nombre_transactions,
       SUM(montant) AS montant_total
FROM transactions_ext
WHERE statut = 'VALIDEE'
GROUP BY SUBSTR(CAST(date_transaction AS STRING), 1, 7)
ORDER BY mois;

CREATE TABLE synthese_transactions
STORED AS ORC
AS
SELECT type_transaction, COUNT(*) AS nombre_transactions,
       SUM(montant) AS montant_total, AVG(montant) AS montant_moyen
FROM transactions_ext
WHERE statut = 'VALIDEE'
GROUP BY type_transaction;
SELECT * FROM synthese_transactions;
```

Pour voir le plan et l'exécution distribuée, lancer dans Beeline :

```sql
EXPLAIN
SELECT type_transaction, SUM(montant)
FROM transactions_ext
WHERE statut = 'VALIDEE'
GROUP BY type_transaction;

SELECT type_transaction, SUM(montant)
FROM transactions_ext
WHERE statut = 'VALIDEE'
GROUP BY type_transaction;
```

Dans un second terminal PowerShell :

```powershell
docker exec namenode yarn application -list -appStates ALL
```

### Formats, partitionnement et bucketing

Créer une table Parquet et comparer les résultats avec les tables TEXTFILE et
ORC :

```sql
CREATE EXTERNAL TABLE transactions_parquet (
  id_transaction BIGINT,
  id_client INT,
  date_transaction DATE,
  type_transaction STRING,
  montant DECIMAL(12,2),
  canal STRING,
  statut STRING
)
STORED AS PARQUET
LOCATION '/tmp/tp_hive/processed/parquet';

INSERT OVERWRITE TABLE transactions_parquet
SELECT * FROM transactions_ext;
SELECT COUNT(*) FROM transactions_parquet;

SELECT type_transaction, SUM(montant)
FROM transactions_ext
WHERE statut = 'VALIDEE'
GROUP BY type_transaction;
SELECT type_transaction, SUM(montant)
FROM transactions_managed
WHERE statut = 'VALIDEE'
GROUP BY type_transaction;
SELECT type_transaction, SUM(montant)
FROM transactions_parquet
WHERE statut = 'VALIDEE'
GROUP BY type_transaction;

DESCRIBE FORMATTED transactions_ext;
DESCRIBE FORMATTED transactions_managed;
DESCRIBE FORMATTED transactions_parquet;
```

Reprendre les `Location` affichées pour comparer les tailles :

```powershell
docker exec namenode hdfs dfs -du -s -h /tmp/tp_hive/raw/transactions
docker exec namenode hdfs dfs -du -s -h /tmp/tp_hive/processed/parquet
```

Créer une table partitionnée par mois, l'alimenter et vérifier le partition
pruning avec `EXPLAIN` :

```sql
CREATE EXTERNAL TABLE transactions_partitionnees (
  id_transaction BIGINT,
  id_client INT,
  date_transaction DATE,
  type_transaction STRING,
  montant DECIMAL(12,2),
  canal STRING,
  statut STRING
)
PARTITIONED BY (mois STRING)
STORED AS ORC
LOCATION '/tmp/tp_hive/processed/partitionnees';

SET hive.exec.dynamic.partition=true;
SET hive.exec.dynamic.partition.mode=nonstrict;
INSERT OVERWRITE TABLE transactions_partitionnees
PARTITION (mois)
SELECT id_transaction, id_client, date_transaction, type_transaction,
       montant, canal, statut,
       SUBSTR(CAST(date_transaction AS STRING), 1, 7)
FROM transactions_ext;
SHOW PARTITIONS transactions_partitionnees;

SELECT SUM(montant)
FROM transactions_partitionnees
WHERE mois = '2026-02' AND statut = 'VALIDEE';

EXPLAIN
SELECT SUM(montant)
FROM transactions_managed
WHERE date_transaction >= '2026-02-01'
  AND date_transaction < '2026-03-01'
  AND statut = 'VALIDEE';
EXPLAIN
SELECT SUM(montant)
FROM transactions_partitionnees
WHERE mois = '2026-02' AND statut = 'VALIDEE';
```

Créer et charger les tables bucketisée, bucketisée/triée, puis partitionnée et
bucketisée :

```sql
CREATE EXTERNAL TABLE transactions_bucketed (
  id_transaction BIGINT, id_client INT, date_transaction DATE,
  type_transaction STRING, montant DECIMAL(12,2), canal STRING, statut STRING
)
CLUSTERED BY (id_client) INTO 8 BUCKETS
STORED AS ORC
LOCATION '/tmp/tp_hive/processed/bucketed';

INSERT OVERWRITE TABLE transactions_bucketed
SELECT * FROM transactions_ext;
SELECT COUNT(*) FROM transactions_bucketed;
DESCRIBE FORMATTED transactions_bucketed;
SELECT INPUT__FILE__NAME AS fichier, COUNT(*) AS nombre_transactions
FROM transactions_bucketed
GROUP BY INPUT__FILE__NAME;

CREATE EXTERNAL TABLE transactions_bucketed_sorted (
  id_transaction BIGINT, id_client INT, date_transaction DATE,
  type_transaction STRING, montant DECIMAL(12,2), canal STRING, statut STRING
)
CLUSTERED BY (id_client)
SORTED BY (id_client ASC, date_transaction ASC)
INTO 8 BUCKETS
STORED AS ORC
LOCATION '/tmp/tp_hive/processed/bucketed_sorted';
INSERT OVERWRITE TABLE transactions_bucketed_sorted
SELECT * FROM transactions_ext;

CREATE EXTERNAL TABLE transactions_partition_bucket (
  id_transaction BIGINT, id_client INT, date_transaction DATE,
  type_transaction STRING, montant DECIMAL(12,2), canal STRING, statut STRING
)
PARTITIONED BY (mois STRING)
CLUSTERED BY (id_client)
SORTED BY (id_client ASC)
INTO 8 BUCKETS
STORED AS ORC
LOCATION '/tmp/tp_hive/processed/partition_bucket';

INSERT OVERWRITE TABLE transactions_partition_bucket
PARTITION (mois)
SELECT id_transaction, id_client, date_transaction, type_transaction,
       montant, canal, statut,
       SUBSTR(CAST(date_transaction AS STRING), 1, 7)
FROM transactions_ext;
SHOW PARTITIONS transactions_partition_bucket;
SELECT COUNT(*) FROM transactions_partition_bucket;
```

Exemples de filtrage, `TABLESAMPLE`, distribution et tri :

```sql
SELECT id_client, COUNT(*) AS nombre_transactions,
       SUM(montant) AS montant_total
FROM transactions_partition_bucket
WHERE mois = '2026-02' AND id_client = 100 AND statut = 'VALIDEE'
GROUP BY id_client;

SELECT COUNT(*) AS nombre_transactions,
       ROUND(AVG(montant), 2) AS montant_moyen
FROM transactions_bucketed
TABLESAMPLE (BUCKET 1 OUT OF 8 ON id_client)
WHERE statut = 'VALIDEE';

SET mapreduce.job.reduces=2;
SET hive.tez.auto.reducer.parallelism=false;

INSERT OVERWRITE DIRECTORY '/tmp/tp_hive/tri/ordre_global'
ROW FORMAT DELIMITED FIELDS TERMINATED BY ','
STORED AS TEXTFILE
SELECT id_client, id_transaction, montant
FROM transactions_ext
WHERE id_client <= 100
ORDER BY montant DESC;

INSERT OVERWRITE DIRECTORY '/tmp/tp_hive/tri/distribution_tri'
ROW FORMAT DELIMITED FIELDS TERMINATED BY ','
STORED AS TEXTFILE
SELECT id_client, id_transaction, montant
FROM transactions_ext
WHERE id_client <= 100
DISTRIBUTE BY id_client
SORT BY id_client ASC, montant DESC;

INSERT OVERWRITE DIRECTORY '/tmp/tp_hive/tri/cluster'
ROW FORMAT DELIMITED FIELDS TERMINATED BY ','
STORED AS TEXTFILE
SELECT id_client, id_transaction, montant
FROM transactions_ext
WHERE id_client <= 100
CLUSTER BY id_client;

RESET mapreduce.job.reduces;
RESET hive.tez.auto.reducer.parallelism;
```

Après création des répertoires de sortie, inspecter les fichiers HDFS :

```powershell
docker exec namenode hdfs dfs -ls -R /tmp/tp_hive/processed
docker exec namenode hdfs dfs -ls -R /tmp/tp_hive/tri
```

### Partitions de test, schéma, types complexes et vue

Ces commandes créent des objets de test séparés des tables bancaires principales :

```sql
CREATE EXTERNAL TABLE test_partitions (
  id_transaction BIGINT,
  montant DECIMAL(12,2)
)
PARTITIONED BY (mois STRING)
STORED AS TEXTFILE
LOCATION '/tmp/tp_hive/tests/partitions'
TBLPROPERTIES ('external.table.purge'='false');

ALTER TABLE test_partitions ADD IF NOT EXISTS PARTITION (mois='2026-01');
SHOW PARTITIONS test_partitions;
```

Créer le répertoire et une ligne de test dans HDFS depuis PowerShell :

```powershell
docker exec namenode hdfs dfs -mkdir -p /tmp/tp_hive/tests/partitions/mois=2026-02
docker exec namenode bash -lc "printf '1\t500.00\n' | hdfs dfs -put -f - /tmp/tp_hive/tests/partitions/mois=2026-02/test.tsv"
```

Puis, dans Beeline :

```sql
SHOW PARTITIONS test_partitions;
MSCK REPAIR TABLE test_partitions;
SHOW PARTITIONS test_partitions;
SELECT * FROM test_partitions;
ALTER TABLE test_partitions DROP IF EXISTS PARTITION (mois='2026-02');
```

La partition de test est externe et configurée pour ne pas purger les fichiers.
Vérifier après sa suppression qu'ils existent toujours avant tout nettoyage.

```sql
CREATE TABLE transactions_schema_test
STORED AS ORC AS
SELECT id_transaction, id_client, montant
FROM transactions_ext
WHERE id_transaction <= 10;
ALTER TABLE transactions_schema_test
ADD COLUMNS (devise STRING COMMENT 'Devise du montant');
DESCRIBE transactions_schema_test;
SELECT * FROM transactions_schema_test;
ALTER TABLE transactions_schema_test
CHANGE COLUMN devise code_devise STRING;
ALTER TABLE transactions_schema_test
RENAME TO transactions_schema_archive;
DROP TABLE transactions_schema_archive;

CREATE TABLE transactions_complexes (
  id_transaction BIGINT,
  caracteristiques ARRAY<STRING>,
  attributs MAP<STRING,STRING>,
  details STRUCT<id_client:INT,montant:DECIMAL(12,2)>
)
STORED AS ORC;
INSERT OVERWRITE TABLE transactions_complexes
SELECT id_transaction,
       ARRAY(type_transaction, canal),
       MAP('statut', statut, 'canal', canal),
       NAMED_STRUCT('id_client', id_client, 'montant', montant)
FROM transactions_ext
WHERE id_transaction <= 10;
SELECT id_transaction, caracteristiques[0], caracteristiques[1],
       attributs['statut'], details.id_client, details.montant
FROM transactions_complexes;

SELECT t.id_transaction, element
FROM transactions_complexes t
LATERAL VIEW EXPLODE(t.caracteristiques) e AS element;

CREATE VIEW transactions_validees AS
SELECT id_transaction, id_client, date_transaction,
       type_transaction, montant, canal
FROM transactions_ext
WHERE statut = 'VALIDEE';
SELECT type_transaction, COUNT(*) AS nombre, SUM(montant) AS montant_total
FROM transactions_validees
GROUP BY type_transaction;
DROP VIEW transactions_validees;
```

## 5. Cas MovieLens — préparation et démarrage

Le cas MovieLens est un travail autonome dans l'énoncé; le README ne fournit
pas ses réponses analytiques. Dans un terminal PowerShell depuis la racine du
dépôt, préparer les fichiers séparés par `::` en TSV UTF-8 sans modifier les
`.dat` d'origine :

```powershell
@'
from pathlib import Path

base = Path("tp6-hive-v2/ml-1m")
for name in ("ratings", "movies", "users"):
    with (base / f"{name}.dat").open(encoding="latin-1") as source, \
         (base / f"{name}.tsv").open("w", encoding="utf-8", newline="\n") as target:
        for line in source:
            target.write("\t".join(line.rstrip("\r\n").split("::")) + "\n")
'@ | python -
```

Dans le terminal PowerShell utilisé pour les commandes Docker, depuis la
racine du dépôt, se placer dans `hadoop-cluster` puis transférer les TSV dans
HDFS :

```powershell
Set-Location .\hadoop-cluster
docker exec namenode hdfs dfs -mkdir -p /tmp/tp_hive/movielens/raw/ratings /tmp/tp_hive/movielens/raw/movies /tmp/tp_hive/movielens/raw/users
docker cp ..\tp6-hive-v2\ml-1m\ratings.tsv namenode:/tmp/ratings.tsv
docker cp ..\tp6-hive-v2\ml-1m\movies.tsv namenode:/tmp/movies.tsv
docker cp ..\tp6-hive-v2\ml-1m\users.tsv namenode:/tmp/users.tsv
docker exec namenode hdfs dfs -put /tmp/ratings.tsv /tmp/tp_hive/movielens/raw/ratings/
docker exec namenode hdfs dfs -put /tmp/movies.tsv /tmp/tp_hive/movielens/raw/movies/
docker exec namenode hdfs dfs -put /tmp/users.tsv /tmp/tp_hive/movielens/raw/users/
```

Dans Beeline, créer les tables externes puis la table ORC gérée :

```sql
CREATE DATABASE IF NOT EXISTS movielens_db;
USE movielens_db;

CREATE EXTERNAL TABLE ratings_ext (
  user_id INT, movie_id INT, rating INT, timestamp_rating BIGINT
)
ROW FORMAT DELIMITED FIELDS TERMINATED BY '\t'
STORED AS TEXTFILE
LOCATION '/tmp/tp_hive/movielens/raw/ratings';

CREATE EXTERNAL TABLE movies_ext (
  movie_id INT, title STRING, genres STRING
)
ROW FORMAT DELIMITED FIELDS TERMINATED BY '\t'
STORED AS TEXTFILE
LOCATION '/tmp/tp_hive/movielens/raw/movies';

CREATE EXTERNAL TABLE users_ext (
  user_id INT, gender STRING, age INT, occupation INT, zip_code STRING
)
ROW FORMAT DELIMITED FIELDS TERMINATED BY '\t'
STORED AS TEXTFILE
LOCATION '/tmp/tp_hive/movielens/raw/users';

CREATE TABLE ratings_orc
STORED AS ORC
AS SELECT user_id, movie_id, rating, timestamp_rating
FROM ratings_ext;

SHOW TABLES;
SELECT COUNT(*) FROM ratings_ext;
SELECT COUNT(*) FROM movies_ext;
SELECT COUNT(*) FROM users_ext;
DESCRIBE FORMATTED ratings_orc;
```

Poursuivre les 36 tâches MovieLens de l'énoncé : analyses des notes, films,
utilisateurs et genres; `EXPLAIN` et observation YARN; comparaison TEXTFILE,
ORC et Parquet; partitionnement par année; bucketing; `DISTRIBUTE BY`,
`SORT BY`, `CLUSTER BY`, `TABLESAMPLE`; gestion de partitions, types complexes
et vue facultative.

## 6. Arrêter les services

Depuis `hadoop-cluster`, arrêter les services sans supprimer les volumes ou les
répertoires HDFS persistants :

```powershell
docker compose -f compose.yaml -f compose.datanode3.yaml -f ..\tp4-mapreduce-yarn\compose.yarn.yaml -f ..\tp5-hive\compose.yaml down
```

Ne pas ajouter `-v` si le Metastore doit être conservé. Pour reprendre le TP,
vérifier le contenu de HDFS avant de relancer les commandes d'ingestion
initiale.
