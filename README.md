# E-Bank · Crédits, Keycloak, Kafka et assistant Telegram (MCP)

Projet pédagogique · ENSET Mohammedia · Encadrant : Pr. Mohamed Youssfi

**Équipe :** Kawtar Khallouf · Sohail Charef · Hamza Elcadi

Parcours sécurisé de demande de crédit : dépôt depuis Angular ou Telegram, décision du conseiller, notification du client et suivi du statut.

> Usage local et données fictives uniquement. Ne jamais publier de jeton, clé ou secret.

## Sommaire

[Architecture](#architecture) · [Configuration](#configuration) · [Lancement](#lancement) · [Validation](#validation) · [Captures](#captures)

Chaque lien de la première colonne ouvre le guide du module, avec sa configuration, ses interfaces et les contrôles à effectuer.

| Guide | Port | Responsabilité |
| --- | --- | --- |
| [discovery-service](discovery-service/README.md) | 8761 | Registre Eureka et résolution des instances |
| [gateway-service](gateway-service/README.md) | 9999 | Routage dynamique des appels Angular |
| [customer-service](customer-service/README.md) | 8056 | Fiches clients et vérification du titulaire |
| [ebank-service](ebank-service/README.md) | 8057 | Comptes bancaires et consultation du titulaire via OpenFeign |
| [credit-service](credit-service/README.md) | 8059 | Dépôts Angular et Telegram, décisions, indicateurs et événements |
| [notification-service](notification-service/README.md) | 8060 | Consommation Kafka et boîte de réception Angular |
| [ebank-bot](ebank-bot/README.md) | 8058 | Conversation Telegram, appels MCP et assistant conseiller |
| [ebank-ui](ebank-ui/README.md) | 4200 | Espaces client et conseiller, authentification et notifications |

## Architecture

![Architecture E-Bank](docs/architecture.png)

- **Angular** obtient un jeton auprès de Keycloak (8080). Le proxy transmet la demande à la Gateway qui résout Crédit via Eureka.
- **Telegram** utilise le code généré par Angular pour associer une identité. Après confirmation, le bot dépose la demande par MCP. L’extension `/statut` interroge le même service en lecture seule.
- **Décision**. Crédit enregistre le dossier et l’événement ensemble. Le relais publie sur Kafka (9092). Notifications consomme les décisions et Angular affiche la cloche du client.

## Configuration

Prévoir le JDK 21, Docker avec Compose, Node.js 22.12+, npm, une distribution locale Keycloak et un bot de test créé via BotFather. Le dépôt inclut le wrapper Maven et le [fichier Compose Kafka](compose.kafka.yml). Le premier démarrage nécessite le téléchargement des dépendances.

### Keycloak

Depuis le dossier Keycloak, lancer `.\bin\kc.bat start-dev` sous Windows, puis ouvrir [la console](http://localhost:8080/). Configurer le compte d’administration local au premier démarrage. Le projet fournit des captures de configuration. Le realm doit être créé manuellement.

1. Créer le realm `ebank` et les rôles de realm `CLIENT` et `CONSEILLER`.
2. Créer le client `ebank-ui` : public, Standard flow, PKCE `S256`.
3. Redirect URIs et post logout : `http://127.0.0.1:4200/*`. Web origins : `http://127.0.0.1:4200`.
4. Dans `ebank-ui-dedicated`, ajouter quatre mappers **Audience** (Included Custom Audience, access token) : `credit-service`, `notification-service`, `customer-service`, `ebank-service`.
5. Créer les comptes (e-mail vérifié, mot de passe non temporaire choisi localement) :

| Utilisateur | Rôle |
| --- | --- |
| `client-a` | CLIENT |
| `client-b` | CLIENT |
| `conseiller-c` | CONSEILLER |

Après connexion, vérifier les rôles dans `realm_access.roles` et les audiences dans `aud`. La [capture des mappers](docs/keycloak_client_scope.png) illustre une étape intermédiaire. Configurer les quatre audiences de la liste, y compris celles des clients et comptes.

<details>
<summary>Voir les captures de configuration Keycloak</summary>

![Création du realm](docs/keycloak_creation_de_realm.png)
![Realm ebank](docs/keycloak_realm.png)
![Rôles](docs/keycloak_roles.png)
![Utilisateurs](docs/keycloak_users.png)
![Création du client](docs/keycloak_client0.png)
![Client Angular](docs/keycloak_clinet1.png)
![Mappers d’audience](docs/keycloak_client_scope.png)

L’export partiel du realm (Realm settings → Action → Partial export) n’inclut pas les utilisateurs. Vérifier qu’il ne contient aucun secret avant de le versionner.

![Export partiel](docs/realmExport.png)

</details>

### Variables d’environnement

| Variable | Services | Valeur |
| --- | --- | --- |
| `TELEGRAM_LINK_SECRET` | Customer, EBank, Credit, Bot | même chaîne aléatoire, 32 caractères minimum |
| `TELEGRAM_BOT_TOKEN` | Bot | jeton BotFather |
| `GEMINI_API_KEY`, `GEMINI_MODEL` | Bot | facultatif |
| `KEYCLOAK_ISSUER` | services protégés | par défaut `http://localhost:8080/realms/ebank` |
| `KAFKA_BOOTSTRAP_SERVERS` | Credit, Notification | `localhost:9092` |

Dans IntelliJ, saisir une variable par ligne, sans guillemets ni espaces.

Pour créer une valeur aléatoire commune sous PowerShell, exécuter une seule fois dans une session privée, puis reporter la même valeur dans les quatre configurations locales.

```powershell
$bytes = New-Object byte[] 32
$rng = [Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($bytes)
$rng.Dispose()
$env:TELEGRAM_LINK_SECRET = [Convert]::ToBase64String($bytes)
```

Une variable `$env:` est limitée au terminal et à ses processus enfants. Ne pas générer quatre secrets différents. Ne pas copier ce secret dans la commande Telegram `/link`.

## Lancement

### 1. Démarrer et vérifier Kafka

Depuis la racine du projet, dans PowerShell

```powershell
docker compose -f compose.kafka.yml up -d
docker compose -f compose.kafka.yml ps -a
docker compose -f compose.kafka.yml logs kafka-init
docker exec ebank-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:29092 --list
```

Le broker doit devenir sain et `kafka-init` terminer avec le code 0. Apache Kafka 4.1.2 fonctionne en mode KRaft local. Les applications utilisent `localhost:9092` et les commandes dans le conteneur `kafka:29092`. Les deux topics ont chacun trois partitions et un facteur de réplication de 1.

| Topic | Producteur | Clé | Destination |
| --- | --- | --- | --- |
| `credit.created` | Crédit, après dépôt | UUID du crédit | Flux des créations |
| `credit.decided` | Crédit, après décision | UUID du crédit | Groupe `notification-service-group` |

### 2. Lancer les sept applications Spring Boot

Avec Keycloak actif, exécuter chaque ligne dans un terminal distinct à la racine, avec ses variables. Dans IntelliJ, les classes de démarrage sont accessibles depuis chaque guide. Garder les mêmes dossiers de travail pour les bases H2 fichier.

```powershell
.\mvnw.cmd -f discovery-service/pom.xml spring-boot:run
.\mvnw.cmd -f customer-service/pom.xml spring-boot:run
.\mvnw.cmd -f ebank-service/pom.xml spring-boot:run
.\mvnw.cmd -f credit-service/pom.xml spring-boot:run
.\mvnw.cmd -f notification-service/pom.xml spring-boot:run
.\mvnw.cmd -f gateway-service/pom.xml spring-boot:run
.\mvnw.cmd -f ebank-bot/pom.xml spring-boot:run
```

Contrôler [Eureka](http://127.0.0.1:8761/), [Crédit](http://127.0.0.1:8059/actuator/health), [Notifications](http://127.0.0.1:8060/actuator/health) et [le bot via la Gateway](http://127.0.0.1:9999/EBANK-BOT/mode).

### 3. Démarrer Angular

```powershell
cd ebank-ui
npm ci
npm start
```

Ouvrir [l’espace Crédits](http://127.0.0.1:4200/#credits). Pour arrêter la pile, interrompre les processus applicatifs puis exécuter `docker compose -f compose.kafka.yml down` depuis la racine. Conserver le volume Kafka pour la reprise.

### Droits d’accès

| Fonction | Accès |
| --- | --- |
| Déposer et consulter ses demandes, notifications | CLIENT |
| Traiter les demandes, tableau de bord | CONSEILLER |
| Clients, comptes, assistant web | CONSEILLER |
| Appels internes et MCP | en-tête `X-Bot-Secret` |

### Commandes Telegram

| Commande | Effet |
| --- | --- |
| `/link CODE` | associer son compte (code créé dans Crédits → Telegram, 5 min) |
| `/credit` | préparer une demande |
| `/confirmer` / `/annuler` | déposer ou abandonner |
| `/statut REFERENCE` | statut d’une de ses demandes (extension choisie) |

La consultation libre des clients et comptes depuis Telegram et Discord est désactivée.

## Validation

Suivre la [recette détaillée](docs/RECETTE.md) dans trois sessions séparées. Les résultats ci-dessous sont les critères de validation.

| Action | Résultat attendu |
| --- | --- |
| A dépose sur Angular puis sur Telegram | Deux références distinctes, même titulaire, deux créations Kafka |
| A interrompt une autre demande avant confirmation | Aucun dossier supplémentaire |
| B consulte la référence de A | `404`. Un appel anonyme à l’historique renvoie `401` |
| A tente de consulter les indicateurs ou de décider | `403` dans les deux cas |
| Arrêter Notifications, faire accepter le dossier Telegram avec motif | Compteurs actualisés, statut final visible, seconde décision refusée (`409`) |
| Relancer Notifications puis rejouer la décision à `eventId` constant | Une notification unique, état de lecture conservé |
| Utiliser `/statut` sur un dossier personnel puis étranger | Statut du premier, aucune information sur le second |

À la racine, `.\mvnw.cmd test` lance les tests Java. Dans `ebank-ui`, `npm run build` contrôle la compilation. Les anciens exemples Postman et `tests/verify.py` nécessitent une adaptation aux jetons et rôles actuels.

## Captures

### Décision du conseiller et suivi client

Extraits de la démonstration du 26 décembre 2026. Le dossier Telegram de 20 000 MAD sur 24 mois est accepté. La demande Web de 10 000 MAD sur 12 mois reste en attente.

| Avant la décision | Après la décision |
| --- | --- |
| ![Deux demandes en attente](docs/demo/232.jpg) | ![Une acceptation et une attente](docs/demo/274.jpg) |
| [Notification dans Angular](docs/demo/350.jpg) | [Historique du client](docs/demo/528.jpg) |

### Connexion et espace client
![Sans session](docs/frontend_credits.png)
![Connexion](docs/frontend_login.png)
![Espace client](docs/fronten_credit_after_login.png)

### Telegram
![Code d’association](docs/telegram_token.png)
![Association](docs/telgrame_link.png)
![Saisie](docs/telegrame_credit1.png)
![Récapitulatif](docs/telegrame_credit2.png)
![Confirmation](docs/telegrame_credit3.png)
![Statut](docs/telegrame_statut.png)

### Demandes, conseiller et Kafka
![Mes demandes](docs/telegrame_credit_4.png)
![Tableau de bord](docs/conseiller_credit.png)
![Demandes à traiter](docs/conseiller_credit2.png)
![Événement Kafka](docs/kafka_notification.png)

### Socle initial (avant protection des API)
![Eureka](docs/eureka_discovery_service.png)
![Swagger clients](docs/customerservice%20sawger.png)
![Swagger comptes](docs/ebank_service_swager.png)
![Gateway clients](docs/gateway_to_customers.png)
![Gateway comptes](docs/gateway_to_accounts.png)
![Assistant](docs/chat.png)
![Vue d’ensemble](docs/overview.png)
![OpenFeign](docs/account_id_customer.png)
![Tolérance aux pannes](docs/ebank_service_tolerance_en_panne.png)

[Retour au sommaire](#sommaire)
