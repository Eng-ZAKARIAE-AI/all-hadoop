Université Mohammed 1er  
École Nationale de l’Intelligence 
Artificielle et du Digitale - Berkane 
TP6 - Apache Hive : stockage, interrogation et analyse des données massives 
Module Ingénierie Big Data 
Par : Pr. ALAMI Nabil         
1. Présentation du TP 
Année Universitaire : 2026/2027 
Le TP reprend le cluster Hadoop des travaux pratiques précédents, avec trois DataNodes et les 
services YARN. Il repose sur deux études de cas : une analyse bancaire guidée et une analyse de 
données MovieLens à réaliser en autonomie. 
1.1. Objectifs pédagogiques 
• Utiliser Apache Hive dans un environnement Hadoop. 
• Comprendre la correspondance entre tables Hive et fichiers HDFS. 
• Créer des bases et manipuler les tables gérées et externes. 
• Charger et interroger les données avec HiveQL. 
• Réaliser des filtres, agrégations, tris et jointures. 
• Comprendre l’exécution d’une requête et son plan. 
• Manipuler TEXTFILE, ORC et Parquet. 
• Créer et exploiter une table partitionnée. 
• Créer et exploiter une table bucketisée, avec ou sans tri interne. 
• Combiner partitionnement et bucketing ; comparer leurs plans d’exécution. 
• Utiliser ORDER BY, SORT BY, DISTRIBUTE BY, CLUSTER BY et TABLESAMPLE. 
• Gérer le schéma, les partitions, les types complexes et les vues logiques. 
• Produire des indicateurs répondant à une problématique métier. 
2. Préparation de l’environnement de travail 
2.1. Architecture de l’environnement 
Figure 1 — Architecture logique du cluster. DataNodes et NodeManagers peuvent être dans des 
conteneurs distincts. 
2.2. Démarrage du cluster Hadoop 
Reprendre l’environnement utilisé dans le TP MapReduce et YARN. 
cd ~/bigdata/tp2-hadoop 
docker compose \ -f compose.yaml \ -f compose.tp4-yarn.yaml \ --profile extension up -d 
docker ps 
Depuis un conteneur disposant du client Hadoop, vérifier HDFS et YARN : 
hdfs dfsadmin -report 
yarn node -list 
Vérifier la présence des trois DataNodes et des NodeManagers prévus dans le fichier Compose du 
TP4 (deux ou trois selon la configuration effectivement déployée). 
2.3. Accès à Apache Hive 
HiveServer2, le Metastore et le moteur Tez doivent être préalablement installés, configurés et 
démarrés. Si le port 10000 est exposé localement, se connecter avec Beeline : 
beeline -u "jdbc:hive2://localhost:10000/default" 
SHOW DATABASES; 
SELECT 1; 
SET hive.execution.engine; 
La dernière commande identifie le moteur configuré. Dans ce TP, Apache Tez est privilégié. Les 
commandes Bash/HDFS s’exécutent dans le terminal Linux disposant du client Hadoop ; les 
instructions HiveQL s’exécutent dans Beeline. 
3. Cas d’utilisation 1 — Analyse des transactions bancaires 
3.1. Contexte et problématique 
Une banque possédant plusieurs agences au Maroc souhaite analyser les transactions collectées 
quotidiennement et stockées dans HDFS. La direction souhaite connaître le volume global, les 
montants par ville de rattachement, les types de transactions les plus utilisés, le taux de rejet, les 
clients les plus actifs en montant et l’évolution mensuelle. 
Figure 2 — Chaîne d’analyse des données bancaires. 
3.2. Jeux de données et modèle de données 
Deux fichiers CSV sans en-tête seront utilisés. Les montants sont exprimés en dirhams. 
3.2.1. Fichier clients.csv 
Colonne 
Type Hive 
Description 
id_client 
INT 
Identifiant du client 
nom 
STRING 
Nom du client 
ville 
STRING 
Ville de rattachement 
segment 
STRING 
Particulier, professionnel ou entreprise 
1,Ahmed,Oujda,PARTICULIER 
2,Said,Casablanca,ENTREPRISE 
3,Jamal,Rabat,PROFESSIONNEL 
4,Youssef,Berkane,PARTICULIER 
3.2.2. Fichier transactions.csv 
Colonne 
Type Hive 
Description 
id_transaction 
BIGINT 
Identifiant de la transaction 
id_client 
INT 
Identifiant du client 
date_transaction 
DATE 
Date de transaction 
type_transaction 
STRING 
montant 
Retrait, dépôt, virement ou paiement 
DECIMAL(12,2) 
Montant en dirhams 
canal 
STRING 
Mobile, agence, web ou GAB 
statut 
STRING 
Validée ou rejetée 
 
 
1,1,2026-01-10,RETRAIT,500.00,GAB,VALIDEE 
2,2,2026-01-11,VIREMENT,2500.00,WEB,VALIDEE 
3,3,2026-02-12,PAIEMENT,750.00,MOBILE,REJETEE 
4,4,2026-03-15,DEPOT,3000.00,AGENCE,VALIDEE 
3.2.3. Modèle de données 
 
Figure 3 — Relation logique entre les clients et les transactions. 
Un client peut effectuer plusieurs transactions. La jointure se fait sur id_client. Cette relation 
logique n’implique pas un contrôle automatique de l’intégrité référentielle par Hive. 
3.3. Génération des jeux de données 
Pour éviter d’utiliser des données bancaires confidentielles, générer 10 000 clients et 1 000 000 de 
transactions synthétiques. 
mkdir -p ~/bigdata/tp-hive 
cd ~/bigdata/tp-hive 
Créer le fichier generate_data.py : 
import random 
from datetime import date, timedelta 
 
random.seed(42) 
NB_CLIENTS = 10000 
NB_TRANSACTIONS = 1000000 
 
villes = ["Oujda", "Berkane", "Casablanca", 
          "Rabat", "Fes", "Tanger", "Marrakech"] 
segments = ["PARTICULIER", "PROFESSIONNEL", "ENTREPRISE"] 
types = ["RETRAIT", "DEPOT", "VIREMENT", "PAIEMENT"] 
canaux = ["MOBILE", "WEB", "AGENCE", "GAB"] 
 
# Génération des clients 
with open("clients.csv", "w") as f: 
    for i in range(1, NB_CLIENTS + 1): 
        ville = random.choice(villes) 
        segment = random.choice(segments) 
        f.write(f"{i},Client_{i},{ville},{segment}\n") 
 
# Génération des transactions 
with open("transactions.csv", "w") as f: 
    for i in range(1, NB_TRANSACTIONS + 1): 
        client = random.randint(1, NB_CLIENTS) 
        jour = date(2026, 1, 1) + timedelta( 
            days=random.randint(0, 89) 
        ) 
        type_t = random.choice(types) 
        montant = random.randint(1000, 5000000) / 100 
        canal = random.choice(canaux) 
        statut = random.choices( 
 
            ["VALIDEE", "REJETEE"], weights=[95, 5] 
        )[0] 
        f.write( 
            f"{i},{client},{jour},{type_t}," 
            f"{montant:.2f},{canal},{statut}\n" 
        ) 
 
