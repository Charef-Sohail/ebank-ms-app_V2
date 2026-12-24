# E-Bank — Notification Service

Ce module autonome écoute `credit.decided`, conserve une notification par `eventId` et sert la boîte de réception du client connecté. Il utilise Spring Boot 4.1.1, Java 17 ou 21, Spring Cloud 2025.1.3, Spring Kafka, JPA, H2 et Spring Security.

## Installation dans ebank-ms-app_V2

1. Extraire le dossier `notification-service` à côté de `credit-service`. Ne pas imbriquer deux dossiers du même nom.
2. Dans le pom.xml racine, ajouter une seule fois dans `<modules>` la ligne suivante.

```xml
<module>notification-service</module>
```

3. Recharger Maven dans IntelliJ. Depuis la racine du dépôt, exécuter les commandes suivantes dans PowerShell.

```powershell
.\mvnw.cmd -pl notification-service clean test
docker compose -f compose.kafka.yml up -d
docker compose -f compose.kafka.yml ps -a
```

4. Démarrer DiscoveryServiceApplication, puis NotificationServiceApplication. Choisir un répertoire de travail constant dans IntelliJ, idéalement le dossier notification-service. Lancer une seule instance locale. Pour accéder via le port 9999, démarrer également GatewayServiceApplication.
5. Vérifier `http://localhost:8060/actuator/health` et l'inscription NOTIFICATION-SERVICE sur `http://localhost:8761`. Le statut de santé ne garantit pas une réception Kafka. Tester le rejeu ci-dessous.

Avec le wrapper Maven, après compilation, le lancement autonome se fait aussi depuis la racine.

```powershell
.\mvnw.cmd -f notification-service/pom.xml spring-boot:run
```

## Contrat avec le groupe

- Kafka local sur localhost:9092, sujet credit.decided, groupe notification-service-group. Les variables KAFKA_BOOTSTRAP_SERVERS, NOTIFICATION_TOPIC et NOTIFICATION_GROUP permettent de les changer. Conserver le groupe et le dossier H2 entre deux démarrages.
- La clé Kafka est la référence UUID du crédit. Le JSON de CreditEvent doit porter CREDIT_DECIDED, un eventId UUID stable, le même identifiant de crédit dans reference, le sujet Keycloak dans client, un statut ACCEPTEE ou REFUSEE, un motif et un instant occurredAt. Les canaux ANGULAR et TELEGRAM sont acceptés.
- L'insertion JPA se termine avant le retour du listener. La contrainte unique protège les rejeux concurrents. Un rejeu conserve l'état de lecture. Les messages malformés ou incohérents sont ignorés et signalés dans les logs. Les erreurs techniques réessayables sont relancées à intervalle de 3 secondes et peuvent bloquer une partition. Pas de file de quarantaine dans cette version.
- H2 utilise ./data/notifications. Le mot de passe local est vide par défaut, configurable avec NOTIFICATION_DB_PASSWORD avant la première exécution. Ne pas versionner les fichiers H2. Utiliser des données fictives.
- Configurer KEYCLOAK_ISSUER si le realm diffère de http://localhost:8080/realms/ebank. Le JWT doit porter le rôle CLIENT dans realm_access.roles et l'audience notification-service (variable NOTIFICATION_AUDIENCE). Prévoir l'audience côté Keycloak avec le responsable sécurité. L'identité provient exclusivement de sub. Le décodeur simulé est limité aux tests.

## API pour Angular

Ajouter cette entrée dans ebank-ui/proxy.json avant la dernière entrée puis redémarrer Angular.

```json
"/NOTIFICATION-SERVICE/**": { "target": "http://127.0.0.1:9999" },
```

Préfixe via la Gateway : `/NOTIFICATION-SERVICE`. Accès direct local : `http://localhost:8060`. Les trois méthodes utilisent un jeton Bearer.

| Méthode | Chemin | Réponse |
|---|---|---|
| GET | /notifications/moi | Liste par date de décision décroissante |
| GET | /notifications/moi/non-lues | {"count":1} |
| PATCH | /notifications/moi/{eventId}/lue | Notification mise à jour, sans corps de requête |

Chaque objet contient eventId, reference, statut, message, motif, decisionDate et lue. Une notification étrangère ou absente renvoie 404. L'interface Angular et son intercepteur JWT restent dans ebank-ui.

## Tests et démonstration

Les quatre tests Maven utilisent H2 mémoire, l'API HTTP réelle et un décodeur JWT simulé. Ils appellent directement le listener, sans connexion à Docker. Ils couvrent le rejeu après lecture, l'isolation des clients, les accès interdits et les événements invalides.

Pour la démonstration sur le broker local, utiliser un client de démonstration. Le script écrit deux exemplaires du même événement fictif sur le vrai topic local. Il ne crée pas de demande dans credit-service. Ne jamais passer le jeton à la place du sujet.

1. Lancer le service au moins une fois et attendre l'affectation des partitions. Arrêter uniquement NotificationServiceApplication.
2. Faire traiter une demande réelle de démonstration depuis l'espace conseiller. Pour tester en plus la déduplication, lancer depuis la racine du projet la commande suivante avec le sub du client.

```powershell
.\notification-service\scripts\rejouer.ps1 -ClientId "SUB-DU-CLIENT"
```

3. Redémarrer le service avec le même groupe et le même répertoire. Chercher les logs « Notification enregistrée » et « Rejeu ignoré ». Chaque exécution du script génère un nouvel eventId. Pour réutiliser le précédent, passer aussi -EventId et -Reference avec les UUID affichés.
4. Avec un jeton client disponible dans la variable locale EBANK_TOKEN, vérifier la boîte de réception et la lecture.

```powershell
$headers = @{ Authorization = "Bearer $env:EBANK_TOKEN" }
$url = "http://localhost:8060/notifications/moi"
$items = Invoke-RestMethod $url -Headers $headers
$items | Format-Table eventId, reference, statut, lue
Invoke-RestMethod "$url/non-lues" -Headers $headers
$id = Read-Host "eventId a marquer comme lu"
Invoke-RestMethod "$url/$id/lue" -Headers $headers -Method Patch
Invoke-RestMethod "$url/non-lues" -Headers $headers
```

Le même eventId doit apparaître une seule fois. Une nouvelle lecture du même élément ne doit pas décrémenter deux fois le compteur.
