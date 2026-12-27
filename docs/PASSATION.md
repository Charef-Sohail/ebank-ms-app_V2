> **Archive de développement.** Les consignes ci-dessous précèdent la livraison. Utiliser le [guide actuel](../README.md) pour la configuration, les comptes et les fonctionnalités disponibles.

# Passation · Keycloak et suivi Telegram

[Accueil](../README.md) · [Tests à réaliser](RECETTE.md)

**Ta mission** est de connecter Angular à Keycloak, de vérifier les autorisations des API et d’ajouter la consultation en lecture seule du statut d’un crédit dans Telegram. Le dépôt par `/credit` et `/confirmer` existe déjà. Préserve-le pendant l’intégration.

## 1. Préparer Keycloak

- [ ] Livrer une procédure reproductible de démarrage avec la version utilisée, un export du realm nettoyé et les étapes de création des utilisateurs fictifs. Ne pas publier de mots de passe, jetons, clés privées ou secrets de bot.
- [ ] Créer le realm `ebank` et les rôles de realm `CLIENT` et `CONSEILLER`. La casse compte. Utiliser des rôles exclusifs pour les comptes de recette.
- [ ] Créer un client public Angular, nom proposé `ebank-ui`. Utiliser Authorization Code avec PKCE S256. Configurer les origines Web, URL de retour et de déconnexion pour `http://127.0.0.1:4200`. Si l’équipe ouvre aussi `localhost:4200`, déclarer cette origine séparément. Ne pas placer de secret de client dans Angular.
- [ ] Configurer les audiences de l’access token. Pour le client, inclure `credit-service` et `notification-service`. Pour le conseiller, inclure au minimum `credit-service`. Tester aussi le refus du rôle conseiller sur les notifications avec une audience valide.
- [ ] Vérifier localement `iss`, `sub`, `aud`, `exp` et `realm_access.roles`. L’issuer doit correspondre exactement à la valeur des deux backends. Conserver les validations de signature, d’expiration et d’audience.

| Compte à créer | Rôle | Usage |
| --- | --- | --- |
| client-a | CLIENT | Dépose sur les deux canaux et reçoit la notification |
| client-b | CLIENT | Prouve l’isolation entre clients |
| conseiller-demo | CONSEILLER | Traite la demande et consulte les statistiques |

**Attention à l’identité.** Le champ `client` des crédits et événements correspond au `sub` du JWT. Il est distinct du nom d’utilisateur et de l’UUID du compte bancaire. Recréer un utilisateur Keycloak peut changer son `sub`. Utiliser des identités stables pendant toute la démonstration.

## 2. Brancher Angular

| Fichier | Travail concret |
| --- | --- |
| [package.json](../ebank-ui/package.json) | Choisir une intégration OIDC compatible Angular 20, versionner le lockfile et documenter la configuration publique. |
| [main.ts](../ebank-ui/src/main.ts) | Initialiser la session avant les appels protégés. Conserver l’intercepteur de chargement existant. Ajouter un intercepteur qui renouvelle le jeton et envoie l’access token Bearer aux seules routes d’API autorisées. |
| [app.ts](../ebank-ui/src/app.ts) et [app.html](../ebank-ui/src/app.html) | Remplacer l’identité de démonstration par le profil de session. Ajouter connexion et déconnexion. Préserver la navigation par fragment, notamment le retour vers `#credits`. |
| [credits.html](../ebank-ui/src/credits/credits.html) | Client uniquement pour dépôt, historique et association Telegram. Conseiller uniquement pour traitement et dashboard. Empêcher aussi l’ouverture programmatique du mauvais onglet et choisir un onglet initial permis. |
| [notification-bell.ts](../ebank-ui/src/notifications/notification-bell.ts) | Afficher la cloche uniquement au client connecté. Arrêter le polling à la déconnexion et vider le compteur et les données lors d’un changement d’utilisateur. |
| [proxy.json](../ebank-ui/proxy.json) | Conserver les préfixes `/CREDIT-SERVICE` et `/NOTIFICATION-SERVICE`. Redémarrer Angular après toute modification. |

Ne jamais placer le JWT dans l’URL ou dans les logs. Angular ne doit connaître ni le jeton BotFather ni `TELEGRAM_LINK_SECRET`. Une erreur 401 doit conduire à une reprise de session contrôlée. Une erreur 403 doit afficher un refus sans boucle de reconnexion.

## 3. Vérifier le backend

Les deux services comportent déjà des contrôles. Lire les [règles crédit](../credit-service/src/main/java/com/enset/credit/config/SecurityConfig.java) et les [règles notifications](../notification-service/src/main/java/com/enset/notification/SecurityConfig.java) avant de les modifier. Les tester via la Gateway et directement sur les ports 8059 et 8060.