print("Génération des données terminée.") 
Exécuter le programme puis vérifier les fichiers : 
python3 generate_data.py 
ls -lh *.csv 
head -n 5 clients.csv 
head -n 5 transactions.csv 
wc -l *.csv 
Fichier Nombre de lignes attendu 
clients.csv 10 000 
transactions.csv 1 000 000 
Total 1 010 000  
Le nombre de transactions peut être adapté aux ressources des machines des étudiants. 
3.4. Modèle de données et création des tables Hive 
3.4.1. Étape 1 — Ingestion dans HDFS 
hdfs dfs -mkdir -p /tmp/tp_hive/raw/transactions 
hdfs dfs -mkdir -p /tmp/tp_hive/staging 
 
hdfs dfs -put transactions.csv \ 
    /tmp/tp_hive/raw/transactions/ 
hdfs dfs -put clients.csv \ 
    /tmp/tp_hive/staging/ 
 
hdfs dfs -ls -R /tmp/tp_hive 
hdfs dfs -du -h /tmp/tp_hive/raw/transactions 
Si le client Hadoop est installé localement, exécuter directement ces commandes depuis le 
répertoire contenant les fichiers CSV. Si le client est dans un conteneur, copier d’abord les fichiers 
ou utiliser un montage partagé. Les données sont maintenant présentes dans HDFS, mais aucune 
table Hive n’a été créée. 
3.4.2. Étape 2 — Création d’une base de données 
CREATE DATABASE IF NOT EXISTS banque_db; 
USE banque_db; 
SHOW DATABASES; 
DESCRIBE DATABASE EXTENDED banque_db; 
La base de données constitue un espace logique pour les tables relatives à l’activité bancaire. 
 
3.4.3. Étape 3 — Création d’une table externe 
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
Instruction Rôle 
CREATE EXTERNAL TABLE Créer une table externe 
BIGINT, INT, STRING, DATE Définir les types des colonnes 
DECIMAL(12,2) Représenter précisément les montants 
ROW FORMAT DELIMITED Lire les lignes délimitées 
FIELDS TERMINATED BY ',' Utiliser la virgule comme séparateur 
STORED AS TEXTFILE Définir le format physique 
LOCATION Indiquer le répertoire HDFS  
Vérifier la création, les métadonnées et le contenu : 
SHOW TABLES; 
DESCRIBE transactions_ext; 
DESCRIBE FORMATTED transactions_ext; 
SELECT * FROM transactions_ext LIMIT 10; 
SELECT COUNT(*) FROM transactions_ext; 
Résultat attendu : 1 000 000 transactions. LOAD DATA n’est pas nécessaire ici : Hive accède aux 
fichiers déjà présents à l’emplacement LOCATION. 
3.4.4. Étape 4 — Création d’une table gérée 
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
Alimenter la table avec les données de la table externe, puis vérifier le résultat : 
INSERT INTO TABLE transactions_managed 
SELECT * 
FROM transactions_ext; 
 
SELECT COUNT(*) FROM transactions_managed; 
DESCRIBE FORMATTED transactions_managed; 
Observer les informations Table Type, Location et InputFormat. 
 
3.4.5. Étape 5 — Comparaison des deux types de tables 
Caractéristique Table gérée Table externe 
Métadonnées dans le Metastore Oui Oui 
Données dans HDFS dans ce TP Oui Oui 
Cycle de vie des données Géré par Hive Indépendant, par défaut 
Répertoire Warehouse par défaut Emplacement indiqué ici 
DROP TABLE Supprime métadonnées et 
données 
Conserve normalement les 
fichiers  
Certaines propriétés, notamment external.table.purge, modifient le comportement de suppression 
des tables externes. 
Manipulation : créer une table externe de test pointant vers les mêmes données, puis la supprimer. 
CREATE EXTERNAL TABLE test_externe 
LIKE transactions_ext 
LOCATION '/tmp/tp_hive/raw/transactions'; 
 
ALTER TABLE test_externe 
SET TBLPROPERTIES ('external.table.purge'='false'); 
 
DROP TABLE test_externe; 
hdfs dfs -ls /tmp/tp_hive/raw/transactions 
Le fichier transactions.csv doit toujours être présent. Question : quel serait le comportement de 
DROP TABLE sur une table gérée ? 
3.5. Chargement et manipulation des données 
3.5.1. Étape 6 — Création de la table des clients 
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
Résultat attendu : 10 000 clients. Vérifier les répertoires dans HDFS : 
hdfs dfs -ls /tmp/tp_hive/staging 
hdfs dfs -ls /tmp/tp_hive/raw/clients 
Dans cette manipulation, LOAD DATA INPATH déplace normalement le fichier HDFS vers le 
répertoire de la table. 
 
3.5.2. Étape 7 — Synthèse des méthodes d’alimentation 
Méthode Utilisation 
LOCATION Référencer des fichiers existants 
LOAD DATA Charger des fichiers 
INSERT INTO Ajouter le résultat d’une requête 
INSERT OVERWRITE Remplacer le contenu d’une table ou partition compatible 
CREATE TABLE AS SELECT Créer et alimenter une table en une seule instruction  
3.6. HiveQL et analyse des données 
Exploiter transactions_ext et clients pour répondre aux besoins de la banque. 
3.6.1. Étape 8 — Sélection et projection 
SELECT * 
FROM transactions_ext 
LIMIT 10; 
 
SELECT id_transaction, type_transaction, montant 
FROM transactions_ext 
LIMIT 10; 
3.6.2. Étape 9 — Filtrage des transactions 
Afficher les transactions validées de montant supérieur à 10 000 DH, puis celles de janvier 2026. 
SELECT * 
FROM transactions_ext 
WHERE montant > 10000 
  AND statut = 'VALIDEE' 
LIMIT 20; 
 
SELECT * 
FROM transactions_ext 
WHERE date_transaction >= '2026-01-01' 
  AND date_transaction < '2026-02-01' 
LIMIT 20; 
3.6.3. Étape 10 — Fonctions d’agrégation 
Calculer les indicateurs financiers des transactions validées. 
SELECT 
    COUNT(*) AS nombre_transactions, 
    SUM(montant) AS montant_total, 
    ROUND(AVG(montant), 2) AS montant_moyen, 
    MIN(montant) AS montant_minimum, 
    MAX(montant) AS montant_maximum 
FROM transactions_ext 
WHERE statut = 'VALIDEE'; 
Interpréter chacun des indicateurs obtenus. 
3.6.4. Étape 11 — Regroupement avec GROUP BY 
Calculer le nombre et le montant total des transactions validées par type, puis le nombre de 
transactions par canal. 
 
SELECT 
    type_transaction, 
    COUNT(*) AS nombre_transactions, 
    SUM(montant) AS montant_total 
FROM transactions_ext 
WHERE statut = 'VALIDEE' 
GROUP BY type_transaction; 
 
SELECT 
    canal, 
    COUNT(*) AS nombre_transactions 
