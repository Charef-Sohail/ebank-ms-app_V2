# Notifications de décision

[Sommaire E-Bank](../README.md#sommaire) · [Installation](../README.md#lancement) · [Recette](../docs/RECETTE.md)

**notification-service** · `127.0.0.1:8060` · Consommation Kafka et boîte de réception Angular

Point d’entrée [NotificationServiceApplication.java](src/main/java/com/enset/notification/NotificationServiceApplication.java) · [Configuration](src/main/resources/application.properties) · [Dépendances](pom.xml)

## Traitement d’une décision

`DecisionListener` lit `credit.decided`. Le JSON doit porter `CREDIT_DECIDED`, un `eventId`, une référence UUID identique à la clé Kafka, un client, une décision finale, un motif et `occurredAt`. Le consommateur ignore et journalise les messages invalides.

La première réception crée une notification. Le contrôle de `eventId` et la contrainte unique en base protègent aussi les insertions concurrentes. Un rejeu conserve l’état de lecture. Les erreurs techniques réessayables entraînent des tentatives espacées de 3 secondes et peuvent bloquer une partition.

## Configuration

Démarrer Kafka, Eureka et Keycloak. Le module figure déjà dans le POM racine et le proxy Angular.

| Paramètre | Valeur locale ou usage |
| --- | --- |
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` |
| `NOTIFICATION_TOPIC` | `credit.decided` |
| `NOTIFICATION_GROUP` | `notification-service-group` |
| `NOTIFICATION_AUDIENCE` | `notification-service` |
| `NOTIFICATION_DB_PASSWORD` | Mot de passe H2 local, vide par défaut |

La base `jdbc:h2:file:./data/notifications` dépend du répertoire de travail. Garder ce dossier et le groupe entre deux exécutions. L’acquittement est effectué par enregistrement, avec auto-commit désactivé. `earliest` s’applique en l’absence d’offset valide.

## API du client

Préfixe Gateway `/NOTIFICATION-SERVICE`. Les trois opérations exigent `CLIENT` et utilisent le `sub` du JWT.

| Méthode et chemin direct | Résultat |
| --- | --- |
| `GET /notifications/moi` | Décisions par date décroissante |
| `GET /notifications/moi/non-lues` | Compteur, par exemple `{"count":1}` |
| `PATCH /notifications/moi/{eventId}/lue` | Vue avec `lue=true`. Événement absent ou étranger → `404` |

Utiliser l’identifiant d’événement pour la lecture et la référence de crédit pour retrouver le dossier. La cloche Angular reçoit les décisions. Telegram propose une consultation sur demande avec `/statut`.

## Reprise et rejeu

1. Démarrer ce module et attendre son inscription au groupe. L’arrêter seul, puis traiter une demande Telegram dans Angular.
2. Vérifier la publication dans `credit.decided`. Redémarrer ce module dans le même dossier, ouvrir la cloche du bon client et vérifier la référence.
3. Pour isoler le test de déduplication, exécuter depuis la racine sur des données fictives

```powershell
$client = Read-Host "sub Keycloak du client de test"
.\notification-service\scripts\rejouer.ps1 -ClientId $client
```

Le [script](scripts/rejouer.ps1) émet deux copies d’une même décision synthétique. Une seule ligne doit apparaître pour l’`eventId` affiché. Chaque nouvelle exécution sans paramètres supplémentaires génère de nouveaux UUID. Pour rejouer la décision réelle, conserver sa clé et son JSON d’origine selon la [recette](../docs/RECETTE.md).

## Exécution locale

Depuis la racine, avec le JDK 21 et les [variables du projet](../README.md#configuration) dans le terminal courant. Lancer le test et le serveur séparément.

```powershell
.\mvnw.cmd -pl notification-service test
.\mvnw.cmd -f notification-service/pom.xml spring-boot:run
```

## Contrôle rapide

`curl.exe -i http://127.0.0.1:8060/actuator/health` vérifie la santé du processus. Pour contrôler la consommation, vérifier aussi les journaux « Notification enregistrée » et « Rejeu ignoré » et comparer les identifiants dans la réponse Angular.

## Repères dans le code

[DecisionListener.java](src/main/java/com/enset/notification/DecisionListener.java) · [CreditDecision.java](src/main/java/com/enset/notification/CreditDecision.java) · [Notification.java](src/main/java/com/enset/notification/Notification.java) · [NotificationController.java](src/main/java/com/enset/notification/NotificationController.java) · [NotificationServiceTest.java](src/test/java/com/enset/notification/NotificationServiceTest.java)

[Retour au sommaire](../README.md#sommaire)
