> **Archive de développement.** Les consignes ci-dessous précèdent la livraison. Utiliser le [guide actuel](README.md) pour la configuration, les comptes et les fonctionnalités disponibles.

# E-Bank · Crédits, assistant MCP et notifications

Projet pédagogique de groupe · ENSET Mohammedia · Base initiale de Sohail Charef.

**Pour reprendre le projet**, commencer par le [guide du coéquipier](docs/PASSATION.md). Après intégration, suivre le [scénario de recette](docs/RECETTE.md) avec deux clients et un conseiller. Les cases restent ouvertes tant que la démonstration n’a pas été réalisée.

| Périmètre | État du dépôt examiné | Responsable |
| --- | --- | --- |
| Crédit et tableau de bord | Dépôt Angular, décisions, historique et indicateurs présents | Sohail |
| Telegram et MCP | Association, conversation et dépôt après confirmation présents | Sohail |
| Kafka et notifications | Outbox, producteur, consommateur, API et cloche Angular présents | Sohail |
| Keycloak et droits | Contrôles JWT dans les services crédit et notifications. Connexion Angular, rôles, audiences et tests réels à terminer | Coéquipier |
| Extension choisie | Consultation du statut de ses propres crédits depuis Telegram à développer | Coéquipier |
| Recette | Parcours réel avec Keycloak, rejeu et captures à valider ensemble | Groupe |

> Utiliser uniquement des données fictives et des bots privés. Ne pas exposer les services locaux sur Internet. Les services historiques clients et comptes doivent faire partie de la revue de sécurité. L’identité bancaire vient du champ `sub` du jeton validé.

## Architecture du parcours cible

Les flèches en pointillés indiquent le travail restant sur la connexion et le suivi Telegram.

```mermaid
flowchart TD
  UI["Angular · 4200"] -. "OIDC + PKCE" .-> KC["Keycloak · 8080"]
  UI -->|"JWT"| GW["Gateway · 9999"]
  GW --> CR["Credit Service · 8059"]
  GW --> NS["Notification Service · 8060"]
  GW --> BASE["Clients · 8056 et comptes · 8057"]
  GW --> BOT["EBank Bot · 8058"]
  GW --> EU["Eureka · 8761"]
  TG["Telegram privé"] --> BOT
  BOT -->|"Association puis dépôt MCP confirmé"| CR
  BOT -. "Suivi MCP à développer" .-> CR
  CR -->|"Validation JWT"| KC
  NS -->|"Validation JWT"| KC
  CR --> DB[("H2 · crédits, liens et outbox")]
  DB -->|"Après commit"| PUB["Relais du service crédit"]
  PUB -->|"credit.created et credit.decided"| K["Kafka · 9092"]
  K -->|"credit.decided"| NS
  NS --> NDB[("H2 · notifications uniques par eventId")]
```

## Démarrer en local

Prérequis conseillés sous Windows : Git, JDK 21 pour IntelliJ et Maven, Docker Desktop avec Compose, Node.js 22.12+ de la branche 22 et npm. Ouvrir le dépôt racine dans IntelliJ. Les exemples PowerShell partent de cette racine.

**Point Maven à corriger.** Dans la version examinée de `main`, le dossier `notification-service` existe mais le POM racine s’arrête à `credit-service`. Si elle manque encore, ajouter cette ligne une seule fois dans `<modules>`, puis recharger Maven. En attendant, importer le POM du service séparément et utiliser `-f` comme ci-dessous.

```xml
<module>notification-service</module>
```

### 1. Vérifier les outils et démarrer Kafka

```powershell
.\mvnw.cmd -v
docker compose -f compose.kafka.yml up -d
docker compose -f compose.kafka.yml ps -a
docker exec ebank-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:29092 --list
```

Attendre que le broker soit sain et que `kafka-init` sorte avec le code 0. Les topics attendus sont `credit.created` et `credit.decided`. Les applications IntelliJ utilisent `localhost:9092`, les outils dans Docker utilisent `kafka:29092`. Le relais lit l’outbox après validation en base et conserve l’événement en cas d’échec d’envoi. La clé Kafka est la référence du crédit. Chaque événement possède un `eventId` distinct qui reste identique en cas de rejeu.

