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
