# Communication Inter-Services — Skillora (Plateforme Microservices)

Ce document décrit l'architecture complète et les scénarios de test de la communication **synchrone** (REST via OpenFeign + Eureka) et **asynchrone** (événements RabbitMQ sur `skillora.events`) entre les **7 microservices métier** de Skillora, routés par l'**API Gateway (`8089`)** et découverts via **Eureka (`8761`)**.

---

## 1. Vue d'ensemble globale

### Diagramme Mermaid de la plateforme

```mermaid
flowchart LR
    Client["Client / Swagger UI (8089 ou ports directs)"] --> GW["API Gateway (8089)<br/>404 sur /api/v1/internal/**"]

    GW --> US["user-service (8086 / MongoDB)"]
    GW --> CMP["complaint-service (8087 / MySQL)"]
    GW --> CRS["skillora-course-service (8085 / MySQL)"]
    GW --> CLS["classe-service (8083 / MySQL)"]
    GW --> PAY["payment-service (8084 / PostgreSQL)"]
    GW --> EXM["examen-service (8082 / MongoDB)"]
    GW --> FRM["forum-service (8088 / MongoDB)"]

    EUR["Eureka Server (8761)"]
    US -. register .- EUR
    CMP -. register .- EUR
    CRS -. register .- EUR
    CLS -. register .- EUR
    PAY -. register .- EUR
    EXM -. register .- EUR
    FRM -. register .- EUR
    GW -. discovery .- EUR

    %% Appels synchrones OpenFeign
    CMP -- "Feign: GET /users/{id}/summary" --> US
    CLS -- "Feign: GET /courses/{id} (PUBLISHED)" --> CRS
    CLS -- "Feign: GET /users/{id}/summary" --> US
    PAY -- "Feign: GET /internal/enrollments/eligibility" --> CLS
    PAY -- "Feign: GET /courses/{id} (prix)" --> CRS
    PAY -- "Feign: GET /users/{id}/summary" --> US
    EXM -- "Feign: GET /courses/{id}" --> CRS
    EXM -- "Feign: GET /internal/enrollments/active" --> CLS
    FRM -- "Feign: GET /users/{id}/public" --> US

    %% Bus asynchrone RabbitMQ
    EX["TopicExchange: skillora.events<br/>DLX: skillora.events.dlx"]

    US -- "user.*" --> EX
    CMP -- "complaint.*" --> EX
    PAY -- "payment.*" --> EX
    CLS -- "class.*" --> EX
    CRS -- "course.*" --> EX
    FRM -- "forum.*" --> EX

    EX -- "complaint.#" --> QUC["user-service.complaint-events (+ .dlq)"] --> US
    EX -- "payment.#, class.#, course.#, exam.#, forum.#" --> QUN["user-service.notifications (+ .dlq)"] --> US
    EX -- "user.#" --> QCMP["complaint-service.user-events (+ .dlq)"] --> CMP
    EX -- "payment.#, course.#, user.#" --> QCLS["classe-service.events (+ .dlq)"] --> CLS
    EX -- "payment.#, user.#, class.#" --> QCRS["course-service.events (+ .dlq)"] --> CRS
    EX -- "class.#, course.#, user.#" --> QEXM["examen-service.events (+ .dlq)"] --> EXM
    EX -- "user.#" --> QPAY["payment-service.events (+ .dlq)"] --> PAY
    EX -- "user.#" --> QFRM["forum-service.events (+ .dlq)"] --> FRM
```

### Architecture `user-service` ↔ `complaint-service` (détail ASCII)

```text
+-------------------+       HTTP + JWT        +-------------------------+
|  Swagger / Client | ----------------------> |  API Gateway (8089)     |
+-------------------+                         +------------+------------+
                                                           |
                     +-------------------------------------+-------------------------------------+
                     |                                                                           |
                     v                                                                           v
      +------------------------------+   Sync REST (OpenFeign + Eureka)           +------------------------------+
      |   complaint-service (8087)   | -----------------------------------------> |     user-service (8086)      |
      |   MySQL (complaints,         |   GET /api/v1/users/{id}/summary           |   MongoDB (users,            |
      |   blocked_users, event_log)  |   (Authorization propagé par interceptor)  |   notifications, event_log)  |
      +--------------+---------------+                                            +--------------+---------------+
                     |                                                                           ^
                     | Async publish (AFTER_COMMIT)                                              | Async consume
                     v                                                                           |
      +------------------------------------------------------------------------------------------+---------------+
      |                              RabbitMQ — TopicExchange "skillora.events" (5672)                           |
      |   complaint.#  -->  user-service.complaint-events   (+ DLX "skillora.events.dlx" -> .dlq)                |
      |   user.#       -->  complaint-service.user-events   (+ DLX "skillora.events.dlx" -> .dlq)                |
      +----------------------------------------------------------------------------------------------------------+
```

---

## 2. Tableau comparatif et catalogue complet des flux

### Synchrone vs Asynchrone

