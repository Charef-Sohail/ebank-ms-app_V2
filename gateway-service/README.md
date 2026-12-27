# Passerelle HTTP

[Sommaire E-Bank](../README.md#sommaire) · [Installation](../README.md#lancement) · [Recette](../docs/RECETTE.md)

**gateway-service** · `127.0.0.1:9999` · Routage dynamique des appels Angular

Point d’entrée [GatewayServiceApplication.java](src/main/java/com/enset/gatewayservice/GatewayServiceApplication.java) · [Configuration](src/main/resources/application.properties) · [Dépendances](pom.xml)

## Trajet d’une requête

Le [proxy Angular](../ebank-ui/proxy.json) envoie les cinq préfixes ci-dessous au port 9999. Le localisateur WebFlux consulte [Eureka](../discovery-service/README.md), résout l’instance et retire le premier segment. Ainsi `/CREDIT-SERVICE/credits/moi` arrive sur `8059/credits/moi` avec le jeton transmis par Angular.

| Exemple de chemin à la Gateway | Destination locale | Accès |
| --- | --- | --- |
| `/CUSTOMER-SERVICE/customers` | `8056/customers` | CONSEILLER |
| `/EBANK-SERVICE/accounts` | `8057/accounts` | CONSEILLER |
| `/EBANK-BOT/mode` | `8058/mode` | Public |
| `/CREDIT-SERVICE/credits/moi` | `8059/credits/moi` | CLIENT |
| `/NOTIFICATION-SERVICE/notifications/moi` | `8060/notifications/moi` | CLIENT |

## Configuration et accès

Le localisateur conserve les majuscules (`lower-case-service-id=false`). Les exemples statiques du fichier `application.yml` sont commentés. La Gateway interroge le registre toutes les 5 secondes. Les services destinataires valident les JWT et les rôles. Ne jamais placer `X-Bot-Secret` dans le navigateur.

Démarrer Eureka et au moins le service à tester. Le broker Kafka et Keycloak ne participent pas à la résolution des routes.

## Exécution locale

Depuis la racine, avec le JDK 21 et les [variables du projet](../README.md#configuration) dans le terminal courant. Lancer le test et le serveur séparément.

```powershell
.\mvnw.cmd -pl gateway-service test
.\mvnw.cmd -f gateway-service/pom.xml spring-boot:run
```

## Contrôle rapide

Avec le bot disponible, comparer les deux sorties.

```powershell
curl.exe -i http://127.0.0.1:8058/mode
curl.exe -i http://127.0.0.1:9999/EBANK-BOT/mode
curl.exe -i http://127.0.0.1:9999/CREDIT-SERVICE/credits/moi
```

Les deux premières réponses doivent indiquer le même mode. Avec Crédit actif, la troisième doit renvoyer `401` sans jeton. En cas de `404` ou `503`, vérifier la casse, la présence dans Eureka et la route directe avant de modifier le proxy.

## Repères dans le code

[application.properties](src/main/resources/application.properties) · [GatewayServiceApplicationTests.java](src/test/java/com/enset/gatewayservice/GatewayServiceApplicationTests.java)

[Retour au sommaire](../README.md#sommaire)
