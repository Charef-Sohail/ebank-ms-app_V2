# Ebank · Microservices, assistant MCP et interface Angular

Projet pédagogique de Sohail Charef — ENSET Mohammedia.

![Vue d'ensemble Angular](docs/overview.png)

Ce dépôt couvre les trois parties du cours. Le jeu de données local contient initialement **3 clients, 15 comptes et 110 430 MAD**. Chaque base H2 est réinitialisée quand son service redémarre. Les identifiants de comptes sont générés à chaque lancement.

| Partie | Fonctionnalités | Cours |
| --- | --- | --- |
| 1 | Clients, comptes, H2, Eureka, Gateway, OpenFeign, Resilience4J, Swagger | [Vidéo 1](https://www.youtube.com/watch?v=cdFz3VemT1Q) |
| 2 | Spring AI, Gemini, MCP Streamable HTTP, mémoire, REST, Telegram et Discord | [Vidéo 2](https://www.youtube.com/watch?v=JHvxSZTWSsY) |
| 3 | Tableau de bord Angular, création, recherche, filtres, pagination, détails et assistant | [Vidéo 3](https://www.youtube.com/watch?v=wDheR7_2jkQ) |

> **Usage local et données fictives uniquement.** Les API de cette version sont sans authentification. Un identifiant de conversation organise la mémoire et ne prouve aucune identité. L'activation de Gemini ou des bots peut transmettre des données de démonstration à des tiers. Utiliser uniquement des bots de test privés. Ne jamais publier un jeton dans Git.


## Architecture

```mermaid
flowchart TD
    Angular["Angular · 4200"] --> Gateway["Gateway · 9999"]
    Gateway --> Customers["Clients · 8056"]
    Gateway --> Accounts["Comptes · 8057"]
    Accounts -->|OpenFeign| Customers
    Customers --> H2C[(H2 clients)]
    Accounts --> H2A[(H2 comptes)]
    Gateway --> Bot["Assistant · 8058"]
    Telegram --> Bot
    Discord --> Bot
    Bot -->|MCP| Customers
    Bot -->|MCP| Accounts
    Bot -->|facultatif| Gemini
    Gateway -.-> Eureka["Eureka · 8761"]
    Bot -.-> Eureka
    Customers -.-> Eureka
    Accounts -.-> Eureka
```

| Service | Accès direct |
| --- | --- |
| Angular 20 | [Vue d'ensemble](http://127.0.0.1:4200) |
| Registre | [Eureka](http://127.0.0.1:8761) |
| Clients | [Swagger](http://127.0.0.1:8056/swagger-ui/index.html) |
| Comptes | [Swagger](http://127.0.0.1:8057/swagger-ui/index.html) |
| Assistant | [Swagger](http://127.0.0.1:8058/swagger-ui/index.html) |
| Gateway | [Clients](http://127.0.0.1:9999/CUSTOMER-SERVICE/customers) · [Comptes](http://127.0.0.1:9999/EBANK-SERVICE/accounts) · [Mode du bot](http://127.0.0.1:9999/EBANK-BOT/mode) |

## Utiliser l'assistant

**Sans clé** le bot exécute trois commandes déterministes sur les véritables outils MCP. Tester « Liste les clients », « Liste les comptes » et « Solde total ». Dans ce mode, le flux HTTP émet le résultat en une seule fois. Il ne s'agit pas d'un modèle de langage.

**Avec Gemini** Spring AI utilise un modèle, une mémoire par conversation et les quatre outils de lecture. Chaque microservice publie également un outil d'enregistrement, exclu des outils proposés au modèle. Pour les créations, utiliser les formulaires ou les API. Le modèle est configurable selon les modèles accessibles sur le compte Google. Une clé OpenAI n'est pas compatible avec cette configuration.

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

## Vérifier le projet

1. Attendre que les quatre applications clientes d'Eureka soient enregistrées. Au premier démarrage, les routes dynamiques peuvent retourner 404 quelques secondes.
2. Importer [la collection Postman](tests/Ebank.postman_collection.json). Exécuter « Comptes » avant « Compte et titulaire » pour remplir la variable `accountId`. Les deux POST ajoutent des données.
3. Pour une vérification automatisée sans écriture, exécuter `py -3 tests/verify.py` ou `python3 tests/verify.py` avec Python 3.10+ depuis la racine. Le script vérifie OpenFeign, les deux sessions MCP, les listes et le bot en mode sans clé.
4. Dans Angular, créer un client, ouvrir son compte, le rechercher et vérifier le détail. Les listes affichent les références abrégées et la fenêtre de détail donne l'UUID entier.
5. Tester les serveurs MCP dans un client Streamable HTTP sur `http://127.0.0.1:8056/mcp` et `http://127.0.0.1:8057/mcp`. Les outils sont `getAllCustomers`, `getCustomerById`, `saveCustomer`, `getAllBankAccounts`, `getBankAccountById` et `saveBankAccount`.
6. En lancement manuel, arrêter le service client. Relire un compte par son UUID via Postman. Le titulaire devient `Not Available`. La création d'un compte doit renvoyer 503 et laisser la liste inchangée. Un identifiant client inconnu renvoie 404 lorsque le service est joignable. Redémarrer le service client puis le bot pour réinitialiser la session MCP.

### Limites et suite en groupe

Les données sont volatiles. Redémarrer les services métiers ensemble pour repartir d'un jeu cohérent. Les soldes utilisent le modèle pédagogique existant. Ne pas réutiliser ce stockage pour des transactions réelles. Les API et les bots donnent accès aux données fictives de la démonstration. Ne pas exposer cette version sur Internet.

Le parcours de crédit, les rôles Keycloak, l'association Telegram vérifiée, Kafka, les notifications, le tableau de bord conseiller et l'extension sont réservés au travail complémentaire en groupe.