| Critère | Communication Synchrone (OpenFeign + Eureka) | Communication Asynchrone (RabbitMQ) |
|---|---|---|
| **Quand l'utiliser ?** | Validation bloquante (`ACTIVE`, éligibilité, existence/prix du cours) ou enrichissement immédiat à la lecture | Notifications, synchronisation de `blocked_users`, activation d'inscription après paiement, compteurs, désactivation en cascade |
| **Avantages** | Données fraîches à l'instant T, retour HTTP immédiat (`403`/`404`/`409`/`503`) | Résilience (le producteur répond `2xx` même si le broker ou le consommateur est arrêté), découplage temporel |
| **Inconvénients** | Couplage temporel : indisponibilité d'une dépendance critique → `503 Service Unavailable` (ou mode dégradé `200` en lecture) | Cohérence éventuelle (~1-2 s), idempotence obligatoire côté consommateur via `event_log` |

### Catalogue des flux synchrones (OpenFeign)

| Appelant | Cible (`spring.application.name`) | Endpoint appelé | Usage & politique d'erreur |
|---|---|---|---|
| `complaint-service` | `USER-SERVICE` | `GET /api/v1/users/{id}/summary` | `POST /complaints` : bloque si inactif (`403`), absent (`404`), injoignable (`503`). `GET /complaints/{id}` : mode dégradé `200` (`author=null`, `authorAvailable=false`). |
| `classe-service` | `skillora-course-service` | `GET /api/v1/courses/{id}` | `POST/PUT /api/v1/classes` : vérifie existence (`404`), statut `PUBLISHED` (`409`), injoignable (`503`). |
| `classe-service` | `USER-SERVICE` | `GET /api/v1/users/{id}/summary` | `POST /classes/{id}/enrollments` : étudiant `ACTIVE`/`STUDENT` ; `POST /classes` : instructeur `ACTIVE`/`TEACHER` ou `ADMIN` (`403`, `503`). |
| `payment-service` | `classe-service` | `GET /api/v1/internal/enrollments/eligibility` | `POST /api/payments` : vérifie que l'inscription est éligible (`PENDING_PAYMENT`) avant paiement (`409`, `503`). |
| `payment-service` | `skillora-course-service` | `GET /api/v1/courses/{id}` | `POST /api/payments` : lit le prix officiel du cours côté serveur (ignore tout montant client) (`404`, `503`). |
| `payment-service` | `USER-SERVICE` | `GET /api/v1/users/{id}/summary` | `POST /api/payments` : vérifie que le payeur est `ACTIVE` (`403`, `503`). |
| `examen-service` | `skillora-course-service` | `GET /api/v1/courses/{id}` | `POST/PUT /api/examens` : vérifie l'existence de `courseId` (`404`, `503`). |
| `examen-service` | `classe-service` | `GET /api/v1/internal/enrollments/active` | `GET /api/examens/{id}` & `/questions` pour un `STUDENT` : vérifie une inscription `ACTIVE` sur une classe du cours (`403`, `503`). |
| `forum-service` | `USER-SERVICE` | `GET /api/v1/users/{id}/public` | `GET /api/v1/forum/posts/{id}` : enrichit `author` (`displayName`, `role`). Mode dégradé `200` (`author=null`, `authorAvailable=false`) si injoignable. |

> **Sécurité Gateway** : `/api/v1/internal/**` (`classe-service`, `course-service`) est réservé aux appels OpenFeign inter-services (avec propagation du header `Authorization`) et **n'est jamais routé vers l'extérieur** — `InternalEndpointBlockingFilter` renvoie `404 Not Found` sur `8089`.

### Catalogue des flux asynchrones (RabbitMQ `skillora.events`)

