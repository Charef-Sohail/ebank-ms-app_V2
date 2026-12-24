# Sprint 1 · Demandes de crédit

Depuis la racine du dépôt, utiliser le JDK 21 et lancer `./mvnw.cmd -pl credit-service clean test` sous Windows.
Le test démarre Tomcat sur un port libre et une base H2 en mémoire. Seul le décodeur des jetons est simulé pour tester les droits sans instance Keycloak.

Pour une exécution locale, lancer Eureka et la Gateway puis CreditApplication dans IntelliJ.
Le port est 8059. La base H2 est dans data/credit sous le dossier de travail. Ne pas partager ce répertoire.
Configurer le même dossier de travail à chaque exécution. La route de santé publique est /actuator/health.

## Contrat à valider avec la personne chargée de Keycloak

- KEYCLOAK_ISSUER par défaut http://localhost:8080/realms/ebank
- CREDIT_AUDIENCE par défaut credit-service. Le client Angular doit obtenir cette audience dans son access token.
- Rôles de realm CLIENT et CONSEILLER dans realm_access.roles.
- L'identité est le sub du JWT, jamais un identifiant numérique fourni depuis Angular.
- Ajouter Authorization: Bearer <access_token> sur les appels. Contrôle des rôles et de la propriété côté serveur.
- Passer par http://127.0.0.1:9999/CREDIT-SERVICE ou le proxy Angular /CREDIT-SERVICE.

| Méthode | Chemin | Rôle |
|---|---|---|
| POST | /credits | CLIENT |
| GET | /credits/moi | CLIENT |
| GET | /credits/moi/{reference} | CLIENT propriétaire |
| GET | /credits/conseiller | CONSEILLER |
| POST | /credits/conseiller/{reference}/decision | CONSEILLER |
| GET | /credits/conseiller/dashboard?debut=2026-12-01&fin=2026-12-31 | CONSEILLER |

Dépôt après confirmation dans Angular
```json
{"montant":25000.00,"dureeMois":24}
```

Décision unique
```json
{"statut":"ACCEPTEE","motif":"Dossier complet"}
```

Le refus utilise REFUSEE et impose aussi un motif. Une deuxième décision renvoie 409.
Le tableau de bord filtre sur la date de dépôt inclusive au Maroc. Les deux bornes sont facultatives.
La moyenne en secondes est nulle (null) en l’absence de décisions. Les agrégats sont calculés en mémoire pour le jeu pédagogique.
La confirmation Angular, le lien Telegram, le nouvel outil MCP, les événements Kafka et les notifications seront intégrés aux sprints suivants.