| Identité | Préfixe Gateway | Routes |
| --- | --- | --- |
| CLIENT | /CREDIT-SERVICE | POST /credits, GET /credits/moi, GET /credits/moi/{reference}, POST /credits/moi/telegram/code |
| CONSEILLER | /CREDIT-SERVICE | GET /credits/conseiller, POST /credits/conseiller/{reference}/decision, GET /credits/conseiller/dashboard |
| CLIENT | /NOTIFICATION-SERVICE | GET /notifications/moi, GET /notifications/moi/non-lues, PATCH /notifications/moi/{eventId}/lue |
| Bot interne | Appel direct au service crédit | POST /internal/telegram/link et transport MCP /mcp avec X-Bot-Secret |

- [ ] Vérifier que le filtrage des données utilise le sujet du jeton. Un client ne choisit pas son identité dans le JSON.
- [ ] Conserver la protection des appels internes. Ne pas exposer le secret à Angular. Vérifier que la Gateway ne transforme pas une route interne en accès anonyme.
- [ ] Inventorier les API historiques clients, comptes, assistant et outils MCP. Documenter les accès nécessaires, protéger les routes encore ouvertes et tester les appels Feign et MCP après sécurisation. Décider ensemble des droits sur les anciennes fonctions de gestion.
- [ ] Vérifier que la déconnexion du client A suivie de la connexion de B dans le même navigateur ne montre aucune donnée de A.

## 4. Extension choisie · suivi Telegram via MCP

Contrat proposé : `/statut <reference-UUID>` dans une conversation privée. C’est une **nouvelle commande à implémenter**. Elle doit fonctionner pour les demandes Web et Telegram du client lié.

1. Dans [TelegramBot.java](../ebank-bot/src/main/java/com/enset/ebankbot/telegram/TelegramBot.java), ajouter la commande à l’aide et l’intercepter avant la conversation de crédit et Gemini. Utiliser l’identité Telegram de l’expéditeur fournie par Telegram. Accepter uniquement une référence UUID et préserver un éventuel brouillon.
2. Dans [CreditMcpClient.java](../ebank-bot/src/main/java/com/enset/ebankbot/telegram/CreditMcpClient.java), appeler un nouvel outil dédié, nom proposé `getMyCreditStatus`. Réutiliser le transport interne authentifié. Ne pas transmettre de `clientId` fourni par le texte du message.
3. Dans [CreditMcpTools.java](../credit-service/src/main/java/com/enset/credit/mcp/CreditMcpTools.java), exposer l’outil en lecture seule. Placer la résolution de l’association dans le package [telegram](../credit-service/src/main/java/com/enset/credit/telegram) car `TelegramLink` a une visibilité de package.
4. Résoudre `telegramId → TelegramLink.client`, puis utiliser [CreditRepository](../credit-service/src/main/java/com/enset/credit/repositories/CreditRepository.java) avec `findByReferenceAndClient(reference, client)`. Renvoyer uniquement la référence, le statut et la date de traitement si disponible. Pour une référence absente ou appartenant à un autre client, renvoyer le même message « Demande introuvable ».
5. Sans association, indiquer comment obtenir le code dans Angular. Si MCP est indisponible, répondre que le statut ne peut pas être vérifié. Cette opération ne doit créer ni demande, ni événement Kafka, ni notification.
6. Ajouter des tests Java pour référence mal formée, client non lié, demande propre, demande étrangère, service indisponible et absence d’écriture. Vérifier aussi les deux canaux et les trois statuts en démonstration.

## 5. Ordre de livraison proposé

| Commit suggéré | Critère pour passer au suivant |
| --- | --- |
| `feat(auth): configure Keycloak realm and demo roles` | Une autre machine peut créer les comptes et obtenir les audiences attendues |
| `feat(ui): integrate OIDC login and role-based navigation` | Les trois utilisateurs voient leur espace et la déconnexion efface les données |
| `test(auth): verify API roles and customer isolation` | Les contrôles 401, 403 et 404 sont reproduits hors interface |
| `feat(mcp): expose owner-scoped credit status lookup` | Le service refuse les références étrangères |
| `feat(telegram): add private credit status command` | La commande fonctionne de bout en bout sans écriture |
| `docs: record acceptance evidence` | Les captures anonymisées et résultats de la recette sont disponibles |

Avant de livrer, exécuter la [recette en binôme](RECETTE.md). Inscrire la version du realm et le commit testé. Ne pas valider une case sur la seule base d’une compilation.