FROM transactions_ext 
GROUP BY canal 
ORDER BY nombre_transactions DESC; 
Identifier les services et les canaux les plus utilisés. 
3.6.5. Étape 12 — Filtrage des groupes avec HAVING 
Identifier les clients dont le montant cumulé des transactions validées dépasse 2 000 000 DH. 
SELECT 
    id_client, 
    SUM(montant) AS montant_total 
FROM transactions_ext 
WHERE statut = 'VALIDEE' 
GROUP BY id_client 
HAVING SUM(montant) > 2000000 
ORDER BY montant_total DESC; 
Clause Rôle 
WHERE Filtrer les lignes avant regroupement 
GROUP BY Regrouper les lignes 
HAVING Filtrer les groupes obtenus  
3.6.6. Étape 13 — Taux de transactions rejetées 
SELECT 
    COUNT(*) AS total_transactions, 
    SUM(CASE WHEN statut = 'REJETEE' 
             THEN 1 ELSE 0 END) AS nombre_rejetees, 
    ROUND(100.0 * SUM( 
        CASE WHEN statut = 'REJETEE' 
             THEN 1 ELSE 0 END 
    ) / COUNT(*), 2) AS taux_rejet 
FROM transactions_ext; 
Le taux obtenu devrait être proche de 5 %, compte tenu de la distribution du générateur. 
3.6.7. Étape 14 — Jointure entre les tables 
Déterminer le montant total des transactions validées par ville de rattachement des clients. 
 
SELECT 
    c.ville, 
    COUNT(*) AS nombre_transactions, 
    SUM(t.montant) AS montant_total 
FROM transactions_ext t 
JOIN clients c 
    ON t.id_client = c.id_client 
WHERE t.statut = 'VALIDEE' 
GROUP BY c.ville 
ORDER BY montant_total DESC; 
Illustration : trois transactions (client 1 : 500 et 1 500 DH ; client 2 : 2 500 DH) sont associées aux 
villes des clients (1 : Oujda ; 2 : Casablanca). La jointure et l’agrégation produisent Oujda : 2 000 
DH et Casablanca : 2 500 DH. 
3.6.8. Étape 15 — Dix clients les plus actifs 
SELECT 
    c.id_client, 
    c.nom, 
    c.ville, 
    COUNT(*) AS nombre_transactions, 
    SUM(t.montant) AS montant_total 
FROM transactions_ext t 
JOIN clients c 
    ON t.id_client = c.id_client 
WHERE t.statut = 'VALIDEE' 
GROUP BY c.id_client, c.nom, c.ville 
ORDER BY montant_total DESC 
LIMIT 10; 
3.6.9. Étape 16 — Analyse de l’évolution mensuelle 
SELECT 
    SUBSTR(CAST(date_transaction AS STRING), 1, 7) AS mois, 
    COUNT(*) AS nombre_transactions, 
    SUM(montant) AS montant_total 
FROM transactions_ext 
WHERE statut = 'VALIDEE' 
GROUP BY SUBSTR(CAST(date_transaction AS STRING), 1, 7) 
ORDER BY mois; 
La requête doit produire trois groupes : janvier, février et mars 2026. 
3.6.10. Étape 17 — Création d’une table de synthèse 
Enregistrer les indicateurs par type de transaction dans une nouvelle table. 
CREATE TABLE synthese_transactions 
STORED AS ORC 
AS 
SELECT 
    type_transaction, 
    COUNT(*) AS nombre_transactions, 
    SUM(montant) AS montant_total, 
    AVG(montant) AS montant_moyen 
FROM transactions_ext 
WHERE statut = 'VALIDEE' 
GROUP BY type_transaction; 
 
SELECT * FROM synthese_transactions; 
Cette manipulation illustre Create Table As Select (CTAS), utile dans les traitements analytiques et 
les processus ETL. 
3.7. Exécution des requêtes HiveQL 
3.7.1. Étape 18 — Processus d’exécution 
Relier l’exécution des requêtes aux concepts de traitements distribués étudiés dans MapReduce et 
YARN. 
Figure 4 — Étapes simplifiées de l’exécution d’une requête. 
3.7.2. Étape 19 — Plan d’exécution avec EXPLAIN 
EXPLAIN 
SELECT 
type_transaction, 
SUM(montant) 
FROM transactions_ext 
WHERE statut = 'VALIDEE' 
GROUP BY type_transaction; 
Examiner le plan et identifier les opérateurs suivants lorsqu’ils apparaissent : 
Opérateur 
Fonction 
TableScan 
Lecture des données 
Filter 
Select 
Filtrage 
Sélection des colonnes 
Group By 
Reduce Output 
Regroupement et agrégation 
Transmission vers une étape suivante 
EXPLAIN affiche le plan prévu sans exécuter normalement la requête elle-même. La structure 
exacte dépend du moteur et des optimisations. 
3.7.3. Étape 20 — Observation dans YARN 
SELECT 
type_transaction, 
SUM(montant) 
FROM transactions_ext 
WHERE statut = 'VALIDEE' 
GROUP BY type_transaction; 
Depuis un autre terminal : 
yarn application -list -appStates ALL 
Consulter également l’interface Web du ResourceManager (http://localhost:8088 si le port est 
exposé). Observer l’identifiant, l’état, le type, la durée et les ressources de l’application. 
Avec Tez, plusieurs requêtes peuvent réutiliser une même application YARN. Certaines requêtes 
simples ou optimisées ne nécessitent pas de traitement distribué. 
Questions de compréhension 
1. Quel est le rôle de Hive dans l’exécution de cette requête ? 
2. Quel est le rôle d’Apache Tez ? 
3. Quel est le rôle de YARN ? 
4. Pourquoi n’est-il plus nécessaire de développer les classes Mapper et Reducer ? 
5. Quelle est la différence entre une requête HiveQL et son plan d’exécution ? 
3.8. Formats de stockage 
3.8.1. Étape 21 — Présentation des formats 
Format 
Organisation 
Utilisation principale 
TEXTFILE 
Textuelle, par enregistrement 
Données brutes et importation 
ORC 
Binaire, orientée colonnes 
Analyse optimisée dans Hive 
Parquet 
Binaire, orientée colonnes 
Analyse et interopérabilité 
Avro 
Binaire, orientée enregistrements 
Échange et sérialisation 
Avro est présenté pour comparaison, mais ne sera pas manipulé dans ce TP. 
Exemple conceptuel d’organisation des données : 
TEXTFILE — par enregistrement 
1,Retrait,500 
ORC / Parquet — par colonne 
ID : 1, 2, 3 
2,Virement,2500 
3,Depot,1000 
Type : Retrait, Virement, Dépôt 
Montant : 500, 2500, 1000 
Cette représentation est simplifiée : ORC utilise des stripes et Parquet des row groups contenant des 
données organisées par colonnes. 
3.8.2. Étape 22 — Création de la table Parquet 
transactions_ext est au format TEXTFILE et transactions_managed au format ORC. Créer une 
troisième table au format Parquet. 
 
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
SELECT * 
FROM transactions_ext; 
 
