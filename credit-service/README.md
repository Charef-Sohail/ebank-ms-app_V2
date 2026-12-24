# Credit Service

Microservice de gestion des demandes de crédit.

## Technologies

- Spring Boot
- Spring Data JPA
- Spring Security
- H2 Database
- Eureka Discovery

## Configuration

- Port : 8059
- Service : CREDIT-SERVICE
- Gateway : 9999
- Java : 21

## API REST

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | /credits | Déposer une demande |
| GET | /credits/moi | Mes demandes |
| GET | /credits/moi/{reference} | Consulter une demande |
| GET | /credits/conseiller | Toutes les demandes |
| POST | /credits/conseiller/{reference}/decision | Traiter une demande |
| GET | /credits/conseiller/dashboard | Statistiques |

## Statuts

- EN_ATTENTE
- ACCEPTEE
- REFUSEE

## Tests

Depuis la racine du projet :

    .\mvnw.cmd -pl credit-service test

## Sécurité

Les endpoints sont protégés par JWT.
L'intégration Keycloak est prévue avec le module de sécurité.