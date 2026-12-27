# Recette de validation · E-Bank

[Installation](../README.md) · [Travaux Keycloak et extension](PASSATION.md)

**Procédure à reproduire sur la version livrée.** Relever le commit avec `git rev-parse --short HEAD`. Noter la date, la version de Keycloak et les résultats au bas de cette page. Utiliser exclusivement des données fictives. Ne pas capturer les jetons, les codes d’association, les en-têtes ou les secrets.

## 1. Avant de déposer

- [ ] **Coéquipier** — préparer trois sessions séparées (A, B, conseiller). Vérifier les rôles, les audiences et la déconnexion. A et B ont des sujets JWT distincts.
- [ ] **Sohail** — démarrer les services et Kafka selon le README. Démarrer une première fois le consommateur de notifications et vérifier son inscription dans le groupe. Relever les compteurs initiaux du tableau de bord, le nombre de demandes de A et ses notifications.
- [ ] **Ensemble** — ouvrir deux terminaux. Démarrer ces commandes avant les dépôts, une par terminal. Attendre que les consommateurs soient prêts. Garder le second ouvert pour le rejeu.

```powershell
docker exec -it ebank-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server kafka:29092 --topic credit.created --property print.key=true
```

```powershell
docker exec -it ebank-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server kafka:29092 --topic credit.decided --property print.key=true
```

## 2. Deux canaux, un seul client

| Fait | Action | Résultat attendu |
| --- | --- | --- |
| ☐ | A dépose 50 000 MAD sur 36 mois dans Angular et confirme | Noter la référence W. Une demande ANGULAR en attente et un événement de création |
| ☐ | A génère un code dans Crédits → Telegram, puis envoie la commande copiée en privé sous 5 minutes | Association réussie. Réutiliser le même code échoue. Ne jamais saisir le secret interservices |
| ☐ | A envoie successivement `/credit`, `30000`, `18`, puis quitte avant confirmation | Aucun nouveau crédit ni événement. Vérifier dans Angular et attendre l’expiration du brouillon ou envoyer `/annuler` |
| ☐ | A envoie `/credit`, `25000`, `24` puis `/confirmer` après vérification du récapitulatif | Noter T, différente de W. Canal TELEGRAM. Une deuxième confirmation ne crée rien |
| ☐ | A et le conseiller actualisent leurs listes | W et T sont visibles, rattachées au même client. Deux créations distinctes. La clé Kafka de chacune correspond à sa référence |
| ☐ | Conseiller filtre sur la date locale de dépôt | Les indicateurs incluent les deux demandes. Vérifier une période sans dépôt et une plage inversée |

## 3. Vérifier les interdictions avant la décision

Tester dans Postman via `http://127.0.0.1:9999`, sans se limiter à masquer les onglets. Remplacer T par l’UUID réel. Utiliser un Bearer **access token** correspondant au rôle et à l’audience de la route. Répéter en direct sur 8059 ou 8060 en retirant le préfixe du service.

| Identité | Requête | Attendu |
| --- | --- | --- |
| Anonyme | GET /CREDIT-SERVICE/credits/moi | 401 |
| A | GET /CREDIT-SERVICE/credits/moi/T | 200 et référence T |
| B | GET /CREDIT-SERVICE/credits/moi/T | 404, aucune donnée de A |
| A | GET /CREDIT-SERVICE/credits/conseiller/dashboard | 403 |
| A | POST /CREDIT-SERVICE/credits/conseiller/T/decision | 403, état inchangé |
| Conseiller seul | POST /CREDIT-SERVICE/credits | 403 |
| Conseiller | GET /CREDIT-SERVICE/credits/conseiller/dashboard | 200 |
| Conseiller | POST /CREDIT-SERVICE/credits/conseiller/T/decision avec motif vide | 400, T toujours en attente |

Pour le POST interdit, envoyer un corps valide `{"statut":"ACCEPTEE","motif":"Dossier complet"}`. Pour le dépôt interdit, envoyer `{"montant":1000,"dureeMois":12}`. Une erreur 401 avec un utilisateur connecté impose de vérifier issuer, expiration et audience avant de conclure sur les rôles.

## 4. Arrêt, décision, reprise et rejeu

