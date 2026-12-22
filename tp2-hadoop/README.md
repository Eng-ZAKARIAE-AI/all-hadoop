# TP2 — Démonstration HDFS avec Docker Compose

## Objectif

Démarrer un cluster Hadoop HDFS local composé d'un NameNode et de deux
DataNodes, puis transférer un fichier local vers HDFS et vérifier ses blocs.

## Fichiers

- `docker-compose.yml` : services NameNode et deux DataNodes.
- `Dockerfile` : image Hadoop 3.5.0 avec les configurations de ce TP.
- `config/core-site.xml` et `config/hdfs-site.xml` : adresses et stockage HDFS.
- `local.txt` : petit fichier d'exemple à copier dans HDFS.
- `run-hdfs.sh`, `starter.sh`, `hadoop-wrapper.sh` : variantes de scripts
  utilitaires; la démonstration ci-dessous utilise directement Compose.

## Démonstration (PowerShell)

Exécuter les commandes depuis la racine du dépôt :

```powershell
Set-Location .\tp2-hadoop
docker build -t tp2-hadoop:3.5.0 .
```

Au tout premier démarrage seulement, initialiser le NameNode si son dossier
`data\namenode_name` est vide ou ne contient pas de métadonnées HDFS :

```powershell
docker compose run --rm namenode namenode -format
```

Le formatage réinitialise les métadonnées du NameNode. Ne pas l'exécuter sur un
cluster existant dont les données doivent être conservées.

Démarrer les services et vérifier le cluster :

```powershell
docker compose up -d
docker compose ps
docker compose exec namenode hdfs dfsadmin -report
docker compose exec namenode hdfs dfs -ls /
```

L'interface du NameNode est disponible sur <http://localhost:9870>.

Créer un répertoire HDFS, copier le fichier d'exemple dans le conteneur, puis
le déposer dans HDFS :

```powershell
docker compose exec namenode hdfs dfs -mkdir -p /tp2/demo
docker cp .\local.txt tp2-namenode:/tmp/local.txt
docker compose exec namenode hdfs dfs -put -f /tmp/local.txt /tp2/demo/local.txt
docker compose exec namenode hdfs dfs -ls /tp2/demo
docker compose exec namenode hdfs dfs -cat /tp2/demo/local.txt
docker compose exec namenode hdfs fsck /tp2/demo/local.txt -files -blocks
```

Arrêter le cluster sans supprimer les données persistantes :

```powershell
docker compose down
```

Ne pas ajouter `-v` à `down` si les données du cluster doivent être conservées.
Ce TP utilise le port `9870` et son propre NameNode; arrêtez-le avant de lancer
le cluster partagé du dossier `hadoop-cluster`.
