# Examen Service — Skillora

Microservice Spring Boot de gestion des examens et des questions (port `8082`, MongoDB `examen_db`).

## Entités et endpoints disponibles

- **Entités MongoDB** : `Examen` (`BROUILLON`, `PUBLIE`, `DESACTIVE`), `Question`, `BlockedUser` (`blocked_users`), `EventLog` (`event_log`).
- `/api/examens/**` : création, consultation (`GET /api/examens`, `GET /api/examens/{id}`), modification, publication, suppression des examens et gestion de leurs questions (`POST`/`GET /api/examens/{id}/questions`).
- `/api/questions/**` : consultation, modification et suppression unitaire d'une question.
- `/api/v1/admin/examens/events` : journal des événements RabbitMQ (`ADMIN`).

*(Note : les notions de tentative/soumission ou de note d'étudiant ne font pas partie du modèle actuel d'`examen-service`.)*

## Communication inter-services

### Appels synchrones (OpenFeign)
- **Vers `skillora-course-service`** : à la création (`POST /api/examens`) et à la modification (`PUT /api/examens/{id}`), vérifie que `courseId` existe (`404` sinon, `503` si indisponible).
- **Vers `classe-service`** (`GET /api/v1/internal/enrollments/active?courseId=&studentId=`) : lorsqu'un `STUDENT` consulte le détail d'un examen (`GET /api/examens/{id}`) ou ses questions (`GET /api/examens/{id}/questions`), vérifie que l'examen est `PUBLIE` et que l'étudiant possède une inscription `ACTIVE` sur une classe du cours (`403` sinon, `503` si indisponible).

### Événements asynchrones (RabbitMQ `skillora.events`)
- **Consommation** (`examen-service.events`, bindings `class.#`, `course.#`, `user.#`) :
  - `course.archived` / `course.deleted` : passe le statut des examens du cours à `DESACTIVE`.
  - `user.deactivated` / `user.deleted` / `user.activated` : met à jour la collection `blocked_users`.
  - `class.enrollment.cancelled` : journalisé dans `event_log`. **Justification d'architecture** : l'accès des étudiants repose sur le recalcul synchrone via Feign (`GET /api/v1/internal/enrollments/active`) au moment de la consultation plutôt que sur une table locale répliquée, ce qui garantit l'état temps réel sans risque de désynchronisation.

## Tester avec Swagger (authentification)

- **URLs** : `http://localhost:8082/swagger-ui.html` (direct) ou `http://localhost:8089/swagger-ui.html` (via Gateway).

### Étapes d'authentification Swagger

1. Appeler `POST /api/v1/auth/login` sur `user-service` (`8086`) avec un compte existant.
2. Copier la valeur du champ `token` de la réponse.
3. Cliquer sur **Authorize** (cadenas).
4. Coller le token **SANS** `Bearer` et **SANS** guillemets.
5. Cliquer **Authorize** puis **Close** (token valide 24 h).

### Comptes de test

| Rôle | Email | Mot de passe | Création |
|---|---|---|---|
| `ADMIN` | `admin@elearning.com` | `Admin123!` | Compte par défaut (`user-service`) |
| `STUDENT` | *(au choix)* | *(min 8 car.)* | Via `POST /api/v1/auth/register` |
| `TEACHER` | *(au choix)* | *(min 8 car.)* | Via `POST /api/v1/auth/register` |

### Codes HTTP attendus

| Situation | Code attendu |
|---|---|
| Sans token | `401 Unauthorized` |
| Mauvais rôle, compte désactivé ou étudiant sans inscription `ACTIVE` | `403 Forbidden` |
| Examen ou cours introuvable | `404 Not Found` |
| Service distant (`course-service` / `classe-service`) injoignable | `503 Service Unavailable` |
| Requête valide avec le bon token | `200 OK` / `201 Created` |

> **Remarque :** L'autorisation **Authorize** est enregistrée **par page Swagger** (`8082`, `8086`, `8089` sont séparés) ; le token est à recoller si vous changez de page.

Pour la vue d'ensemble plateforme et les scénarios de test Swagger, voir [Backend/README-COMMUNICATION.md](../README-COMMUNICATION.md).