### 2. Configurer les services dans IntelliJ

Dans **Run → Edit Configurations → Environment variables**, renseigner les variables sur les applications concernées. Ne pas versionner de secrets ni de configurations IntelliJ contenant des valeurs privées.

| Variable | Où la définir | Valeur locale ou usage |
| --- | --- | --- |
| `KEYCLOAK_ISSUER` | Crédit et notifications | `http://localhost:8080/realms/ebank` par défaut |
| `CREDIT_AUDIENCE` | Crédit | `credit-service` |
| `NOTIFICATION_AUDIENCE` | Notifications | `notification-service` |
| `TELEGRAM_LINK_SECRET` | Crédit **et** bot | Même secret aléatoire privé d’au moins 32 caractères |
| `TELEGRAM_BOT_TOKEN` | Bot | Jeton BotFather de test |
| `KAFKA_BOOTSTRAP_SERVERS` | Crédit et notifications | `localhost:9092` |
| `NOTIFICATION_GROUP` | Notifications | `notification-service-group`, stable entre redémarrages |
| `NOTIFICATION_TOPIC` | Notifications | `credit.decided` |

Le secret interservices ne doit jamais être envoyé dans Telegram. Seul le code temporaire obtenu dans Angular est envoyé au bot. Gemini et Discord sont facultatifs pour le parcours de crédit par commandes.

### 3. Ordre de lancement

