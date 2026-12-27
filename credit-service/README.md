# Demandes de crédit

[Sommaire E-Bank](../README.md#sommaire) · [Installation](../README.md#lancement) · [Recette](../docs/RECETTE.md)

**credit-service** · `127.0.0.1:8059` · Dépôts Angular et Telegram, décisions, indicateurs et événements

Point d’entrée [CreditApplication.java](src/main/java/com/enset/credit/CreditApplication.java) · [Configuration](src/main/resources/application.properties) · [Dépendances](pom.xml)

## Cycle de vie

Les deux canaux appellent `Credit.deposer`. Le montant doit être positif, avec au plus 17 chiffres avant la virgule et deux décimales. La durée est un entier positif en mois. Le service attribue une référence UUID et le statut `EN_ATTENTE`. Une décision finale exige un motif non vide de 1 à 1 000 caractères. Une nouvelle décision sur un dossier traité renvoie `409`.

Démarrer Eureka, Keycloak et Kafka selon le guide racine. Conserver le même répertoire de travail pour retrouver `jdbc:h2:file:./data/credit`, les associations et les événements en attente. L’audience attendue est `CREDIT_AUDIENCE` (défaut `credit-service`). Le client web est identifié par `sub`. Une référence absente ou appartenant à un autre client renvoie `404`.

## API

Ajouter `/CREDIT-SERVICE` aux routes web via la Gateway. Pour les appels internes directs, le bot fournit `X-Bot-Secret` à partir de `TELEGRAM_LINK_SECRET`.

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
| Bot interne | /mcp | getMyCreditStatus en lecture seule |

### Exemple de dépôt Angular

`POST /credits` avec un jeton CLIENT et un corps JSON

```json
{"montant":10000,"dureeMois":12}
```

Le statut HTTP `201` accompagne la vue du crédit. Conserver `reference` pour les lectures et la décision.

### Exemple de décision

`POST /credits/conseiller/{reference}/decision` avec un jeton CONSEILLER

```json
{"statut":"ACCEPTEE","motif":"Dossier complet et capacité de remboursement vérifiée."}
```

Le tableau de bord calcule `enAttente`, `acceptees` et `refusees` à partir des dossiers des deux canaux. `delaiMoyenSecondes` est la moyenne entre dépôt et traitement des dossiers décidés, ou `null` sans décision. Les dates filtrent le dépôt. Une période inversée renvoie `400`.

## Association et outils MCP

1. Angular obtient `code` et `expiration`. Le code est valable 300 secondes. La base conserve une empreinte.
2. Le bot envoie `telegramId` et `code` au contrôleur interne. Un lien créé renvoie `204`, un code invalide ou expiré `400` et une association existante `409`.
3. Après confirmation, `submitTelegramCredit(telegramId, messageId, montant, dureeMois)` retrouve le titulaire. Le reçu identifié par `telegramId:messageId` permet de retrouver la référence lors du rejeu de cette confirmation.
4. `getMyCreditStatus(telegramId, reference)` limite la recherche aux demandes du titulaire associé. Cette lecture ne publie aucun événement.

## Publication Kafka

La transaction écrit le crédit et son événement dans l’outbox. Le relais traite jusqu’à 50 entrées par cycle, avec 3 secondes entre cycles. Il supprime chaque entrée après acquittement Kafka. Un échec laisse l’entrée en base pour une nouvelle tentative. Vérifier `ebank.kafka.outbox.enabled` et `KAFKA_BOOTSTRAP_SERVERS` si les événements restent en attente.

| Topic | Type | Instant `occurredAt` |
| --- | --- | --- |
| `credit.created` | `CREDIT_CREATED` | Dépôt Angular ou Telegram |
| `credit.decided` | `CREDIT_DECIDED` | Décision du conseiller |

La clé Kafka est la référence. Chaque événement a son propre `eventId`. Une republication peut survenir après un arrêt entre l’acquittement et la suppression, d’où la déduplication par [Notifications](../notification-service/README.md).

## Exécution locale

Depuis la racine, avec le JDK 21 et les [variables du projet](../README.md#configuration) dans le terminal courant. Lancer le test et le serveur séparément.

```powershell
.\mvnw.cmd -pl credit-service test
.\mvnw.cmd -f credit-service/pom.xml spring-boot:run
```

## Contrôle rapide

Tester le cycle dépôt → consultation → décision → seconde décision refusée. Vérifier aussi `GET /credits/conseiller/dashboard` avant et après. Les tests locaux simulent l’identité. Utiliser la [recette](../docs/RECETTE.md) pour les jetons réels et Kafka.

## Repères dans le code

[Credit.java](src/main/java/com/enset/credit/entities/Credit.java) · [CreditController.java](src/main/java/com/enset/credit/controllers/CreditController.java) · [CreditMcpTools.java](src/main/java/com/enset/credit/mcp/CreditMcpTools.java) · [TelegramDepositService.java](src/main/java/com/enset/credit/telegram/TelegramDepositService.java) · [TelegramStatusService.java](src/main/java/com/enset/credit/telegram/TelegramStatusService.java) · [CreditEvent.java](src/main/java/com/enset/credit/events/CreditEvent.java) · [CreditOutboxPublisher.java](src/main/java/com/enset/credit/kafka/CreditOutboxPublisher.java) · [CreditApiTest.java](src/test/java/com/enset/credit/CreditApiTest.java)

[Retour au sommaire](../README.md#sommaire)
