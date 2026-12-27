# Assistant web et bot Telegram

[Sommaire E-Bank](../README.md#sommaire) · [Installation](../README.md#lancement) · [Recette](../docs/RECETTE.md)

**ebank-bot** · `127.0.0.1:8058` · Conversation Telegram, appels MCP et assistant conseiller

Point d’entrée [EbankBotApplication.java](src/main/java/com/enset/ebankbot/EbankBotApplication.java) · [Configuration](src/main/resources/application.properties) · [Dépendances](pom.xml)

## Démarrage et dépendances

Lancer Clients, Comptes et Crédit avant le bot. Les connexions MCP utilisent les ports locaux 8056, 8057 et 8059. Configurer `TELEGRAM_LINK_SECRET` (au moins 32 caractères) comme sur les trois serveurs. `TELEGRAM_BOT_TOKEN` active le polling Telegram. Sans ce jeton, le canal Telegram est désactivé.

Le parcours crédit utilise des commandes explicites et fonctionne sans Gemini. Pour l’assistant web, `GEMINI_API_KEY` et `GEMINI_MODEL` permettent de configurer le modèle. La valeur `local-demo` de la clé sélectionne le mode MCP local.

## Dépôt en conversation privée

| Entrée | Comportement |
| --- | --- |
| `/link CODE` | Envoie le code obtenu dans Angular à `POST /internal/telegram/link` |
| `/credit` | Démarre un brouillon de cinq minutes en mémoire |
| `20000` puis `24` | Montant en MAD, durée en mois et récapitulatif |
| `/confirmer` | Appelle `submitTelegramCredit` via MCP puis retourne la référence |
| `/annuler` | Abandonne le brouillon sans créer de crédit |
| `/statut REFERENCE` | Interroge `getMyCreditStatus` avec l’UUID complet et l’identité Telegram |

Le brouillon disparaît au redémarrage du bot. Après une réponse incertaine à la confirmation, vérifier « Mes demandes » avant un nouvel essai. L’extension permet de lire le statut de ses propres dossiers. La notification automatique de décision est consultable dans Angular.

## Assistant web

Les routes passent par `/EBANK-BOT`. `GET /mode` est public et retourne `MCP` ou `Gemini`. `GET /chat` et `GET /chatStream` exigent `CONSEILLER` et l’audience `ebank-service`. Les deux acceptent `query` et `conversationId`. La seconde diffuse du texte progressivement.

L’agent sélectionne les outils de consultation des clients et des comptes. Les commandes de crédit sont traitées séparément. La consultation libre des fiches bancaires depuis Telegram et Discord est désactivée.

## Exécution locale

Depuis la racine, avec le JDK 21 et les [variables du projet](../README.md#configuration) dans le terminal courant. Lancer le test et le serveur séparément.

```powershell
.\mvnw.cmd -pl ebank-bot test
.\mvnw.cmd -f ebank-bot/pom.xml spring-boot:run
```

## Contrôle rapide

Tester `curl.exe http://127.0.0.1:8058/mode`, puis faire un dépôt annulé et un dépôt confirmé en privé. En cas de silence, vérifier le jeton et l’absence d’une deuxième instance en polling. Si l’association échoue, vérifier le port 8059, le secret commun, la durée du code et les liens existants. Un succès de `/mode` seul ne vérifie pas Telegram.

## Repères dans le code

[TelegramBot.java](src/main/java/com/enset/ebankbot/telegram/TelegramBot.java) · [CreditConversation.java](src/main/java/com/enset/ebankbot/telegram/CreditConversation.java) · [CreditMcpClient.java](src/main/java/com/enset/ebankbot/telegram/CreditMcpClient.java) · [CreditStatusCommand.java](src/main/java/com/enset/ebankbot/telegram/CreditStatusCommand.java) · [EbankAiAgent.java](src/main/java/com/enset/ebankbot/agents/EbankAiAgent.java) · [CreditStatusCommandTest.java](src/test/java/com/enset/ebankbot/telegram/CreditStatusCommandTest.java)

[Retour au sommaire](../README.md#sommaire)
