# Contrat des données

Tous les fichiers sont UTF-8 avec fins de ligne LF. Aucun CSV n'a d'en-tête. Le séparateur est le point-virgule, sans champs entre guillemets ni séparateurs internes. Les résultats utilisent une tabulation entre la clé et la valeur, puis des points-virgules dans les valeurs composées.

## WordCount

texte.txt : trois lignes, huit mots. variantes.txt : « Hadoop, hadoop! YARN ».
WordCountTP4 normalise la casse et reconnaît les suites de lettres, chiffres et caractères _. WordCount Hadoop conserve casse et ponctuation. Les deux programmes coïncident sur texte.txt.

## Ventes — huit champs

vente_id ; date ; magasin_id ; pays ; ville ; quantite ; prix_unitaire_centimes_eur ; statut

- date : AAAA-MM-JJ, date valide.
- Identifiants, pays et ville : caractères ASCII alphanumériques, _ et -.
- quantite et prix : entiers strictement positifs.
- statut : VALIDEE ou ANNULEE.
- Montant d'une ligne : quantite × prix. Monnaie de reporting commune EUR, déjà convertie en amont ; pas de calcul de taux de change.
- Sortie : magasin_id|pays|ville TAB nombre_lignes;quantite_totale;CA_centimes.
- La validation précède l'exclusion des annulations. Une ligne contribue à un seul compteur : RETENUES, ANNULEES ou INVALIDES.

V007 est annulée, V008 a une quantité négative. Les neuf autres lignes donnent 21 articles et 45000 centimes. Le programme n'élimine pas les identifiants dupliqués. La localisation d'un magasin doit rester stable.

## Transactions — sept champs

transaction_id ; date ; compte_id ; devise ; sens ; montant_mineur ; statut

- date : AAAA-MM-JJ, date valide.
- Identifiants : caractères ASCII alphanumériques, _ et -.
- devise : EUR, USD ou MAD ; chacune utilise ici 100 unités mineures pour une unité monétaire.
- sens : CREDIT ou DEBIT, du point de vue du compte.
- montant_mineur : entier strictement positif.
- statut : EXECUTEE ou REJETEE.
- Sortie : date|compte_id|devise TAB nbCredits;nbDebits;totalCredits;totalDebits;net.
- net = crédits − débits. C'est une variation journalière, pas le solde de clôture.
- Validation avant exclusion des rejets ; compteurs RETENUES, REJETEES, INVALIDES.

T006 est rejetée ; T010 est invalide. Les dix autres écritures forment cinq groupes. Ne jamais sommer EUR, USD et MAD sans conversion. Les identifiants doivent être uniques : le programme ne déduplique pas les écritures. Un virement peut correspondre à deux écritures distinctes sur deux comptes.

## Provenance

Les jeux ont été construits pour ce TP : enseigne, magasins, comptes et opérations fictifs. Les versions volumineuses en dérivent par réplication avec identifiants uniques. Aucune donnée personnelle réelle ni transaction bancaire réelle n'est fournie.
