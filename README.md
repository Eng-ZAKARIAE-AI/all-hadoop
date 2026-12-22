# Travaux pratiques Hadoop

Ce dépôt contient plusieurs environnements et supports Hadoop. Les guides
ci-dessous donnent l'ordre de démonstration et les commandes correspondantes.

## Parcours

| TP | Sujet | Guide |
| --- | --- | --- |
| TP2 | HDFS : un NameNode, deux DataNodes, dépôt d'un fichier | [tp2-hadoop/README.md](./tp2-hadoop/README.md) |
| TP4 | MapReduce Java et Hadoop sur YARN | [tp4-mapreduce-yarn/README.md](./tp4-mapreduce-yarn/README.md) |
| TP5 | Hive, Tez et requêtes sur les transactions | [tp5-hive/README.md](./tp5-hive/README.md) |

## Organisation des supports

- `tp2-hadoop/` : projet Compose autonome du TP2.
- `hadoop-cluster/` : cluster HDFS partagé par les TP4 et TP5, avec ses
  configurations Compose et ses données persistantes.
- `tp4-mapreduce-yarn/` : code Java, configurations YARN, jeux de données,
  résultats attendus, scripts et guide du TP4.
- `tp5-hive/` : configuration Hive, pilote PostgreSQL, archive Tez, données
  d'exemple et guide du TP5.
- `tp5-hive-hadoop/` : dossier vide dans le checkout actuel.

## Avant de commencer

Installer Docker Desktop avec le plugin `docker compose`. Les commandes
PowerShell de chaque guide sont à exécuter depuis la racine du dépôt. Les
scripts du TP4 sont des scripts Bash : les exécuter avec Git Bash ou WSL.

Les configurations TP2 et HDFS partagé ont des ports et services qui peuvent
entrer en conflit. Arrêter un cluster avant d'en lancer un autre. Les commandes
`docker compose down` des guides ne suppriment pas les données persistantes;
éviter `down -v` si elles doivent être conservées.