SELECT COUNT(*) FROM transactions_parquet; 
DESCRIBE FORMATTED transactions_parquet; 
Important : STORED AS PARQUET ne convertit pas les fichiers CSV existants. La conversion est 
réalisée par INSERT ... SELECT. 
3.8.3. Étape 23 — Comparaison de l’espace de stockage 
Identifier les répertoires des trois tables : 
DESCRIBE FORMATTED transactions_ext; 
DESCRIBE FORMATTED transactions_managed; 
DESCRIBE FORMATTED transactions_parquet; 
Mesurer ensuite les tailles dans HDFS. Remplacer CHEMIN_TABLE_ORC par la Location 
observée (sans chevrons). 
# TEXTFILE 
hdfs dfs -du -s -h /tmp/tp_hive/raw/transactions 
 
# ORC : remplacer le chemin par la Location observée 
hdfs dfs -du -s -h CHEMIN_TABLE_ORC 
 
# Parquet 
hdfs dfs -du -s -h /tmp/tp_hive/processed/parquet 
Compléter le tableau avec les tailles logiques en Mo et les durées moyennes obtenues à l’étape 
suivante. 
Format Taille (Mo) Réduction (%) Durée (s) 
TEXTFILE  0  
ORC    
Parquet     
Taux de réduction par rapport à TEXTFILE : 
R = (Taille TEXTFILE − Taille du format) / Taille TEXTFILE × 100 
3.8.4. Étape 24 — Comparaison des performances 
Exécuter la même requête sur les trois formats, plusieurs fois dans des conditions similaires ; 
relever la durée moyenne. 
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
Questions de compréhension 
1. Quel format occupe le moins d’espace dans HDFS ? 
2. Quel format donne le meilleur temps d’exécution dans votre expérimentation ? 
3. Pourquoi les formats orientés colonnes sont-ils adaptés aux traitements analytiques ? 
4. Les résultats financiers sont-ils identiques pour les trois formats ? 
Sur un jeu de données modeste, le démarrage des tâches, les caches et la configuration peuvent 
fortement influencer les durées. Cette comparaison n’est pas un benchmark définitif. 
3.9. Partitionnement des tables 
3.9.1. Étape 25 — Création d’une table partitionnée 
Pour les analyses mensuelles, organiser les données selon le mois de réalisation des transactions. 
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
 
3.9.2. Étape 26 — Alimentation des partitions 
SET hive.exec.dynamic.partition=true; 
SET hive.exec.dynamic.partition.mode=nonstrict; 
 
INSERT OVERWRITE TABLE transactions_partitionnees 
PARTITION (mois) 
SELECT 
    id_transaction, 
    id_client, 
    date_transaction, 
    type_transaction, 
    montant, 
    canal, 
    statut, 
    SUBSTR(CAST(date_transaction AS STRING), 1, 7) 
FROM transactions_ext; 
 
SHOW PARTITIONS transactions_partitionnees; 
Résultat attendu : 
mois=2026-01 
mois=2026-02 
mois=2026-03 
hdfs dfs -ls \ 
    /tmp/tp_hive/processed/partitionnees 
 
Figure 5 — Organisation des répertoires HDFS par mois. 
3.9.3. Étape 27 — Exploitation d’une table partitionnée 
Calculer le montant total des transactions validées de février. 
SELECT SUM(montant) 
FROM transactions_partitionnees 
WHERE mois = '2026-02' 
  AND statut = 'VALIDEE'; 
Comparer les plans d’exécution de la requête équivalente sur les tables ORC non partitionnée et 
partitionnée. 
 
EXPLAIN 
SELECT SUM(montant) 
FROM transactions_managed 
WHERE date_transaction >= '2026-02-01' 
  AND date_transaction < '2026-03-01' 
  AND statut = 'VALIDEE'; 
 
EXPLAIN 
SELECT SUM(montant) 
FROM transactions_partitionnees 
WHERE mois = '2026-02' 
  AND statut = 'VALIDEE'; 
Table non partitionnée Table partitionnée 
Les données des mois sont mélangées dans les 
fichiers ; Hive applique le filtre. 
La partition février peut être sélectionnée ; les 
partitions janvier et mars sont écartées.  
Le filtre sur la colonne de partition permet le partition pruning. ORC non partitionné peut aussi 
bénéficier d’optimisations internes de lecture. Le partitionnement réduit la quantité de données 
susceptibles d’être lues lors d’une requête ciblant une période. 
3.9.4. Manipulation complémentaire — Gestion des partitions 
Créer une table de test indépendante afin de manipuler les métadonnées de partitions sans modifier 
les transactions de la banque. Cette table externe utilise un répertoire HDFS réservé au test. 
CREATE EXTERNAL TABLE test_partitions ( 
    id_transaction BIGINT, 
    montant DECIMAL(12,2) 
) 
PARTITIONED BY (mois STRING) 
STORED AS TEXTFILE 
LOCATION '/tmp/tp_hive/tests/partitions' 
TBLPROPERTIES ('external.table.purge'='false'); 
Enregistrer une partition manuellement, puis consulter le catalogue : 
ALTER TABLE test_partitions 
ADD IF NOT EXISTS PARTITION (mois='2026-01'); 
SHOW PARTITIONS test_partitions; 
Simuler ensuite l’arrivée d’un répertoire créé directement dans HDFS, hors de Hive. Depuis le 
terminal Hadoop : 
hdfs dfs -mkdir -p \ 
    /tmp/tp_hive/tests/partitions/mois=2026-02 
printf '1\t500.00\n' | hdfs dfs -put -f - \ 
    /tmp/tp_hive/tests/partitions/mois=2026-02/test.tsv 
Dans Beeline, comparer les partitions avant et après la synchronisation. La commande MSCK 
REPAIR TABLE ajoute normalement les partitions présentes sur HDFS mais absentes du 
catalogue. 
SHOW PARTITIONS test_partitions; 
MSCK REPAIR TABLE test_partitions; 
SHOW PARTITIONS test_partitions; 
SELECT * FROM test_partitions; 
Résultat attendu : les deux mois sont enregistrés et la ligne (1, 500.00, 2026-02) est lisible. Retirer 
maintenant uniquement la partition de test du catalogue : 
ALTER TABLE test_partitions 
DROP IF EXISTS PARTITION (mois='2026-02'); 
SHOW PARTITIONS test_partitions; 
hdfs dfs -ls /tmp/tp_hive/tests/partitions/mois=2026-02 
La partition externe non purgée doit normalement conserver ses fichiers. Attention : une partition 
gérée ou une configuration de purge peut entraîner la suppression des données. Ne pas effectuer ce 
test sur les tables métier. 
3.10. Bucketing des tables Hive 
3.10.1. Étape 28 — Principe du bucketing 
Le bucketing répartit les enregistrements d’une table ou d’une partition dans un nombre prédéfini de 
buckets selon une fonction de hachage appliquée à une ou plusieurs colonnes. Contrairement au 
partitionnement, plusieurs valeurs distinctes peuvent appartenir au même bucket. Dans ce TP, les 
transactions seront réparties dans huit buckets selon id_client. 
Figure 6 — Répartition logique des transactions dans huit buckets. 
Principe général : bucket = (hash(id_client) & 0x7fffffff) modulo 8. La fonction de hachage exacte 
dépend notamment du type de colonne et de la version du bucketing. Les transactions d’un même 
client appartiennent au même bucket logique. 
3.10.2. Étape 29 — Création d’une table avec bucketing 
Dans Beeline, sélectionner la base banque_db et créer une table externe ORC indépendante. 
USE banque_db; 
CREATE EXTERNAL TABLE transactions_bucketed ( 
id_transaction BIGINT, 
id_client INT, 
date_transaction DATE, 
type_transaction STRING, 
montant DECIMAL(12,2), 
canal STRING, 
statut STRING 
) 
CLUSTERED BY (id_client) 
INTO 8 BUCKETS 
STORED AS ORC 
LOCATION '/tmp/tp_hive/processed/bucketed'; 
Instruction 
Rôle 
CLUSTERED BY (id_client) 
Colonne utilisée pour le hachage 
 
