# E-Bank · Crédits, Keycloak, Kafka et assistant Telegram (MCP)

Projet pédagogique · ENSET Mohammedia · Encadrant : Pr. Mohamed Youssfi

**Équipe :** Kawtar Khalouf · Sohail Charef · Hamza Elcadi

Parcours sécurisé de demande de crédit : dépôt depuis Angular ou Telegram, décision du conseiller, notification du client et suivi du statut.

> Usage local et données fictives uniquement. Ne jamais publier de jeton, clé ou secret.

## Architecture

![Architecture](docs/architecture.png)

| Composant | Port |
| --- | --- |
| Angular | 4200 |
| Keycloak | 8080 |
| Eureka | 8761 |
| Gateway | 9999 |
| Customer / EBank Service | 8056 / 8057 |
| EBank Bot | 8058 |
| Credit / Notification Service | 8059 / 8060 |
| Kafka | 9092 |

## Prérequis

JDK 21, Docker Desktop, Node.js 22.12+, Keycloak, un bot Telegram de test (@BotFather).

## Configuration de Keycloak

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

![Création du realm](docs/keycloak_creation_de_realm.png)
![Realm ebank](docs/keycloak_realm.png)
![Rôles](docs/keycloak_roles.png)
![Utilisateurs](docs/keycloak_users.png)
![Création du client](docs/keycloak_client0.png)
![Client Angular](docs/keycloak_clinet1.png)
![Mappers d’audience](docs/keycloak_client_scope.png)

L’export partiel du realm (Realm settings → Action → Partial export) n’inclut pas les utilisateurs. Vérifier qu’il ne contient aucun secret avant de le versionner.

![Export partiel](docs/realmExport.png)

## Variables d’environnement

| Variable | Services | Valeur |
| --- | --- | --- |
| `TELEGRAM_LINK_SECRET` | Customer, EBank, Credit, Bot | même chaîne aléatoire, 32 caractères minimum |
| `TELEGRAM_BOT_TOKEN` | Bot | jeton BotFather |
| `GEMINI_API_KEY`, `GEMINI_MODEL` | Bot | facultatif |
| `KEYCLOAK_ISSUER` | services protégés | par défaut `http://localhost:8080/realms/ebank` |
| `KAFKA_BOOTSTRAP_SERVERS` | Credit, Notification | `localhost:9092` |

Dans IntelliJ, saisir une variable par ligne, sans guillemets ni espaces.

## Lancement

```powershell
docker compose -f compose.kafka.yml up -d
```

Démarrer ensuite, dans l’ordre : Keycloak (port 8080), Discovery, Customer, EBank, Credit, Notification, Gateway, EBank Bot. Puis :

```powershell
cd ebank-ui
npm install
npm start
```

Ouvrir http://127.0.0.1:4200/#credits.

Topics Kafka : `credit.created` et `credit.decided`, clé = référence de la demande.

## Droits d’accès

| Fonction | Accès |
| --- | --- |
| Déposer et consulter ses demandes, notifications | CLIENT |
| Traiter les demandes, tableau de bord | CONSEILLER |
| Clients, comptes, assistant web | CONSEILLER |
| Appels internes et MCP | en-tête `X-Bot-Secret` |

## Commandes Telegram

| Commande | Effet |
| --- | --- |
| `/link CODE` | associer son compte (code créé dans Crédits → Telegram, 5 min) |
| `/credit` | préparer une demande |
| `/confirmer` / `/annuler` | déposer ou abandonner |
| `/statut REFERENCE` | statut d’une de ses demandes (extension choisie) |

La consultation libre des clients et comptes depuis Telegram et Discord est désactivée.

## Captures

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

## Scénarios à tester

1. Déposer une demande depuis Angular et une depuis Telegram avec `client-a`.
2. Arrêter Notification Service, traiter la demande avec le conseiller, redémarrer : la notification doit arriver.
3. Rejouer un événement, sans doublon attendu :
   `powershell -ExecutionPolicy Bypass -File .\notification-service\scripts\rejouer.ps1 -ClientId <sub de client-a>`
4. Vérifier que `client-b` ne voit pas les demandes de `client-a`.
5. Vérifier les refus : sans jeton (401), mauvais rôle (403).
6. `/credit` puis `/annuler` : aucune demande créée.

Tests automatisés : `.\mvnw.cmd test` et `npm run build` dans `ebank-ui`. L’ancien script `tests/verify.py` et la collection Postman nécessitent désormais un jeton.

Voir aussi [la recette](docs/RECETTE.md).
