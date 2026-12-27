# Interface Angular

[Sommaire E-Bank](../README.md#sommaire) · [Installation](../README.md#lancement) · [Recette](../docs/RECETTE.md)

**ebank-ui** · `127.0.0.1:4200` · Espaces client et conseiller, authentification et notifications

## Lancer en local

Utiliser Node.js 22.12+ et npm. Démarrer Keycloak, la Gateway et les services selon le [guide racine](../README.md#lancement).

```powershell
cd ebank-ui
npm ci
npm start
```

Ouvrir [Crédits](http://127.0.0.1:4200/#credits). Le script de [package.json](package.json) utilise `127.0.0.1` et [proxy.json](proxy.json). Dans un second terminal du module, exécuter `npm run build` pour contrôler la compilation Angular 20.

## Session et appels HTTP

`auth.ts` configure `http://localhost:8080`, le realm `ebank` et le client public `ebank-ui` avec PKCE S256. L’application mémorise la page demandée avant connexion. L’intercepteur vérifie la fraîcheur du jeton avec une marge de 30 secondes et ajoute le Bearer aux cinq préfixes du proxy. Les API contrôlent les droits côté serveur.

| Espace | Actions | Service |
| --- | --- | --- |
| CLIENT | Saisie, récapitulatif, confirmation, historique et association Telegram | [Crédit](../credit-service/README.md) |
| CLIENT | Cloche, compteur et marquage comme lu | [Notifications](../notification-service/README.md) |
| CONSEILLER | Filtre de période, compteurs, traitement avec motif | [Crédit](../credit-service/README.md) |
| CONSEILLER | Fiches et comptes | [Clients](../customer-service/README.md) et [Comptes](../ebank-service/README.md) |
| CONSEILLER | Conversation en streaming | [Assistant](../ebank-bot/README.md) |

## Vérifier les écrans

1. Ouvrir trois profils de navigateur séparés pour les deux clients et le conseiller. Avec A, déposer une demande puis associer Telegram et confirmer une seconde demande.
2. Vérifier les deux canaux dans « Mes demandes ». Côté conseiller, sélectionner la période de dépôt et traiter le dossier Telegram.
3. Actualiser l’historique de A, ouvrir la cloche et marquer la décision comme lue. Le compteur est interrogé périodiquement toutes les 30 secondes lorsque les conditions de visibilité et de chargement le permettent.
4. Avec B, vérifier l’absence des dossiers de A et compléter par le contrôle HTTP de la [recette](../docs/RECETTE.md).

## Diagnostic

Si la redirection échoue, comparer l’origine exacte avec celle déclarée dans Keycloak. En cas de `401`, contrôler l’émetteur et les audiences. Pour `403`, vérifier les rôles de realm. Si la Gateway répond directement mais que le navigateur échoue, vérifier le préfixe du proxy et relancer `npm start` après modification. Ne jamais intégrer de clé de bot dans Angular.

## Repères dans le code

[auth.ts](src/auth.ts) · [bank.ts](src/bank.ts) · [credit.ts](src/credit.ts) · [credits.ts](src/credits/credits.ts) · [credit-dashboard.ts](src/credits/credit-dashboard.ts) · [notification-bell.ts](src/notifications/notification-bell.ts) · [notification.service.ts](src/notifications/notification.service.ts)

[Retour au sommaire](../README.md#sommaire)