Instruction Rôle 
INTO 8 BUCKETS Nombre de buckets logiques 
STORED AS ORC Format de stockage 
LOCATION Répertoire des données dans HDFS 
La définition de la table est enregistrée dans le Metastore ; aucune transaction n’a encore été 
chargée. 
3.10.3. Étape 30 — Alimentation des buckets 
INSERT OVERWRITE TABLE transactions_bucketed 
SELECT 
    id_transaction, 
    id_client, 
    date_transaction, 
    type_transaction, 
    montant, 
    canal, 
    statut 
FROM transactions_ext; 
Hive organise l’écriture selon la définition de la table cible. Dans les versions modernes de Hive, il 
n’est pas nécessaire d’utiliser l’ancien paramètre hive.enforce.bucketing. Ne pas déposer 
directement des fichiers CSV dans la table ORC bucketisée. 
SELECT COUNT(*) 
FROM transactions_bucketed; 
Résultat attendu : 1 000 000 transactions (si le générateur initial n’a pas été modifié). 
3.10.4. Étape 31 — Vérification de l’organisation physique 
DESCRIBE FORMATTED transactions_bucketed; 
Propriété Valeur attendue 
Table Type EXTERNAL_TABLE 
Num Buckets 8 
Bucket Columns [id_client] 
Location /tmp/tp_hive/processed/bucketed 
InputFormat OrcInputFormat (nom de classe qualifié) 
Depuis le terminal Hadoop, examiner les fichiers créés : 
hdfs dfs -ls /tmp/tp_hive/processed/bucketed 
Exemple de noms possibles : 000000_0, 000001_0, …, 000007_0. Les noms et le nombre de 
fichiers physiques peuvent varier ; huit buckets logiques n’impliquent pas toujours huit fichiers. 
SELECT 
    INPUT__FILE__NAME AS fichier, 
    COUNT(*) AS nombre_transactions 
FROM transactions_bucketed 
GROUP BY INPUT__FILE__NAME; 
Observer la répartition des lignes par fichier. La moyenne théorique par bucket est 1 000 000 / 8 = 
125 000 transactions. La distribution effective dépend du hachage et de la distribution des clés. 
 
3.10.5. Étape 32 — Vérification du regroupement par client 
SELECT 
    id_client, id_transaction, montant, 
    INPUT__FILE__NAME AS fichier 
FROM transactions_bucketed 
WHERE id_client = 100 
LIMIT 20; 
SELECT 
    id_client, 
    COUNT(*) AS nombre_transactions, 
    COUNT(DISTINCT INPUT__FILE__NAME) AS nombre_fichiers 
FROM transactions_bucketed 
WHERE id_client = 100 
GROUP BY id_client; 
Dans un chargement unique produisant un fichier par bucket, le nombre de fichiers pour ce client 
devrait être égal à un. Plus généralement, plusieurs fichiers peuvent représenter un même bucket 
logique. 
3.10.6. Étape 33 — Création de buckets triés 
La clause SORTED BY définit l’ordre des données à l’intérieur de chaque bucket. Créer une table 
bucketisée et triée par client puis par date. 
CREATE EXTERNAL TABLE transactions_bucketed_sorted ( 
    id_transaction BIGINT, 
    id_client INT, 
    date_transaction DATE, 
    type_transaction STRING, 
    montant DECIMAL(12,2), 
    canal STRING, 
    statut STRING 
) 
CLUSTERED BY (id_client) 
SORTED BY (id_client ASC, date_transaction ASC) 
INTO 8 BUCKETS 
STORED AS ORC 
LOCATION '/tmp/tp_hive/processed/bucketed_sorted'; 
INSERT OVERWRITE TABLE transactions_bucketed_sorted 
SELECT * 
FROM transactions_ext; 
 
DESCRIBE FORMATTED transactions_bucketed_sorted; 
Vérifier Bucket Columns, Num Buckets et Sort Columns. Le tri interne peut faciliter certaines 
stratégies de jointure ; il ne garantit pas l’ordre global du résultat d’un SELECT. 
Sans SORTED BY (illustration) Avec SORTED BY (id_client ASC) 
Bucket X : 24, 8, 16, 8 Bucket X : 8, 8, 16, 24 
Ordre interne non garanti Ordre croissant à l’intérieur de la sortie 
Cet exemple de clés est illustratif, et ne prétend pas calculer le numéro de bucket avec le hachage 
réel de Hive 4. 
3.10.7. Étape 34 — Comparaison avec et sans bucketing 
Exécuter les deux requêtes, en désactivant le cache de résultats pour cette session. Répéter chaque 
mesure dans des conditions similaires. 
 
SET hive.query.results.cache.enabled=false; 
SELECT id_client, SUM(montant) AS montant_total 
FROM transactions_managed 
WHERE id_client = 100 AND statut = 'VALIDEE' 
GROUP BY id_client; 
SELECT id_client, SUM(montant) AS montant_total 
FROM transactions_bucketed 
WHERE id_client = 100 AND statut = 'VALIDEE' 
GROUP BY id_client; 
Préfixer chacune des requêtes par EXPLAIN pour examiner son plan. Comparer les tailles logiques 
dans HDFS à partir des emplacements retournés par DESCRIBE FORMATTED. 
Critère ORC classique ORC bucketisé 
Nombre de transactions   
Nombre de fichiers physiques   
Taille logique HDFS   
Temps moyen (s)   
Résultat de la requête   
Sélection de buckets (si applicable)   
Le bucketing peut favoriser certaines optimisations de lecture, de jointure et d’échantillonnage. Une 
réduction de temps ou une sélection des seuls buckets concernés n’est pas garantie : vérifier le plan 
et les mesures. 
3.11. Combinaison du partitionnement et du bucketing 
3.11.1. Étape 35 — Création d’une table partitionnée et bucketisée 
Organiser les transactions par mois de réalisation, puis répartir chaque partition en huit buckets par 
client. 
CREATE EXTERNAL TABLE transactions_partition_bucket ( 
    id_transaction BIGINT, 
    id_client INT, 
    date_transaction DATE, 
    type_transaction STRING, 
    montant DECIMAL(12,2), 
    canal STRING, 
    statut STRING 
) 
PARTITIONED BY (mois STRING) 
CLUSTERED BY (id_client) 
SORTED BY (id_client ASC) 
INTO 8 BUCKETS 
STORED AS ORC 
LOCATION '/tmp/tp_hive/processed/partition_bucket'; 
 
 
Figure 7 — Organisation combinée : partitions mensuelles et buckets par client. 
3.11.2. Étape 36 — Alimentation de la table 
SET hive.exec.dynamic.partition=true; 
SET hive.exec.dynamic.partition.mode=nonstrict; 
INSERT OVERWRITE TABLE transactions_partition_bucket 
PARTITION (mois) 
SELECT 
    id_transaction, 
    id_client, 
    date_transaction, 
    type_transaction, 
    montant, 
    canal, 
    statut, 
    SUBSTR(CAST(date_transaction AS STRING), 1, 7) 
