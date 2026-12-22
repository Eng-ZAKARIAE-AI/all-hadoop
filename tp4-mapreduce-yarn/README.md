# TP4 — MapReduce Java sur HDFS et YARN

## Objectif

Exécuter WordCount (version Hadoop et version Java), l'agrégation des ventes et
le bilan des transactions sur le cluster Hadoop. Le script compare les
résultats aux fichiers attendus et conserve les sorties et journaux locaux.

## Fichiers du TP

- `src/` : trois programmes Java MapReduce.
- `donnees/` : petits jeux de validation et jeux de volume.
- `attendus/validation/` : résultats de référence des jeux de validation.
- `scripts/compiler.sh` : compilation des JAR avec les bibliothèques Hadoop.
- `scripts/executer.sh` : chargement HDFS, exécution des quatre traitements et
  comparaison des résultats.
- `config/` : configuration YARN et MapReduce ajoutée au cluster de base.

## Démonstration (PowerShell + Git Bash)

Les commandes Compose sont exécutées depuis `tp4-mapreduce-yarn` :

```powershell
Set-Location .\tp4-mapreduce-yarn
docker compose -f ..\hadoop-cluster\compose.yaml -f compose.yarn.yaml config --quiet
docker compose -f ..\hadoop-cluster\compose.yaml -f compose.yarn.yaml up -d
docker compose -f ..\hadoop-cluster\compose.yaml -f compose.yarn.yaml ps
docker exec namenode hdfs dfsadmin -report
```

Le tableau de bord YARN est disponible sur <http://localhost:8088>. Pour
activer aussi le serveur d'historique MapReduce (interface
<http://localhost:19888>), démarrer le profil `history` :

```powershell
docker compose -f ..\hadoop-cluster\compose.yaml -f compose.yarn.yaml --profile history up -d
```

Compiler les JAR, puis exécuter le petit jeu de validation. Ces deux scripts
sont Bash : dans Git Bash ou WSL, depuis la racine du dépôt, lancer :

```bash
bash tp4-mapreduce-yarn/scripts/compiler.sh
bash tp4-mapreduce-yarn/scripts/executer.sh validation
```

Le script affiche la confirmation des quatre résultats conformes. Les sorties
sont enregistrées dans `tp4-mapreduce-yarn/resultats/<identifiant>/`, les
journaux dans `tp4-mapreduce-yarn/journaux/`. Pour exécuter les mêmes
traitements sur les fichiers plus
volumineux :

```bash
bash tp4-mapreduce-yarn/scripts/executer.sh volume
```

## Arrêt

Si Hive n'a pas été démarré, arrêter le cluster ainsi :

```powershell
docker compose -f ..\hadoop-cluster\compose.yaml -f compose.yarn.yaml down
```

Si Hive est également en marche, suivre d'abord l'ordre d'arrêt indiqué dans
[le guide Hive/TP5](../tp5-hive/README.md). Ne pas utiliser `down -v`
si les données persistantes doivent être conservées.