1. Arrêter uniquement **NotificationServiceApplication**. Laisser Kafka et Credit Service actifs. Ne pas supprimer les données ou modifier le groupe.
2. Accepter T dans l’espace conseiller avec un motif fictif. Noter la clé et le JSON complet de `credit.decided`. Le message porte la référence T et un nouvel `eventId`. Vérifier le statut de T chez A. À période identique, le compteur en attente baisse de 1 et les acceptées augmentent de 1. Le délai moyen ne porte que sur les demandes traitées.
3. Réessayer la décision par API avec un autre motif. Attendre 409 et aucune nouvelle décision métier. W reste en attente.
4. Redémarrer Notification Service avec le même dossier de travail H2 et le même groupe Kafka. Attendre le réenregistrement Eureka, ouvrir la cloche de A, vérifier une seule notification pour T, la marquer lue et relever son `eventId`.
5. Avec B, vérifier que GET `/NOTIFICATION-SERVICE/notifications/moi` n’affiche pas T. PATCH `/NOTIFICATION-SERVICE/notifications/moi/{eventId}/lue` doit retourner 404. Avec A, vérifier GET `/NOTIFICATION-SERVICE/notifications/moi/non-lues`.
6. Rejouer **le JSON original de la décision T**, conservé en une seule ligne sans la clé imprimée par la console. Dans PowerShell, exécuter le bloc suivant sur le broker local de démonstration.

```powershell
$json = Read-Host "Coller uniquement le JSON original de credit.decided"
$evt = $json | ConvertFrom-Json -ErrorAction Stop
if ($evt.eventType -ne 'CREDIT_DECIDED' -or !$evt.eventId -or !$evt.reference) {
    throw "Evenement de decision incomplet"
}
$OutputEncoding = [System.Text.UTF8Encoding]::new($false)
$line = "$($evt.reference):$json"
$line | docker exec -i ebank-kafka /opt/kafka/bin/kafka-console-producer.sh --bootstrap-server kafka:29092 --topic credit.decided --property parse.key=true --property key.separator=:
if ($LASTEXITCODE -ne 0) { throw "Echec de publication" }
```

7. Vérifier l’arrivée de la nouvelle copie dans le terminal Kafka. Actualiser la cloche. Le même `eventId` apparaît une seule fois et reste lu. L’API de A doit confirmer le même compteur. Pour un exercice indépendant avec un événement fictif, voir [le script livré](../notification-service/scripts/rejouer.ps1). Le script génère de nouveaux identifiants par défaut.

## 5. Démontrer l’extension

- [ ] Depuis le Telegram associé à A, envoyer `/statut` suivi de la référence W, puis T. Résultats attendus : en attente et acceptée.
- [ ] Refuser W avec un motif et vérifier son nouveau statut depuis Telegram.
- [ ] Depuis un second compte Telegram associé à B, demander T. Vérifier la même réponse que pour une référence inconnue et l’absence de motif ou d’identité de A.
- [ ] Tester une référence mal formée et un utilisateur non lié. Une consultation ne doit publier aucun événement de crédit.

## 6. Preuves de démonstration

[Avant décision](demo/232.jpg) · [Après décision](demo/274.jpg) · [Notification](demo/350.jpg) · [Historique](demo/528.jpg)

Les captures illustrent un parcours avec des montants différents des exemples de cette recette. Le tableau suivant sert à consigner une nouvelle exécution.

Enregistrer les captures anonymisées sous `docs/demo/`, puis ajouter leurs liens ici. Les illustrations du projet initial dans le README ne valident pas ces tests.

| Preuve à produire | Responsable | Résultat observé et lien à renseigner |
| --- | --- | --- |
| 01 · Dépôts W et T et interruption | Sohail | À tester |
| 02 · Rôles et refus 401, 403, 404 | Coéquipier | À tester |
| 03 · Dashboard avant et après, conflit 409 | Ensemble | À tester |
| 04 · Consommateur arrêté, événement et reprise | Sohail | À tester |
| 05 · Même eventId rejoué et notification unique | Sohail | À tester |
| 06 · Suivi privé depuis Telegram | Coéquipier | À tester |

Commit testé : … · Date : … · Version Keycloak : … · Anomalies restantes : …