FROM transactions_ext; 
SHOW PARTITIONS transactions_partition_bucket; 
SELECT COUNT(*) FROM transactions_partition_bucket; 
hdfs dfs -ls -R \ 
    /tmp/tp_hive/processed/partition_bucket 
Résultat attendu : trois partitions (2026-01, 2026-02 et 2026-03), chacune définie avec huit buckets 
logiques, soit 24 au total. Observer les fichiers effectivement créés. Le nombre total de lignes doit 
rester égal à celui de la table source. 
3.11.3. Étape 37 — Exploitation de la table 
Calculer le montant total des transactions validées du client 100 en février. 
SELECT id_client, COUNT(*) AS nombre_transactions, 
       SUM(montant) AS montant_total 
FROM transactions_partition_bucket 
WHERE mois = '2026-02' 
  AND id_client = 100 AND statut = 'VALIDEE' 
GROUP BY id_client; 
Le partition pruning permet d’écarter janvier et mars. Si le bucket pruning est applicable, le moteur 
peut aussi éviter certains buckets de février. Ne pas supposer un numéro de bucket sans tenir 
compte de la version du hachage. 
 
Comparer quatre organisations avec des filtres sémantiquement équivalents. Utiliser EXPLAIN 
devant chaque requête et vérifier que les résultats sont identiques. 
SELECT id_client, COUNT(*) AS nombre_transactions, 
       SUM(montant) AS montant_total 
FROM transactions_managed 
WHERE date_transaction >= '2026-02-01' 
  AND date_transaction < '2026-03-01' 
  AND id_client = 100 AND statut = 'VALIDEE' 
GROUP BY id_client; 
SELECT id_client, COUNT(*) AS nombre_transactions, 
       SUM(montant) AS montant_total 
FROM transactions_partitionnees 
WHERE mois = '2026-02' 
  AND id_client = 100 AND statut = 'VALIDEE' 
GROUP BY id_client; 
SELECT id_client, COUNT(*) AS nombre_transactions, 
       SUM(montant) AS montant_total 
FROM transactions_bucketed 
WHERE date_transaction >= '2026-02-01' 
  AND date_transaction < '2026-03-01' 
  AND id_client = 100 AND statut = 'VALIDEE' 
GROUP BY id_client; 
Table Organisation 
transactions_managed ORC classique 
transactions_partitionnees Partitionnement mensuel 
transactions_bucketed Bucketing par client 
transactions_partition_bucket Partitionnement + bucketing 
3.12. Distribution et tri des données avec HiveQL 
Pour observer les différences sans afficher un million de lignes dans Beeline, les cinq manipulations 
suivantes écrivent les résultats dans des répertoires HDFS dédiés. Un sous-ensemble identique 
(id_client <= 100) est utilisé. La clause de tri ou de distribution reste identique à celle d’un 
SELECT ordinaire. Le nombre de tâches effectif dépend du plan Tez. 
SET mapreduce.job.reduces=2; 
SET hive.tez.auto.reducer.parallelism=false; 
Ces réglages sont utilisés uniquement pour l’expérience ; ORDER BY peut imposer une sortie 
globale unique. Vérifier le parallélisme effectif dans EXPLAIN/YARN. Ne pas conclure à un ordre 
global à partir d’une seule sortie SORT BY. 
3.12.1. Étape 38 — Tri global avec ORDER BY 
INSERT OVERWRITE DIRECTORY '/tmp/tp_hive/tri/ordre_global' 
ROW FORMAT DELIMITED FIELDS TERMINATED BY ',' 
STORED AS TEXTFILE 
SELECT id_client, id_transaction, montant 
FROM transactions_ext 
WHERE id_client <= 100 
ORDER BY montant DESC; 
ORDER BY garantit un ordre global du résultat ; sur un grand volume, ce tri peut être coûteux. 
 
