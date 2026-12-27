# Gestion des clients

[Sommaire E-Bank](../README.md#sommaire) · [Installation](../README.md#lancement) · [Recette](../docs/RECETTE.md)

**customer-service** · `127.0.0.1:8056` · Fiches clients et vérification du titulaire

Point d’entrée [CustomerServiceApplication.java](src/main/java/com/enset/customerservice/CustomerServiceApplication.java) · [Configuration](src/main/resources/application.properties) · [Dépendances](pom.xml)

## Données et dépendances

Les fiches `Customer` utilisent un identifiant numérique généré, un nom et un e-mail dans `jdbc:h2:mem:customer-db`. Les ajouts disparaissent au redémarrage. Le numéro de fiche sert à rattacher un compte bancaire. Les demandes de crédit sont rattachées séparément au `sub` Keycloak.

Démarrer Eureka. Pour les appels web, utiliser un JWT du realm `ebank` avec le rôle `CONSEILLER` et l’audience `customer-service`. Partager `TELEGRAM_LINK_SECRET` avec Comptes et le bot pour les appels internes.

## API et outils MCP

Préfixe Gateway `/CUSTOMER-SERVICE`. Les outils MCP sont exposés sur `/mcp` avec `X-Bot-Secret`.

| Route directe | Outil | Effet |
| --- | --- | --- |
| `GET /customers` | `getAllCustomers` | Lister les fiches |
| `GET /customers/{id}` | `getCustomerById` | Détail ou `404`. Cette lecture accepte aussi le secret interne de Feign |
| `POST /customers` | `saveCustomer` | Enregistrer une fiche avec un nouvel identifiant |

Exemple de création depuis la session conseiller

```json
{"name":"Salma Test","email":"salma@example.org"}
```

Omettre `id`. Un nom vide ou supérieur à 100 caractères, un e-mail invalide ou supérieur à 200 caractères et un identifiant fourni provoquent un `400`. L’assistant web utilise uniquement les outils de lecture.

## Exécution locale

Depuis la racine, avec le JDK 21 et les [variables du projet](../README.md#configuration) dans le terminal courant. Lancer le test et le serveur séparément.

```powershell
.\mvnw.cmd -pl customer-service test
.\mvnw.cmd -f customer-service/pom.xml spring-boot:run
```

## Contrôle rapide

Créer la fiche dans Angular, relever son `id` puis relire `/CUSTOMER-SERVICE/customers/{id}` avec le même conseiller. Réutiliser cet identifiant dans [Comptes](../ebank-service/README.md). Si seule la vérification interne échoue, comparer la configuration du secret dans les deux processus.

## Repères dans le code

[Customer.java](src/main/java/com/enset/customerservice/entities/Customer.java) · [CustomerService.java](src/main/java/com/enset/customerservice/service/CustomerService.java) · [CustomerRestController.java](src/main/java/com/enset/customerservice/controllers/CustomerRestController.java) · [SecurityConfig.java](src/main/java/com/enset/customerservice/SecurityConfig.java)

[Retour au sommaire](../README.md#sommaire)
