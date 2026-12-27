# Gestion des comptes

[Sommaire E-Bank](../README.md#sommaire) · [Installation](../README.md#lancement) · [Recette](../docs/RECETTE.md)

**ebank-service** · `127.0.0.1:8057` · Comptes bancaires et consultation du titulaire via OpenFeign

Point d’entrée [EbankServiceApplication.java](src/main/java/com/enset/ebankservice/EbankServiceApplication.java) · [Configuration](src/main/resources/application.properties) · [Dépendances](pom.xml)

## Modèle et intégration

Démarrer Eureka et [Clients](../customer-service/README.md). Les comptes résident dans `jdbc:h2:mem:accounts-db` et les ajouts disparaissent au redémarrage. Chaque compte stocke `customerId`. Le champ `customer` est transitoire et enrichi lors de la lecture du détail.

Le navigateur passe par `/EBANK-SERVICE` avec un JWT d’audience `ebank-service` et le rôle `CONSEILLER`. Le client Feign transmet `X-Bot-Secret` à Clients. Définir le même `TELEGRAM_LINK_SECRET` dans les deux processus et le bot.

| Route directe | Outil MCP sur `/mcp` | Effet |
| --- | --- | --- |
| `GET /accounts` | `getAllBankAccounts` | Liste sans enrichissement individuel |
| `GET /accounts/{id}` | `getBankAccountById` | Compte avec son titulaire, ou `404` si compte absent |
| `POST /accounts` | `saveBankAccount` | Vérifie le titulaire, génère UUID et date |

## Création et gestion des pannes

Utiliser un numéro de fiche existant et un type `CURRENT_ACCOUNT` ou `SAVING_ACCOUNT`.

```json
{"customerId":1,"balance":2500.00,"type":"CURRENT_ACCOUNT"}
```

Un solde négatif ou non fini, un type inconnu ou un identifiant de client non positif entraîne un `400`. Lors de la création, `verifyCustomer` renvoie une erreur si le client est inconnu (`404`) ou si la vérification échoue (`503`). En lecture, le circuit breaker Resilience4j peut fournir un titulaire « Not Available » si l’appel échoue.

## Exécution locale

Depuis la racine, avec le JDK 21 et les [variables du projet](../README.md#configuration) dans le terminal courant. Lancer le test et le serveur séparément.

```powershell
.\mvnw.cmd -pl ebank-service test
.\mvnw.cmd -f ebank-service/pom.xml spring-boot:run
```

## Contrôle rapide

Créer un compte avec une fiche réelle de la base fictive. Ouvrir son détail puis interrompre Clients et relire ce même compte. Comparer le [détail enrichi](../docs/account_id_customer.png) et le [résultat de secours](../docs/ebank_service_tolerance_en_panne.png). Redémarrer Clients avant la suite.

## Repères dans le code

[BankAccount.java](src/main/java/com/enset/ebankservice/entities/BankAccount.java) · [EBankService.java](src/main/java/com/enset/ebankservice/services/EBankService.java) · [CustomerRestClient.java](src/main/java/com/enset/ebankservice/feign/CustomerRestClient.java) · [InternalFeignConfig.java](src/main/java/com/enset/ebankservice/feign/InternalFeignConfig.java) · [SecurityConfig.java](src/main/java/com/enset/ebankservice/SecurityConfig.java)

[Retour au sommaire](../README.md#sommaire)