hdfs dfs -ls /tmp/tp_hive/tri/ordre_global 
hdfs dfs -cat /tmp/tp_hive/tri/ordre_global/* | head -n 15 
3.12.2. Étape 39 — Tri local avec SORT BY 
INSERT OVERWRITE DIRECTORY '/tmp/tp_hive/tri/tri_local' 
ROW FORMAT DELIMITED FIELDS TERMINATED BY ',' 
STORED AS TEXTFILE 
SELECT id_client, id_transaction, montant 
FROM transactions_ext 
WHERE id_client <= 100 
SORT BY montant DESC; 
SORT BY trie les données dans chaque tâche de sortie, sans garantir un ordre global entre les 
fichiers. 
hdfs dfs -ls /tmp/tp_hive/tri/tri_local 
hdfs dfs -cat /tmp/tp_hive/tri/tri_local/* | head -n 15 
 
Figure 8 — Différence entre tri global et tri local (exemple illustratif). 
3.12.3. Étape 40 — Distribution avec DISTRIBUTE BY 
INSERT OVERWRITE DIRECTORY '/tmp/tp_hive/tri/distribution' 
ROW FORMAT DELIMITED FIELDS TERMINATED BY ',' 
STORED AS TEXTFILE 
SELECT id_client, id_transaction, montant 
FROM transactions_ext 
WHERE id_client <= 100 
DISTRIBUTE BY id_client; 
Les lignes d’un même client sont dirigées vers la même partition de sortie ; leur ordre n’est pas 
garanti. 
hdfs dfs -ls /tmp/tp_hive/tri/distribution 
hdfs dfs -cat /tmp/tp_hive/tri/distribution/* | head -n 15 
3.12.4. Étape 41 — Combinaison de DISTRIBUTE BY et SORT BY 
INSERT OVERWRITE DIRECTORY '/tmp/tp_hive/tri/distribution_tri' 
ROW FORMAT DELIMITED FIELDS TERMINATED BY ',' 
STORED AS TEXTFILE 
SELECT id_client, id_transaction, montant 
FROM transactions_ext 
WHERE id_client <= 100 
DISTRIBUTE BY id_client 
SORT BY id_client ASC, montant DESC; 
Les lignes sont distribuées par client et triées par identifiant puis montant décroissant dans chaque 
sortie. 
 
hdfs dfs -ls /tmp/tp_hive/tri/distribution_tri 
hdfs dfs -cat /tmp/tp_hive/tri/distribution_tri/* | head -n 15 
3.12.5. Étape 42 — Distribution et tri avec CLUSTER BY 
INSERT OVERWRITE DIRECTORY '/tmp/tp_hive/tri/cluster' 
ROW FORMAT DELIMITED FIELDS TERMINATED BY ',' 
STORED AS TEXTFILE 
SELECT id_client, id_transaction, montant 
FROM transactions_ext 
WHERE id_client <= 100 
CLUSTER BY id_client; 
CLUSTER BY id_client équivaut à DISTRIBUTE BY id_client SORT BY id_client ASC. Il ne 
crée pas à lui seul une table bucketisée persistante. 
hdfs dfs -ls /tmp/tp_hive/tri/cluster 
hdfs dfs -cat /tmp/tp_hive/tri/cluster/* | head -n 15 
Examiner les fichiers séparément (hdfs dfs -cat avec le nom exact du fichier) pour constater l’ordre 
interne. Avec CLUSTER BY, vérifier que les identifiants sont triés dans chaque sortie. Rétablir 
ensuite les paramètres de la session pour les autres expériences : 
RESET mapreduce.job.reduces; 
RESET hive.tez.auto.reducer.parallelism; 
Clause Distribution Tri Contexte 
ORDER BY Non imposée par clé 
distincte 
Global SELECT 
SORT BY Non imposée par la 
clause 
Local SELECT 
DISTRIBUTE BY Par clé Non garanti SELECT 
CLUSTER BY Par clé Local croissant sur la clé SELECT 
CLUSTERED BY Par hachage Non garanti CREATE TABLE 
SORTED BY Ne définit pas la 
distribution 
Interne au bucket CREATE TABLE 
Ne pas confondre CLUSTER BY, qui organise les flux d’une requête, et CLUSTERED BY, qui 
définit l’organisation persistante d’une table. 
3.13. Échantillonnage des données avec TABLESAMPLE 
3.13.1. Étape 43 — Extraction d’un échantillon 
SELECT * 
FROM transactions_bucketed 
TABLESAMPLE (BUCKET 1 OUT OF 8 ON id_client) 
LIMIT 20; 
SELECT COUNT(*) 
FROM transactions_bucketed 
TABLESAMPLE (BUCKET 1 OUT OF 8 ON id_client); 
Le résultat devrait être proche de 125 000 transactions si le hachage est suffisamment équilibré. Les 
numéros de TABLESAMPLE commencent à 1. Hive peut exploiter les buckets physiques lorsque la 
définition et l’échantillonnage sont compatibles. 
 
3.13.2. Étape 44 — Analyse d’un échantillon 
SELECT COUNT(*) AS nombre_transactions, 
       ROUND(AVG(montant), 2) AS montant_moyen 
FROM transactions_bucketed 
TABLESAMPLE (BUCKET 1 OUT OF 8 ON id_client) 
WHERE statut = 'VALIDEE'; 
SELECT COUNT(*) AS nombre_transactions, 
       ROUND(AVG(montant), 2) AS montant_moyen 
FROM transactions_bucketed 
WHERE statut = 'VALIDEE'; 
Comparer les effectifs et les moyennes. L’échantillon est constitué par identifiant client, et non par 
tirage indépendant de chaque transaction. Cette distinction est importante pour l’analyse 
exploratoire et le Machine Learning. 
3.14. Modification et gestion des tables 
3.14.1. Étape 45 — Ajout et renommage de colonnes 
Créer une table de test à partir de quelques transactions afin de ne pas modifier les tables 
principales. ALTER TABLE modifie les métadonnées ; une évolution du schéma ne réécrit pas 
automatiquement les fichiers existants. 
CREATE TABLE transactions_schema_test 
STORED AS ORC AS 
SELECT id_transaction, id_client, montant 
FROM transactions_ext 
WHERE id_transaction <= 10; 
ALTER TABLE transactions_schema_test 
ADD COLUMNS (devise STRING COMMENT 'Devise du montant'); 
 
DESCRIBE transactions_schema_test; 
SELECT * FROM transactions_schema_test; 
La nouvelle colonne apparaît dans le schéma. Les anciennes lignes ne contiennent aucune valeur 
pour devise et doivent normalement retourner NULL. 
ALTER TABLE transactions_schema_test 
CHANGE COLUMN devise code_devise STRING; 
 
DESCRIBE transactions_schema_test; 
3.14.2. Étape 46 — Renommage et suppression de la table de test 
ALTER TABLE transactions_schema_test 
RENAME TO transactions_schema_archive; 
 
SHOW TABLES; 
DESCRIBE FORMATTED transactions_schema_archive; 
Observer le nouveau nom et l’emplacement réellement indiqué. Supprimer uniquement la table 
créée pour cette expérience, et non les tables sources. 
DROP TABLE transactions_schema_archive; 
 
3.15. Manipulation des types complexes ARRAY, MAP et STRUCT 
3.15.1. Étape 47 — Création et alimentation d’une table complexe 
Hive permet de représenter des collections et des structures imbriquées. À partir des dix premières 
transactions, construire un exemple de tableau de caractéristiques, une association clé-valeur et une 
structure financière. Aucune nouvelle donnée externe n’est nécessaire. 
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
       NAMED_STRUCT('id_client', id_client, 
                    'montant', montant) 
FROM transactions_ext 
WHERE id_transaction <= 10; 
Type Principe Exemple 
ARRAY Liste ordonnée [RETRAIT, GAB] 
MAP Association clé-valeur statut → VALIDEE 
STRUCT Ensemble de champs nommés id_client, montant 
3.15.2. Étape 48 — Accès aux éléments et champs 
SELECT id_transaction, 
       caracteristiques[0] AS type_transaction, 
       caracteristiques[1] AS canal, 
       attributs['statut'] AS statut, 
       details.id_client AS client, 
       details.montant AS montant 
FROM transactions_complexes; 
Les indices ARRAY commencent à zéro. Une valeur de MAP est accessible par sa clé ; les champs 
d’une STRUCT sont accessibles par la notation pointée. 
3.15.3. Étape 49 — Transformation d’un tableau en lignes 
SELECT t.id_transaction, element 
FROM transactions_complexes t 
LATERAL VIEW EXPLODE(t.caracteristiques) e AS element; 
EXPLODE produit une ligne par élément du tableau. LATERAL VIEW permet de conserver 
l’identifiant de la transaction. Pour dix transactions contenant chacune deux caractéristiques, le 
résultat comporte vingt lignes. Cette manipulation prépare l’analyse des genres MovieLens. 
3.16. Création et exploitation des vues (facultatif) 
3.16.1. Étape 50 — Création d’une vue logique 
Une vue logique permet de réutiliser une définition de requête sans recopier les données de la table 
source. 
CREATE VIEW transactions_validees AS 
SELECT id_transaction, id_client, date_transaction, 
type_transaction, montant, canal 
FROM transactions_ext 
WHERE statut = 'VALIDEE'; 
SHOW TABLES; 
DESCRIBE FORMATTED transactions_validees; 
3.16.2. Étape 51 — Interrogation de la vue 
SELECT type_transaction, COUNT(*) AS nombre, 
SUM(montant) AS montant_total 
FROM transactions_validees 
GROUP BY type_transaction; 
Comparer les résultats avec la requête de l’étape 11. La vue logique ne stocke pas une copie 
indépendante des résultats. DROP VIEW supprime la définition de la vue, pas la table source. 
DROP VIEW transactions_validees; 
 
4. Cas d’utilisation 2 — Analyse d’une plateforme de recommandation 
de films 
Travail à réaliser en autonomie — Sans solution 
4.1. Contexte 
Une plateforme de recommandation collecte les évaluations des utilisateurs. L’entreprise souhaite 
comprendre les préférences, identifier les films populaires et préparer des indicateurs utilisables 
dans un système de recommandation fondé sur le Machine Learning. Mettre en place une solution 
d’analyse avec Apache Hive. 
4.2. Jeu de données réel : MovieLens 1M 
Indicateur Valeur 
Évaluations 1 000 209 
Utilisateurs 6 040 
Films Environ 3 900 
Archive compressée Environ 6 Mo  
Source : GroupLens Research — https://grouplens.org/datasets/movielens/1m/ 
wget https://files.grouplens.org/datasets/movielens/ml-1m.zip 
unzip ml-1m.zip 
4.3. Description des fichiers 
4.3.1. ratings.dat 
Colonne Type proposé 
user_id INT 
movie_id INT 
rating INT 
timestamp_rating BIGINT  
1::1193::5::978300760 
1::661::3::978302109 
1::914::3::978301968 
4.3.2. movies.dat 
Colonne Type proposé 
movie_id INT 
title STRING 
genres STRING  
1::Toy Story (1995)::Animation|Children's|Comedy 
2::Jumanji (1995)::Adventure|Children's|Fantasy 
4.3.3. users.dat 
Colonne 
Type proposé 
user_id 
INT 
gender 
age 
STRING 
INT 
occupation 
zip_code 
INT 
STRING 
Les fichiers utilisent le séparateur ::. Choisir une méthode appropriée pour les rendre exploitables 
par Hive, par exemple une conversion vers TSV en UTF-8. 
4.4. Modèle de données 
Figure 9 — Modèle logique de MovieLens. 
Un utilisateur peut évaluer plusieurs films ; un film peut recevoir plusieurs évaluations. 
4.5. Travail demandé 
4.5.1. Préparation et ingestion 
1. Télécharger et extraire les fichiers MovieLens. 
2. Examiner la structure des trois fichiers. 
3. Préparer les données dans un format compatible avec Hive. 
4. Créer les répertoires nécessaires dans HDFS. 
5. Importer les trois fichiers dans HDFS. 
6. Vérifier le nombre d’enregistrements. 
4.5.2. Création et manipulation des tables 
7. Créer une base de données movielens_db. 
8. Créer trois tables externes correspondant aux fichiers. 
9. Définir les types de données appropriés. 
10. Créer une table gérée ratings_orc et l’alimenter depuis la table des évaluations. 
11. Vérifier les types, emplacements et contenus des tables. 
4.5.3. Analyse des données avec HiveQL 
Écrire et exécuter les requêtes suivantes, sans solution fournie. 
N° 
Analyse demandée 
1 
Calculer le nombre total d’évaluations. 
2 
Calculer le nombre d’utilisateurs et de films distincts présents dans les évaluations. 
3 
Calculer la note moyenne globale attribuée aux films. 
N° 
4 
Analyse demandée 
Calculer le nombre d’évaluations pour chacune des notes de 1 à 5. 
5 
Afficher les dix films ayant reçu le plus d’évaluations. 
6 
Afficher les dix films les mieux notés parmi ceux ayant reçu au moins 100 évaluations. 
7 
Identifier les dix utilisateurs ayant attribué le plus d’évaluations. 
8 
Calculer la note moyenne par catégorie d’âge. 
9 
Calculer le nombre d’évaluations et la note moyenne par genre de film. 
10 
Identifier les cinq films d’action les mieux notés parmi ceux ayant reçu au moins 100 
évaluations. 
11 
Calculer le nombre d’évaluations par année. 
12 
Créer une table de synthèse avec, pour chaque film, son titre, son nombre d’évaluations et 
sa note moyenne. 
Pour la question 9, un film peut appartenir à plusieurs genres. Il est possible d’utiliser SPLIT et 
EXPLODE, associées à LATERAL VIEW, pour analyser chaque genre individuellement. 
4.5.4. Exécution des requêtes 
13. Afficher le plan d’exécution de la requête des dix films les mieux notés. 
14. Identifier les principaux opérateurs du plan. 
15. Exécuter la requête et observer l’activité YARN lorsqu’un traitement distribué est lancé. 
4.5.5. Formats de stockage et partitionnement 
16. Créer une table des évaluations au format Parquet. 
17. Comparer les tailles des tables TEXTFILE, ORC et Parquet. 
18. Comparer les temps d’exécution d’une même requête d’agrégation sur les trois formats. 
19. Créer une table des évaluations partitionnée par année à partir du timestamp. 
20. Vérifier les partitions dans Hive et HDFS. 
21. Comparer le plan d’exécution d’une requête sur une année dans une table partitionnée et non 
partitionnée. 
4.5.6. Bucketing, distribution et échantillonnage 
22. Créer une table ratings_bucketed au format ORC avec huit buckets définis selon user_id. 
23. Alimenter cette table à partir de la table externe des évaluations. 
24. Vérifier les métadonnées et les fichiers physiques dans HDFS ; vérifier le nombre de lignes. 
25. Créer une deuxième table avec huit buckets selon movie_id, triés par movie_id puis par rating. 
26. Créer une table des évaluations partitionnée par année et bucketisée selon user_id. 
27. Comparer les plans d’exécution et les résultats d’une requête recherchant les évaluations d’un 
utilisateur pendant une année donnée sur les tables pertinentes. 
28. Distribuer les évaluations par utilisateur et les trier par note décroissante avec DISTRIBUTE 
BY et SORT BY ; observer les sorties HDFS. 
29. Utiliser CLUSTER BY pour distribuer et trier les évaluations par movie_id. 
30. Extraire un échantillon des évaluations avec TABLESAMPLE. 
31. Comparer la note moyenne globale et celle de l’échantillon ; discuter les limites de cette 
comparaison. 
4.5.7. Gestion du schéma, partitions et types complexes 
32. Créer une table de test et expérimenter ADD PARTITION, MSCK REPAIR TABLE et DROP 
PARTITION sans toucher aux tables principales. 
33. Sur une table de test, ajouter puis renommer une colonne avec ALTER TABLE. Vérifier les 
métadonnées. 
34. Créer une table ORC contenant un ARRAY des genres de chaque film ; utiliser SPLIT puis 
EXPLODE pour compter les films par genre. 
35. Construire une colonne STRUCT regroupant les informations d’un film et une colonne MAP 
contenant deux attributs de votre choix. Interroger leurs éléments. 
36. (Facultatif) Créer une vue logique des films ayant reçu au moins 100 évaluations et l’interroger. 
4.6. Travail à rendre 
Fournir un fichier movielens_analysis.hql contenant les requêtes, ainsi qu’un compte rendu avec les 
résultats, les captures nécessaires, la comparaison des formats, du partitionnement et du bucketing, 
les plans d’exécution et l’interprétation des résultats. Les répertoires de test et les scripts doivent 
être clairement identifiés. 