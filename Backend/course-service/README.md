# Course Service — API REST

Préfixe : `/api/v1`. Le service écoute sur le port `8085` (`skillora-course-service`).

## Authentification

Les jetons JWT sont émis par le **User service** (signature HS256 partagée via `app.jwt.secret`). Le Course service valide la signature, lit le claim `sub` (`userId` en `String`), `role` et `email`, et vérifie que l'utilisateur n'est pas présent dans `blocked_users` (`403`). Un jeton absent, invalide ou expiré renvoie `401`.

Le `teacherId` d'un cours est **toujours** pris dans le token JWT (lors de `POST /api/v1/courses`) et jamais dans le corps de la requête. De même, les identifiants de cours/leçon des ressources sont imposés par le chemin de l'URL et écrasent toute valeur fournie dans le corps.

Rôles attendus dans le claim `role` : `ADMIN`, `TEACHER`, `STUDENT`. Les routes GET des cours `PUBLISHED` et les lectures authentifiées sont ouvertes selon la politique d'accès ; les routes qui modifient l'état (`POST`, `PUT`, `PATCH`, `DELETE`) sont réservées à `ADMIN` et `TEACHER`.

Origines CORS autorisées : `http://localhost:4200` et `http://127.0.0.1:4200`.

## Endpoints

| Méthode | Chemin | Rôle | Codes de statut |
|---|---|---|---|
| GET | `/actuator/health` | Public | `200` |
| POST | `/api/v1/courses` | ADMIN, PROFESSOR | `201`, `400`, `401`, `403` |
| GET | `/api/v1/courses` | tout authentifié | `200`, `401` |
| GET | `/api/v1/courses/{id}` | tout authentifié | `200`, `401`, `403`, `404` |
| PUT | `/api/v1/courses/{id}` | ADMIN, PROFESSOR | `200`, `400`, `401`, `403`, `404` |
| PATCH | `/api/v1/courses/{id}/publish` | ADMIN, PROFESSOR | `200`, `401`, `403`, `404`, `409` |
| PATCH | `/api/v1/courses/{id}/unpublish` | ADMIN, PROFESSOR | `200`, `401`, `403`, `404`, `409` |
| DELETE | `/api/v1/courses/{id}` | ADMIN, PROFESSOR | `204`, `401`, `403`, `404` |
| GET | `/api/v1/courses/{courseId}/lessons` | tout authentifié | `200`, `401`, `403`, `404` |
| POST | `/api/v1/courses/{courseId}/lessons` | ADMIN, PROFESSOR | `201`, `400`, `401`, `403`, `404` |
| PUT | `/api/v1/lessons/{lessonId}` | ADMIN, PROFESSOR | `200`, `400`, `401`, `403`, `404` |
| PATCH | `/api/v1/lessons/{lessonId}/reorder?position=...` | ADMIN, PROFESSOR | `200`, `400`, `401`, `403`, `404` |
| DELETE | `/api/v1/lessons/{lessonId}` | ADMIN, PROFESSOR | `204`, `401`, `403`, `404` |
| POST | `/api/v1/courses/{courseId}/resources` | ADMIN, PROFESSOR | `201`, `400`, `401`, `403`, `404`, `409` |
| POST | `/api/v1/lessons/{lessonId}/resources` | ADMIN, PROFESSOR | `201`, `400`, `401`, `403`, `404`, `409` |
| GET | `/api/v1/resources/{id}` | tout authentifié | `200`, `401`, `403`, `404` |
| DELETE | `/api/v1/resources/{id}` | ADMIN, PROFESSOR | `204`, `401`, `403`, `404` |
| GET | `/api/v1/internal/courses/{id}` | tout authentifié | `200`, `401`, `403`, `404` |

`GET /api/v1/courses` accepte les paramètres optionnels `search`, `status` (`DRAFT`, `PUBLISHED`, `ARCHIVED`), `page` et `size`.

Les erreurs métier et de validation sont renvoyées au format `ApiError` (`instant`, `status`, `error`, `message`, `path`) ; les refus de sécurité renvoient `{"status":401|403,"message":"..."}`.

## Tester avec Swagger (authentification)

- **URLs** : `http://localhost:8085/swagger-ui.html` (direct) ou `http://localhost:8089/swagger-ui.html` (via Gateway, définition **Course Service**).

### Étapes d'authentification Swagger

1. Appeler `POST /api/v1/auth/login` sur `user-service` (`8086`) avec un compte existant.
2. Copier la valeur du champ `token` de la réponse.
3. Cliquer sur **Authorize** (cadenas) en haut à droite de Swagger UI.
4. Coller le token **SANS** `Bearer` et **SANS** guillemets.
5. Cliquer sur **Authorize** puis sur **Close**. Le token expire après **24 h** (`persist-authorization=true` le conserve au rafraîchissement).

### Comptes de test

| Rôle | Email | Mot de passe | Création |
|---|---|---|---|
| `ADMIN` | `admin@elearning.com` | `Admin123!` | Compte par défaut (`user-service`) |
| `STUDENT` | *(au choix)* | *(min 8 car.)* | Via `POST /api/v1/auth/register` |
| `TEACHER` | *(au choix)* | *(min 8 car.)* | Via `POST /api/v1/auth/register` |

### Codes HTTP attendus

| Situation | Code attendu |
|---|---|
| Sans token (ou token invalide / expiré) | `401 Unauthorized` |
| Mauvais rôle | `403 Forbidden` |
| Requête valide avec le bon token | `200 OK` / `201 Created` |

> **Remarque :** L'autorisation **Authorize** est enregistrée **par page Swagger** (`8085`, `8086`, `8089` sont séparés) ; le token est à recoller si vous changez de page.

## Communication inter-services

- **Synchrone** : expose `GET /api/v1/courses/{id}` (utilisé via OpenFeign par `classe-service`, `payment-service` et `examen-service`).
- **Asynchrone (RabbitMQ `skillora.events`)** : publie `course.published` et `course.deleted` ; consomme sur `course-service.events` (`payment.#`, `user.#`, `class.#`) pour incrémenter `enrolledCount` (`payment.succeeded` / `class.enrollment.activated`) de façon idempotente et maintenir `blocked_users`. Journal `ADMIN` : `GET /api/v1/admin/courses/events`.
- Voir le guide global : [Backend/README-COMMUNICATION.md](../README-COMMUNICATION.md).
