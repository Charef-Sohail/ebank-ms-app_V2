# Découverte des services

[Sommaire E-Bank](../README.md#sommaire) · [Installation](../README.md#lancement) · [Recette](../docs/RECETTE.md)

**discovery-service** · `127.0.0.1:8761` · Registre Eureka et résolution des instances

Point d’entrée [DiscoveryServiceApplication.java](src/main/java/com/enset/discoveryservice/DiscoveryServiceApplication.java) · [Configuration](src/main/resources/application.properties) · [Dépendances](pom.xml)

## Fonctionnement

Démarrer ce serveur en premier parmi les modules Java. Les applications clientes annoncent leur nom et leur adresse à Eureka. La Gateway utilise le registre pour router les requêtes et OpenFeign pour localiser `CUSTOMER-SERVICE` depuis le service comptes.

Le registre fonctionne seul, sans base de données, Kafka ni Keycloak. Les propriétés `register-with-eureka=false` et `fetch-registry=false` évitent qu’il s’enregistre lui-même ou recherche un autre registre. Le cache de réponse du serveur est actualisé toutes les 3 secondes.

## Instances attendues

| Groupe | Identifiants dans Eureka |
| --- | --- |
| Accès | `GATEWAY-SERVICE` |
| Socle | `CUSTOMER-SERVICE`, `EBANK-SERVICE` |
| Crédit | `CREDIT-SERVICE`, `NOTIFICATION-SERVICE` |
| Assistant | `EBANK-BOT` |

Angular, Keycloak et Kafka fonctionnent hors du registre. Le bot accède directement au serveur MCP de crédit sur le port 8059.

## Exécution locale

Depuis la racine, avec le JDK 21 et les [variables du projet](../README.md#configuration) dans le terminal courant. Lancer le test et le serveur séparément.

```powershell
.\mvnw.cmd -pl discovery-service test
.\mvnw.cmd -f discovery-service/pom.xml spring-boot:run
```

## Contrôle rapide

Ouvrir [Eureka](http://127.0.0.1:8761/) et vérifier `UP` pour chaque instance lancée. Pour lire le registre en JSON depuis PowerShell, exécuter

```powershell
(Invoke-RestMethod http://127.0.0.1:8761/eureka/apps -Headers @{Accept="application/json"}).applications.application.name
```

Une instance peut mettre quelques secondes à apparaître. Si elle reste absente, vérifier son démarrage et l’URL `http://localhost:8761/eureka/`. Une inscription ne prouve pas que le consommateur Kafka traite les messages.

[Capture du registre initial](../docs/eureka_discovery_service.png)

## Repères dans le code

[application.properties](src/main/resources/application.properties) · [DiscoveryServiceApplicationTests.java](src/test/java/com/enset/discoveryservice/DiscoveryServiceApplicationTests.java)

[Retour au sommaire](../README.md#sommaire)