1. Démarrer Keycloak avec le realm décrit dans la [passation](docs/PASSATION.md). Préparer `client-a`, `client-b` et `conseiller-demo`. Ce sont des comptes proposés, à créer localement.
2. Démarrer Discovery Service et ouvrir [Eureka](http://localhost:8761).
3. Démarrer Customer Service, EBank Service, Credit Service et Notification Service. Conserver les mêmes dossiers de travail pour les bases H2 fichier. Vérifier [crédit](http://127.0.0.1:8059/actuator/health) et [notifications](http://127.0.0.1:8060/actuator/health).
4. Démarrer Gateway Service puis EBank Bot. Vérifier les inscriptions Eureka avant d’utiliser Angular. Un seul processus doit lire les messages du bot.
5. Dans un terminal séparé, lancer Angular.

```powershell
cd ebank-ui
npm ci
npm start
```

Ouvrir [Crédits](http://127.0.0.1:4200/#credits). L’accès aux données protégées nécessite l’intégration OIDC. Un écran qui s’affiche ou un statut Actuator UP ne prouvent pas que le dépôt fonctionne.

### 4. Tests avant démonstration

```powershell
.\mvnw.cmd -pl credit-service test
.\mvnw.cmd -f notification-service/pom.xml test
.\mvnw.cmd -pl ebank-bot test
cd ebank-ui
npm run build
```

Les tests Java avec JWT simulés et le build Angular ne couvrent pas le parcours complet. Ne pas considérer la recette terminée sans [les contrôles réels et les captures](docs/RECETTE.md). Voir aussi les guides [crédit](credit-service/README.md) et [notifications](notification-service/README.md).

## Projet initial et ressources du cours

![Vue d'ensemble Angular](docs/overview.png)

| Partie | Fonctionnalités | Cours |
| --- | --- | --- |
| 1 | Clients, comptes, H2, Eureka, Gateway, OpenFeign, Resilience4J, Swagger | [Vidéo 1](https://www.youtube.com/watch?v=cdFz3VemT1Q) |
| 2 | Spring AI, Gemini, MCP Streamable HTTP, mémoire, REST, Telegram et Discord | [Vidéo 2](https://www.youtube.com/watch?v=JHvxSZTWSsY) |
| 3 | Tableau de bord Angular, création, recherche, filtres, pagination, détails et assistant | [Vidéo 3](https://www.youtube.com/watch?v=wDheR7_2jkQ) |


## Utiliser l'assistant

**Sans clé** le bot exécute trois commandes déterministes sur les véritables outils MCP. Tester « Liste les clients », « Liste les comptes » et « Solde total ». Dans ce mode, le flux HTTP émet le résultat en une seule fois. Il ne s'agit pas d'un modèle de langage.

**Avec Gemini** Spring AI utilise un modèle, une mémoire par conversation et les quatre outils de lecture. Les services clients et comptes publient également un outil d'enregistrement, exclu des outils proposés au modèle. Pour les créations, utiliser les formulaires ou les API. Le modèle est configurable selon les modèles accessibles sur le compte Google. Une clé OpenAI n'est pas compatible avec cette configuration.

Définir uniquement les variables nécessaires dans le terminal de lancement avant de démarrer. Utiliser le gestionnaire de variables de l'IDE ou cette fonction PowerShell pour éviter d'inscrire les clés dans l'historique.

```powershell
function Read-EbankSecret([string]$Label) {
    $secret = Read-Host $Label -AsSecureString
    return [System.Net.NetworkCredential]::new('', $secret).Password
}
$env:GEMINI_API_KEY = Read-EbankSecret "Cle Gemini"
$env:GEMINI_MODEL = Read-Host "Identifiant du modele Gemini disponible"
$env:TELEGRAM_BOT_TOKEN = Read-EbankSecret "Jeton Telegram"
$env:DISCORD_BOT_TOKEN = Read-EbankSecret "Jeton Discord"
```

- **Telegram** — Créer un bot de test avec BotFather. Configurer son jeton et utiliser le mode long polling sans webhook ni second consommateur. Envoyer « Liste les clients » en privé. Les messages de groupe sont ignorés.
- **Discord** — Créer un bot de test avec le [portail développeur](https://discord.com/developers/applications), autoriser Message Content Intent, l'inviter sur un serveur privé avec les droits de lire le salon et d'envoyer des messages. Envoyer `!bank Liste les clients` dans le salon ou écrire en privé. Le connecteur utilise JDA directement. L'historique est séparé par salon et auteur.
- **HTTP** — Tester [la réponse classique](http://127.0.0.1:9999/EBANK-BOT/chat?query=clients&conversationId=demo) puis [le flux](http://127.0.0.1:9999/EBANK-BOT/chatStream?query=clients&conversationId=demo). La route de streaming fournit du texte brut. Utiliser une valeur distincte de `conversationId` par discussion.

![Chat Angular et MCP](docs/chat.png)

## Vérifier les trois parties initiales

1. Attendre l’enregistrement des services dans Eureka. Au premier démarrage, les routes dynamiques peuvent retourner 404 quelques secondes.
2. Importer [la collection Postman](tests/Ebank.postman_collection.json). Exécuter « Comptes » avant « Compte et titulaire » pour remplir la variable `accountId`. Les deux POST ajoutent des données.
3. Pour une vérification automatisée sans écriture, exécuter `py -3 tests/verify.py` ou `python3 tests/verify.py` avec Python 3.10+ depuis la racine. Le script vérifie OpenFeign, les deux sessions MCP, les listes et le bot en mode sans clé.
4. Dans Angular, créer un client, ouvrir son compte, le rechercher et vérifier le détail. Les listes affichent les références abrégées et la fenêtre de détail donne l'UUID entier.
5. Tester les serveurs MCP dans un client Streamable HTTP sur `http://127.0.0.1:8056/mcp` et `http://127.0.0.1:8057/mcp`. Les outils sont `getAllCustomers`, `getCustomerById`, `saveCustomer`, `getAllBankAccounts`, `getBankAccountById` et `saveBankAccount`.
6. En lancement manuel, arrêter le service client. Relire un compte par son UUID via Postman. Le titulaire devient `Not Available`. La création d'un compte doit renvoyer 503 et laisser la liste inchangée. Un identifiant client inconnu renvoie 404 lorsque le service est joignable. Redémarrer le service client puis le bot pour réinitialiser la session MCP.