| Producteur | Routing key | Payload principal | Consommateurs & actions |
|---|---|---|---|
| `user-service` | `user.activated` | `userId`, `email`, `adminId` | **Tous les autres services** (`*.events` / `complaint-service.user-events`, binding `user.#`) : suppression de `blocked_users` ; `forum-service` réaffiche les posts masqués. |
| `user-service` | `user.deactivated` / `user.deleted` | `userId`, `email`, `adminId` | **Tous les autres services** : insertion dans `blocked_users` (`403` dans `JwtAuthFilter`) ; `classe-service` annule les inscriptions `PENDING_PAYMENT` ; `forum-service` masque les posts (`hidden=true`). |
| `complaint-service` | `complaint.created` / `status.changed` / `reply.added` | `complaintId`, `reference`, `studentId`, … | `user-service` (`user-service.complaint-events`) : crée une `Notification` dans MongoDB (`reply.added` uniquement si `replyAuthorRole=ADMIN`). |
| `payment-service` | `payment.succeeded` | `paymentId`, `enrollmentId`, `studentId`, `courseId`, `amount`, `currency` | `classe-service` (passe l'inscription à `ACTIVE` + publie `class.enrollment.activated`), `course-service` (incrémente `enrolledCount` si non encore traité), `user-service` (`user-service.notifications` → notification de confirmation). |
| `payment-service` | `payment.failed` / `payment.refunded` | `paymentId`, `enrollmentId`, `studentId`, `courseId`, `amount`, `currency` | `classe-service` (passe l'inscription à `CANCELLED`), `user-service` (`user-service.notifications` → notification d'échec ou remboursement). |
| `classe-service` | `class.enrollment.created` / `.activated` / `.cancelled` | `enrollmentId`, `classId`, `courseId`, `studentId` | `course-service` (`class.enrollment.activated` : incrémente `enrolledCount` en coordination idempotente) ; `user-service` (`class.enrollment.activated` : notification d'activation) ; `examen-service` (`class.enrollment.cancelled` : journalisé, accès recalculé en temps réel via Feign). |
| `course-service` | `course.published` / `course.deleted` *(et `course.archived` prévu côté consommateurs)* | `courseId`, `teacherId`, `title` | `classe-service` (passe les classes du cours à `INACTIVE`), `examen-service` (passe les examens du cours à `DESACTIVE`). *(Note : `course-service` n'expose pas encore d'endpoint de transition vers `ARCHIVED` ; utiliser `DELETE /api/v1/courses/{id}` qui publie `course.deleted`.)* |
| `forum-service` | `forum.post.created` / `forum.post.moderated` | `postId`, `authorId`, `categoryId` ou `action` | `user-service` (`user-service.notifications` sur `forum.post.moderated` → notification `"Votre publication a été modérée."`). |

---

## 3. Convention commune RabbitMQ

### Infrastructure

- **Topic Exchange principal** : `skillora.events` (durable)
- **Dead-Letter Exchange (DLX)** : `skillora.events.dlx` (direct, durable)
- **Retry consommateur** : `3` tentatives (`initial-interval=1000ms`), `default-requeue-rejected=false` → bascule en `.dlq` après échec.
- **Type mapper JSON** : `Jackson2JsonMessageConverter` avec `TypePrecedence.INFERRED` (aucune dépendance sur le nom de package Java entre microservices).
- **Publication résiliente** : `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)` ; toute `AmqpException` est capturée (`log.warn`) et enregistrée dans `event_log` avec `status=FAILED` sans faire échouer l'appel HTTP.

### Queues déclarées par service

| Service | Queue(s) | DLQ | Bindings sur `skillora.events` |
|---|---|---|---|
| `user-service` (`8086`) | `user-service.complaint-events`, `user-service.notifications` | `user-service.complaint-events.dlq`, `user-service.notifications.dlq` | `complaint.#` · `payment.#`, `class.#`, `course.#`, `exam.#`, `forum.#` |
| `complaint-service` (`8087`) | `complaint-service.user-events` | `complaint-service.user-events.dlq` | `user.#` |
| `classe-service` (`8083`) | `classe-service.events` | `classe-service.events.dlq` | `payment.#`, `course.#`, `user.#` |
| `course-service` (`8085`) | `course-service.events` | `course-service.events.dlq` | `payment.#`, `user.#`, `class.#` |
| `examen-service` (`8082`) | `examen-service.events` | `examen-service.events.dlq` | `class.#`, `course.#`, `user.#` |
| `payment-service` (`8084`) | `payment-service.events` | `payment-service.events.dlq` | `user.#` |
| `forum-service` (`8088`) | `forum-service.events` | `forum-service.events.dlq` | `user.#` |

### Format JSON commun des événements (`SkilloraEvent`)

```json
{
  "eventId": "f1e2d3c4-b5a6-4789-9012-abcdef123456",
  "eventType": "complaint.status.changed",
  "occurredAt": "2026-12-17T19:00:00Z",
  "producer": "complaint-service",
  "payload": {
    "complaintId": "a1b2c3d4-...",
    "reference": "REC-8F3K2P9Q",
    "studentId": "64f1a2b3c4d5e6f7a8b9c0d1",
    "oldStatus": "OPEN",
    "newStatus": "ACCEPTED",
    "changedByAdminId": "64f1a2b3c4d5e6f7a8b9c0d2"
  }
}
```

### Règle pour l'extension future

- Publier sur l'exchange partagé **`skillora.events`** avec des routing keys préfixées par le domaine (`course.*`, `exam.*`, `class.*`, `payment.*`, `forum.*`, `complaint.*`, `user.*`).
- Chaque service consommateur déclare **sa propre queue durable** (`<service>.events`) avec ses bindings et sa `.dlq` liée à `skillora.events.dlx`.
- **Ne jamais modifier ni consommer** les queues d'un autre service.

---

## 4. Prérequis et ordre de démarrage

1. **Eureka Server** (`8761`)
2. **Bases de données** :
   - **MongoDB** (`27017`) : `elearning_users`, `examen_db`, `elearning_forum`
   - **MySQL** (`3306`) : `elearning_complaints`, `gestion_cours`, `classe_db`
   - **PostgreSQL** (`5432`) : `payment_db`
3. **RabbitMQ** via Docker :
   ```bash
   docker run -d --name rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:3-management
   ```
   Console Web : [http://localhost:15672](http://localhost:15672) (`guest` / `guest`).
4. **`user-service`** (`8086`)
5. **`complaint-service`** (`8087`)
6. **`course-service`** (`8085`)
7. **`classe-service`** (`8083`)
8. **`payment-service`** (`8084` — lancer avec profil `dev` pour activer `/api/dev/payments/{reference}/simulate`)
9. **`examen-service`** (`8082`)
10. **`forum-service`** (`8088`)
11. **`gateway`** (`8089` — point d'entrée unique pour Swagger UI centralisé : `http://localhost:8089/swagger-ui.html`)

> Note : `management.health.rabbit.enabled=false` est configuré dans tous les microservices métier afin qu'un arrêt de RabbitMQ ne bascule pas le statut Eureka en `DOWN` (la base de données détermine l'état `UP`/`DOWN`).

---

## 5. Scénarios de test dans Swagger

> **Important** : l'autorisation **Authorize** est enregistrée **par page Swagger** (direct `8082..8088` ou centralisé `http://localhost:8089/swagger-ui.html`). Sur la Gateway `8089`, utiliser le menu **Select a definition** pour changer de microservice ; `springdoc.swagger-ui.persist-authorization=true` conserve le token après rafraîchissement sur la même page.

### Partie A — Scénarios `user-service` ↔ `complaint-service` (`S1` à `S7`)

#### S1 — Communication synchrone nominale (OpenFeign)
- **Pages Swagger** : `8086` et `8087` (ou `8089` en basculant entre *User Service* et *Complaint Service*).
- **Étapes** :
  1. Créer (si besoin) un étudiant `ETU1` via `POST /api/v1/auth/register`, puis se connecter avec `POST /api/v1/auth/login` → copier `token`.
  2. Ouvrir la page Swagger de `complaint-service` (`8087`, ou *Complaint Service* sur `8089`), cliquer **Authorize**, coller le token sans `Bearer`, valider.
  3. Récupérer un `categoryId` via `GET /api/v1/complaint-categories`.
  4. Appeler `POST /api/v1/complaints` avec un sujet, une description et le `categoryId`.
  5. Appeler `GET /api/v1/complaints/{id}` avec l'`id` retourné.
- **Codes HTTP et résultat attendus** :
  - `POST /api/v1/complaints` → **`201 Created`** (validation active de `ETU1` auprès de `user-service` réussie).
  - `GET /api/v1/complaints/{id}` → **`200 OK`** avec `author: { id, fullName, email }` renseigné et `authorAvailable: true`.
- **Capture à prendre** : réponse JSON `200` de `GET /api/v1/complaints/{id}` montrant l'objet `author` rempli.

#### S2 — Mode dégradé et indisponibilité synchrone
- **Pages Swagger** : `8087` (ou `8089` *Complaint Service*).
- **Étapes** :
  1. Arrêter `user-service` (`8086`).
  2. Avec le token `ETU1`, appeler `GET /api/v1/complaints/{id}` sur la réclamation créée en S1.
  3. Appeler `POST /api/v1/complaints` avec un payload valide.
  4. Redémarrer `user-service` (`8086`) et attendre son enregistrement Eureka (~5-10 s), puis rappeler `POST /api/v1/complaints`.
- **Codes HTTP et résultat attendus** :
  - `GET /api/v1/complaints/{id}` (avec `user-service` arrêté) → **`200 OK`**, `author: null`, `authorAvailable: false` (mode dégradé sans erreur `500`).
  - `POST /api/v1/complaints` (avec `user-service` arrêté) → **`503 Service Unavailable`** JSON `"Service utilisateur temporairement indisponible"` (aucune réclamation créée).
  - `POST /api/v1/complaints` (après redémarrage) → **`201 Created`**.
- **Capture à prendre** : réponse `200` dégradée (`authorAvailable: false`) et réponse `503` sur `POST /api/v1/complaints`.

#### S3 — Notifications asynchrones (RabbitMQ)
- **Pages Swagger** : `8086` et `8087` (ou `8089`).
- **Étapes** :
  1. Se connecter en `ADMIN` (`admin@elearning.com` / `Admin123!`) via `POST /api/v1/auth/login`.
  2. Sur `complaint-service` (`8087` ou `8089`), faire **Authorize** avec le token `ADMIN` et appeler `PATCH /api/v1/admin/complaints/{id}/status` avec `{"status": "ACCEPTED"}`.
  3. Attendre ~2 secondes.
  4. Sur `user-service` (`8086` ou `8089`), faire **Authorize** avec le token `ETU1` et appeler `GET /api/v1/users/me/notifications?unreadOnly=false`.
  5. Copier l'`id` de la notification reçue et appeler `PATCH /api/v1/users/me/notifications/{id}/read`.
- **Codes HTTP et résultat attendus** :
  - `PATCH /status` → **`200 OK`**.
  - `GET /me/notifications` → **`200 OK`**, liste contenant `"Votre réclamation REC-XXXX est passée au statut ACCEPTED."` (`read: false`).
  - `PATCH /me/notifications/{id}/read` → **`200 OK`** avec `read: true`.
- **Capture à prendre** : liste des notifications de `ETU1` puis réponse `read: true`.

#### S4 — Journal des événements (`event_log`)
- **Pages Swagger** : `8086` et `8087` (ou `8089`).
- **Étapes** :
  1. Avec le token `ADMIN`, appeler sur `complaint-service` : `GET /api/v1/admin/complaints/events?direction=PUBLISHED`.
  2. Avec le token `ADMIN`, appeler sur `user-service` : `GET /api/v1/admin/users/events?direction=RECEIVED`.
- **Codes HTTP et résultat attendus** :
  - **`200 OK`** des deux côtés ; on retrouve exactement le **même `eventId`** avec `status: "OK"` côté `PUBLISHED` (`complaint-service`) et côté `RECEIVED` (`user-service`).
- **Capture à prendre** : les deux réponses JSON côte à côte montrant le même `eventId`.

#### S5 — Blocage asynchrone d'un utilisateur désactivé
- **Pages Swagger** : `8086` et `8087` (ou `8089`).
- **Étapes** :
  1. Sur `complaint-service`, avec le token `ETU1`, appeler `GET /api/v1/complaints` → doit répondre `200`.
  2. Sur `user-service`, avec le token `ADMIN`, appeler `PATCH /api/v1/admin/users/{id_ETU1}/deactivate`.
  3. Attendre ~2 secondes (consommation de `user.deactivated` et insertion dans `blocked_users`).
  4. Sur `complaint-service`, rappeler `GET /api/v1/complaints` avec **le MÊME token `ETU1`**.
  5. Sur `user-service`, avec le token `ADMIN`, appeler `PATCH /api/v1/admin/users/{id_ETU1}/activate`, attendre ~2 secondes, puis rappeler `GET /api/v1/complaints` avec le token `ETU1`.
- **Codes HTTP et résultat attendus** :
  - Étape 1 : **`200 OK`**.
  - Étape 2 (`deactivate`) : **`200 OK`**.
  - Étape 4 (`GET /complaints` après désactivation) : **`403 Forbidden`** (`{"status":403,"error":"Forbidden","message":"Compte désactivé"}`).
  - Étape 5 (`activate` puis `GET /complaints`) : **`200 OK`**.
- **Capture à prendre** : réponse `403` `"Compte désactivé"` sur `complaint-service` puis `200` après réactivation.

#### S6 — Tolérance à la panne du broker RabbitMQ
- **Pages Swagger** : `8087` (ou `8089` *Complaint Service*).
- **Étapes** :
  1. Arrêter le broker : `docker stop rabbitmq`.
  2. Avec le token `ADMIN`, appeler `PATCH /api/v1/admin/complaints/{id}/status` (ou créer une réclamation).
  3. Appeler `GET /api/v1/admin/complaints/events?direction=PUBLISHED`.
  4. Redémarrer le broker : `docker start rabbitmq`.
- **Codes HTTP et résultat attendus** :
  - `PATCH /status` → **`200 OK`** (la requête métier réussit malgré l'arrêt de RabbitMQ).
  - Dans le journal `event_log`, l'événement apparaît avec `status: "FAILED"`.
- **Capture à prendre** : réponse `200` métier pendant la panne + entrée `status: "FAILED"` dans `/admin/complaints/events`.

#### S7 — Statut d'intégration global
- **Pages Swagger** : `8087` ou `8089` (*Complaint Service* — route `complaint-integration-api` ajoutée sur `/api/v1/admin/integration/**`).
- **Étapes** :
  1. Faire **Authorize** avec le token `ADMIN`.
  2. Appeler `GET /api/v1/admin/integration/status`.
- **Code HTTP et résultat attendus** :
  - **`200 OK`** avec `{"userService": "UP", "rabbitmq": "UP", "eurekaInstancesUserService": 1}`.
- **Capture à prendre** : réponse JSON `200` avec `userService: "UP"` et `rabbitmq: "UP"`.

---

### Partie B — Scénarios transversaux End-to-End (`E1` à `E8`)

> Tous les scénarios ci-dessous sont testables via **`http://localhost:8089/swagger-ui.html`** (en changeant de définition dans *Select a definition*) ou sur les ports directs (`8082`–`8088`).

#### E1 — Parcours complet Inscription + Paiement + Notifications + Compteur cours
- **Pages Swagger** : `8089` (*User Service*, *Course Service*, *Classe Service*, *Payment Service*).
- **Prérequis** : un cours publié (`POST /api/v1/courses` + `PATCH /api/v1/courses/{courseId}/publish` avec `TEACHER`) et une classe ouverte (`POST /api/v1/classes` sur ce `courseId` avec `TEACHER`).
- **Étapes** :
  1. Se connecter en `STUDENT` (`ETU1`) sur `user-service` (`POST /api/v1/auth/login`) et cliquer **Authorize**.
  2. Sur *Classe Service*, appeler `POST /api/v1/classes/{classId}/enrollments` (corps `{}` optionnel, `studentId` extrait du JWT).
  3. Sur *Payment Service*, appeler `POST /api/payments` avec `courseId`, `classId`, `enrollmentId`, `paymentMethod` (ex. `CARD`) et un `amount` quelconque (il sera ignoré et remplacé par le prix du cours lu via Feign).
  4. Simuler le règlement réussi : `POST /api/dev/payments/{reference}/simulate?outcome=SUCCESS` (profil `dev`).
  5. Attendre ~2 secondes.
  6. Vérifier l'inscription (`GET /api/v1/enrollments`), le compteur du cours (`GET /api/v1/courses/{courseId}`), et les notifications (`GET /api/v1/users/me/notifications`).
- **Codes HTTP et résultat attendus** :
  - Étape 2 → **`201 Created`**, `status: "PENDING_PAYMENT"`.
  - Étape 3 → **`201 Created`**, montant égal au prix du cours (`course-service`).
  - Étape 4 → **`200 OK`**.
  - Étape 6 → inscription à **`ACTIVE`**, `enrolledCount` incrémenté de `1` sur le cours, et **2 notifications** reçues dans `/users/me/notifications` (`"Votre paiement de ..."` et `"Votre inscription à la classe ..."`).
- **Capture à prendre** : réponse `GET /api/v1/enrollments` (`ACTIVE`) et `GET /api/v1/users/me/notifications` montrant les 2 notifications.

#### E2 — Paiement refusé sur inscription déjà active
- **Pages Swagger** : `8089` (*Payment Service*).
- **Étapes** :
  1. Avec le token `ETU1`, rappeler `POST /api/payments` pour le **même `enrollmentId`** déjà passé à `ACTIVE` en E1.
- **Code HTTP et résultat attendus** :
  - **`409 Conflict`** (appel synchrone `payment-service` → `GET /api/v1/internal/enrollments/eligibility` renvoie non éligible).
- **Capture à prendre** : réponse `409 Conflict`.

#### E3 — Suppression / Archivage d'un cours → Cascade asynchrone (Classes & Examens)
- **Pages Swagger** : `8089` (*Course Service*, *Classe Service*, *Examen Service*).
- **Prérequis** : un cours contenant au moins une classe (`classe-service`) et un examen (`examen-service`).
- **Étapes** :
  1. Avec le token `TEACHER` (propriétaire du cours) ou `ADMIN`, supprimer le cours via `DELETE /api/v1/courses/{courseId}` (publie `course.deleted`). *(Note : `course.archived` est également pris en charge par `classe-service` et `examen-service`, mais aucun endpoint `archive` n'existe encore dans `course-service`.)*
  2. Attendre ~2 secondes.
  3. Consulter la classe via `GET /api/v1/classes/{classId}` et l'examen via `GET /api/examens/{examId}` (avec le token `TEACHER`/`ADMIN`).
- **Codes HTTP et résultat attendus** :
  - `DELETE /api/v1/courses/{courseId}` → **`204 No Content`**.
  - Classe → **`200 OK`** avec `status: "INACTIVE"`.
  - Examen → **`200 OK`** avec `status: "DESACTIVE"`.
- **Capture à prendre** : `status: "INACTIVE"` sur la classe et `status: "DESACTIVE"` sur l'examen.

#### E4 — Accès à un examen contrôlé par l'inscription à la classe
- **Pages Swagger** : `8089` (*Examen Service*).
- **Étapes** :
  1. Créer un examen (`TEACHER`) sur un `courseId` via `POST /api/examens` et le publier (`PATCH /api/examens/{examId}/publier`).
  2. Avec le token d'un étudiant `ETU2` **non inscrit** au cours, appeler `GET /api/examens/{examId}` ou `GET /api/examens/{examId}/questions`.
  3. Avec le token d'`ETU1` possédant une inscription **`ACTIVE`** à une classe du cours, appeler `GET /api/examens/{examId}`.
- **Codes HTTP et résultat attendus** :
  - Étape 2 (`ETU2` non inscrit) → **`403 Forbidden`**.
  - Étape 3 (`ETU1` inscrit) → **`200 OK`**.
  - *(Note sur les notifications d'examen : `examen-service` ne possède pas d'entités Tentative/Note, donc `exam.submitted` et `exam.graded` ne sont pas encore produits ; `user-service.notifications` écoute déjà `exam.#` dès qu'un module de soumission sera ajouté.)*
- **Capture à prendre** : réponse `403` pour l'étudiant non inscrit puis `200` pour l'étudiant inscrit.

#### E5 — Forum : Enrichissement d'auteur et mode dégradé
- **Pages Swagger** : `8089` (*Forum Service*).
- **Étapes** :
  1. Créer une catégorie et un post sur *Forum Service* (`POST /api/v1/forum/posts`) avec `ETU1`, récupérer `postId`.
  2. Appeler `GET /api/v1/forum/posts/{postId}` avec `user-service` démarré.
  3. Arrêter `user-service` (`8086`), puis rappeler `GET /api/v1/forum/posts/{postId}`.
  4. Redémarrer `user-service`.
- **Codes HTTP et résultat attendus** :
  - Étape 2 → **`200 OK`**, `author: { id, displayName, role }`, `authorAvailable: true`.
  - Étape 3 (`user-service` arrêté) → **`200 OK`**, `author: null`, `authorAvailable: false` (mode dégradé sans erreur `500`).
- **Capture à prendre** : les deux réponses `200` (nominale avec `author` puis dégradée avec `author: null`).

#### E6 — Désactivation globale d'un utilisateur sur tous les microservices
- **Pages Swagger** : `8089` (toutes les définitions).
- **Étapes** :
  1. Avec le token `ADMIN` sur *User Service*, appeler `PATCH /api/v1/admin/users/{id_ETU1}/deactivate`.
  2. Attendre ~2 secondes (propagation de `user.deactivated` vers les 6 autres microservices).
  3. Avec **le MÊME token JWT `ETU1`**, tester :
     - `GET /api/v1/complaints` (*Complaint Service*)
     - `GET /api/v1/classes` (*Classe Service*)
     - `GET /api/v1/courses` (*Course Service*)
     - `GET /api/payments` (*Payment Service*)
     - `GET /api/examens` (*Examen Service*)
     - `GET /api/v1/forum/posts` (*Forum Service*)
  4. Réactiver via `PATCH /api/v1/admin/users/{id_ETU1}/activate`, attendre ~2 s, puis revérifier `200 OK`.
- **Code HTTP attendu à l'étape 3** : **`403 Forbidden`** (`{"status":403,"error":"Forbidden","message":"Compte désactivé"}`) sur chacun des 6 services.
- **Capture à prendre** : les réponses `403` sur les différents services avec le même token.

#### E7 — Panne RabbitMQ : tolérance applicative et journalisation `FAILED`
- **Pages Swagger** : `8089`.
- **Étapes** :
  1. Exécuter `docker stop rabbitmq`.
  2. Effectuer une action métier publiant un événement (ex. `PATCH /api/v1/admin/complaints/{id}/status` ou `PATCH /api/v1/admin/forum/posts/{id}/pin`).
  3. Appeler `GET /api/v1/admin/complaints/events?direction=PUBLISHED` (ou `/api/v1/admin/forum/events?direction=PUBLISHED`).
  4. Exécuter `docker start rabbitmq`.
- **Codes HTTP et résultat attendus** :
  - Action métier → **`200 OK`** (aucune erreur remontée à l'utilisateur).
  - Journal `event_log` → entrée présente avec `status: "FAILED"`.
- **Capture à prendre** : `200 OK` de l'action + ligne `status: "FAILED"` dans l'endpoint `/events`.

#### E8 — Panne d'un microservice cible (`course-service` arrêté)
- **Pages Swagger** : `8089` (*Classe Service*).
- **Étapes** :
  1. Arrêter `course-service` (`8085`).
  2. Avec le token `TEACHER`, appeler `POST /api/v1/classes` pointant sur un `courseId`.
  3. Appeler `GET /api/v1/classes`.
  4. Redémarrer `course-service`.
- **Codes HTTP et résultat attendus** :
  - `POST /api/v1/classes` → **`503 Service Unavailable`** JSON `"Service cours temporairement indisponible"`.
  - `GET /api/v1/classes` → **`200 OK`** (la consultation locale continue de fonctionner).
- **Capture à prendre** : réponse `503` sur `POST /api/v1/classes` et réponse `200` sur `GET /api/v1/classes`.

### Vérification croisée par `eventId` (producteur ↔ consommateur)

Pour prouver qu'un événement publié a bien été reçu et traité, comparer les journaux `ADMIN` des deux services concernés :

| Action métier | Producteur (`?direction=PUBLISHED`) | Consommateur (`?direction=RECEIVED`) |
|---|---|---|
| Réclamation / statut / réponse | `GET /api/v1/admin/complaints/events` | `GET /api/v1/admin/users/events` |
| Activation / désactivation user | `GET /api/v1/admin/users/events` | `GET /api/v1/admin/{complaints\|classes\|courses\|payments\|examens\|forum}/events` |
| Paiement simulé / remboursé | `GET /api/v1/admin/payments/events` | `GET /api/v1/admin/classes/events`, `.../courses/events`, `.../users/events` |
| Inscription activée | `GET /api/v1/admin/classes/events` | `GET /api/v1/admin/courses/events`, `GET /api/v1/admin/users/events` |
| Cours publié / supprimé | `GET /api/v1/admin/courses/events` | `GET /api/v1/admin/classes/events`, `GET /api/v1/admin/examens/events` |
| Post modéré (`pin` / `lock`) | `GET /api/v1/admin/forum/events` | `GET /api/v1/admin/users/events` |

Chaque paire doit présenter le **même UUID `eventId`** avec `status: "OK"` des deux côtés (et `status: "DUPLICATE"` si le même message est redélivré).

---

## 6. Vérifier dans la console RabbitMQ

1. Ouvrir [http://localhost:15672](http://localhost:15672) (`guest` / `guest`).
2. Onglet **Exchanges** : vérifier `skillora.events` (`type: topic`) et `skillora.events.dlx` (`type: direct`).
3. Onglet **Queues and Streams** : vérifier les 8 queues principales (`user-service.complaint-events`, `user-service.notifications`, `complaint-service.user-events`, `classe-service.events`, `course-service.events`, `examen-service.events`, `payment-service.events`, `forum-service.events`) et leurs 8 `.dlq` associées.
4. Cliquer sur une queue pour visualiser ses bindings et vérifier que `Ready = 0` après consommation.

---

## 7. Tableau récapitulatif des codes HTTP d'intégration

| Code HTTP | Signification dans l'intégration |
|---|---|
| `200 OK` | Succès de lecture/mise à jour (ou mode dégradé sur `GET /complaints/{id}` et `GET /forum/posts/{id}` avec `authorAvailable: false`) |
| `201 Created` | Ressource créée après validations synchrones OpenFeign (`POST /complaints`, `POST /classes`, `POST /enrollments`, `POST /payments`) |
| `401 Unauthorized` | Token JWT absent, expiré ou signature invalide |
| `403 Forbidden` | Rôle insuffisant, compte `INACTIVE` ou présent dans `blocked_users` (`"Compte désactivé"`), ou étudiant sans inscription `ACTIVE` sur `examen-service` |
| `404 Not Found` | Entité ou référence distante introuvable, ou appel externe vers `/api/v1/internal/**` bloqué par la Gateway |
| `409 Conflict` | Règle d'état inter-service non respectée (ex. cours non `PUBLISHED` pour une classe, inscription non éligible au paiement) |
| `503 Service Unavailable` | Service distant injoignable ou timeout lors d'une opération d'écriture/validation bloquante |

---

## 8. Dépannage

| Symptôme / Erreur | Cause probable | Solution |
|---|---|---|
| `Connection refused: 5672` dans les logs | Conteneur RabbitMQ arrêté | Lancer `docker start rabbitmq` (ou `docker run ... rabbitmq:3-management`) |
| `Failed to fetch` dans Swagger UI | Origine CORS non autorisée ou mélange `127.0.0.1` / `localhost` | Utiliser `http://localhost:8089` (ou `http://localhost:<port>`) de manière cohérente |
| `503 Service Unavailable` sur un `POST`/`PUT` | Microservice cible arrêté ou non enregistré dans Eureka | Vérifier l'instance dans [http://localhost:8761](http://localhost:8761) et attendre ~5-10 s |
| `404 Not Found` sur `/api/v1/internal/**` via `8089` | Comportement attendu (`InternalEndpointBlockingFilter`) | Les endpoints `/internal/**` sont strictement réservés à OpenFeign inter-services |
| `401` alors que le token vient de `8086` | Clé `app.jwt.secret` désynchronisée sur un service | Vérifier que tous les services utilisent exactement le même secret HS256 |
| Message asynchrone non reçu | Mauvais binding, queue absente ou échec envoyé en DLQ | Vérifier `skillora.events`, les bindings et les `.dlq` dans `http://localhost:15672` |

---

## 9. Limites connues et écarts constatés

- **Pas de rejeu automatique après panne broker (`FAILED`)** : en cas de panne RabbitMQ au moment de la publication, l'événement est journalisé en `FAILED` dans `event_log`, mais n'est pas rejoué automatiquement (évolution recommandée : *Transactional Outbox Pattern* avec tâche `@Scheduled`).
- **Cohérence éventuelle (1 à 2 secondes)** : un court délai de propagation existe entre l'émission d'un événement (`user.deactivated`, `payment.succeeded`, `course.deleted`, …) et sa consommation sur les services abonnés.
- **Fenêtre de latence du JWT avant consommation** : tant que `user.deactivated` n'est pas encore consommé dans `blocked_users`, le token reste accepté par les services tant qu'il n'a pas expiré.
- **Identifiants utilisateur en `String`** : tous les services stockent désormais `userId` / `studentId` / `teacherId` / `authorId` / `payerId` en `String` (ObjectId MongoDB de `user-service`). Sur une base MySQL préexistante non recréée, exécuter une migration ou recréer la base (`ddl-auto=update`).
- **Archivage de cours (`course.archived`)** : `classe-service` et `examen-service` gèrent déjà l'événement `course.archived`, mais `course-service` ne dispose pas d'endpoint dédié pour archiver un cours (`PUT /api/v1/courses/{id}` ne modifie pas `status`) ; seule la suppression (`DELETE /api/v1/courses/{id}`) émet `course.deleted`.
- **Soumissions et notes d'examen (`exam.submitted` / `exam.graded`)** : `examen-service` ne gérant pas encore d'entités Tentative ni Note, ces deux événements ne sont pas produits (le consommateur `user-service.notifications` écoute déjà `exam.#` dès qu'un mécanisme de correction sera ajouté).
