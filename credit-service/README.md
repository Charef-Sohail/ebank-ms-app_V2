# Credit Service · port 8059

[Installation et configuration du groupe](../README.md) · [Rôles et extension](../docs/PASSATION.md) · [Scénario de démonstration](../docs/RECETTE.md)

Ce service stocke les crédits, les associations Telegram et les événements en attente dans H2 fichier. Conserver le même répertoire de travail entre deux lancements. La Gateway ajoute le préfixe `/CREDIT-SERVICE`. Le serveur contrôle les rôles et l’identité via le JWT.

| Accès | Route directe | Usage |
| --- | --- | --- |
| CLIENT | POST /credits | Dépôt Web avec montant et dureeMois |
| CLIENT | GET /credits/moi | Historique des deux canaux |
| CLIENT | GET /credits/moi/{reference} | Consultation réservée au propriétaire |
| CLIENT | POST /credits/moi/telegram/code | Code temporaire à usage unique |
| CONSEILLER | GET /credits/conseiller | Liste des dossiers |
| CONSEILLER | POST /credits/conseiller/{reference}/decision | ACCEPTEE ou REFUSEE, motif obligatoire |
| CONSEILLER | GET /credits/conseiller/dashboard?debut=2026-12-01&fin=2026-12-31 | Période de dépôt inclusive, fuseau Africa/Casablanca |
| Bot interne | POST /internal/telegram/link | Association par code temporaire |
| Bot interne | /mcp | Outil submitTelegramCredit après confirmation |

Les deux dernières routes requièrent le secret partagé dans X-Bot-Secret. L’outil de suivi personnel reste à ajouter. Les opérations de lecture ne doivent pas générer de demande.

## Kafka

Le crédit et son événement sont écrits dans une transaction. Le relais relit les enregistrements validés et supprime chaque entrée après acquittement du broker. Les deux dépôts alimentent `credit.created` et les décisions alimentent `credit.decided`. La clé est la référence. La déduplication côté notifications utilise `eventId`.

## Vérification

Depuis la racine, lancer `.\mvnw.cmd -pl credit-service test`. Le test REST utilise un décodeur JWT simulé et désactive le relais. Il faut aussi tester le broker, les jetons réels et la remontée dans Angular selon le scénario de démonstration.
