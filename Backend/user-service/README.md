# 1. User Service — Skillora E-Learning Platform

> **Projet :** Skillora — Plateforme E-Learning  
> **Module :** Architecture Web Distribuée — 4DAS13  
> **École :** ESPRIT

Le **user-service** est le microservice central de gestion des utilisateurs et de l'authentification JWT pour la plateforme **Skillora**. Il est responsable de :

- L'inscription et la connexion des utilisateurs (étudiants, enseignants).
- L'émission des **tokens JWT** utilisés par tous les autres microservices pour vérifier l'identité et le rôle de l'appelant.
- La gestion des profils et de l'administration des comptes.

---

## 2. Technologies

| Technologie | Version |
|---|---|
| Java | 17 |
| Spring Boot | 3.5.6 |
| Spring Cloud (BOM) | 2025.0.0 |
| Spring Cloud Netflix Eureka Client | géré par BOM |
| Spring Data MongoDB | géré par Spring Boot |
| Spring Security | géré par Spring Boot |
| Spring Validation | géré par Spring Boot |
| Spring Actuator | géré par Spring Boot |
| JJWT (jjwt-api / jjwt-impl / jjwt-jackson) | 0.12.6 |
| Springdoc OpenAPI (Swagger UI) | 2.8.9 |
| Lombok | géré par Spring Boot |
| MongoDB | 7.x (serveur local) |
| Maven Wrapper | 3.x |

---

## 3. Architecture

### Schéma ASCII

```
 ┌─────────────────────┐       HTTP/REST       ┌──────────────────────────┐
 │   Client            │ ─────────────────────▶│   user-service           │
 │ (Postman / Browser) │                        │   :8086                  │
 └─────────────────────┘                        │                          │
                                                │  Spring Boot + Security  │
                                                │  JWT émis ici (JJWT)     │
                                                └───────┬──────────┬───────┘
                                                        │          │
                                              MongoDB   │          │  Eureka
                                              :27017    ▼          ▼  :8761
                                           ┌──────────────┐  ┌──────────────┐
                                           │  elearning_  │  │   Eureka     │
                                           │  users (DB)  │  │   Server     │
                                           └──────────────┘  └──────────────┘
```

### Flux JWT

1. Le client envoie ses identifiants à `POST /api/v1/auth/login`.
2. **user-service** vérifie les identifiants en base MongoDB, puis génère un **JWT signé avec HS256** (secret partagé).
3. Le token contient : `sub` = userId, `role`, `email`, `iat`, `exp`.
4. Les autres microservices (**complaint-service**, **forum-service**, etc.) vérifient ce token **avec le même secret** sans appeler user-service — architecture **stateless**.

> **Important :** Le secret JWT (`app.jwt.secret`) doit être **identique** dans tous les microservices qui valident les tokens.

---

## 4. Prérequis

| Prérequis | Version minimale | Vérification |
|---|---|---|
| JDK | 17 | `java -version` |
| Maven | 3.8+ (ou utiliser `mvnw.cmd`) | `mvn -version` |
| MongoDB | 6+ | Service démarré sur `localhost:27017` |
| Serveur Eureka | — | Doit tourner sur `http://localhost:8761` |

---

## 5. Configuration

Fichier : `src/main/resources/application.properties`

| Propriété | Valeur par défaut | Description |
|---|---|---|
| `spring.application.name` | `USER-SERVICE` | Nom d'enregistrement dans Eureka |
| `server.port` | `8086` | Port d'écoute HTTP |
| `spring.data.mongodb.uri` | `mongodb://localhost:27017/elearning_users?serverSelectionTimeoutMS=2000&connectTimeoutMS=2000` | URI de connexion MongoDB (avec timeouts courts de 2 s) |
| `spring.data.mongodb.auto-index-creation` | `true` | Crée automatiquement les index (`@Indexed`) |
| `eureka.client.service-url.defaultZone` | `http://localhost:8761/eureka` | URL du serveur Eureka |
| `eureka.instance.prefer-ip-address` | `true` | Enregistre l'IP plutôt que le hostname |
| `eureka.client.healthcheck.enabled` | `true` | Synchronise le statut Eureka avec Actuator Health |
| `app.jwt.secret` | `ChangeMeWithAVeryLongSecretKey_AtLeast32Chars!` | **Clé HMAC-SHA256 — à changer en production** |
| `app.jwt.expiration-ms` | `86400000` | Durée de validité du token (24 h) |
| `management.endpoints.web.exposure.include` | `health,info,metrics` | Endpoints Actuator exposés |
| `management.endpoint.health.show-details` | `always` | Affiche le détail des composants dans `/actuator/health` |

> **Remarque :** `app.jwt.secret` doit être **identique** dans user-service, complaint-service et forum-service.

---

## 6. Modèle de données

### Collection `roles`

| Champ | Type | Contrainte | Description |
|---|---|---|---|
| `_id` | String | PK | Identifiant MongoDB |
| `name` | String | Unique, indexé | Nom du rôle : `STUDENT`, `TEACHER`, `ADMIN` |
| `description` | String | — | Description lisible |

### Collection `users`

| Champ | Type | Contrainte | Description |
|---|---|---|---|
| `_id` | String | PK | Identifiant MongoDB |
| `firstName` | String | — | Prénom |
| `lastName` | String | — | Nom de famille |
| `email` | String | Unique, indexé | Email (normalisé en minuscules) |
| `passwordHash` | String | — | Mot de passe haché en BCrypt (`$2a$...`) |
| `roleId` | String | FK → roles._id | Référence au rôle |
| `status` | String (`UserStatus`) | — | Statut : `ACTIVE` ou `INACTIVE` |
| `createdAt` | Instant | — | Date de création (UTC) |
| `updatedAt` | Instant | — | Date de dernière modification (UTC) |

---

## 7. Intégration Eureka

| Paramètre | Valeur |
|---|---|
| Nom du service | `USER-SERVICE` |
| URL du serveur Eureka | `http://localhost:8761/eureka` |
| Dashboard Eureka | `http://localhost:8761` |

### Vérifier l'enregistrement

Ouvrez `http://localhost:8761` dans votre navigateur. Vous devriez voir **USER-SERVICE** dans la liste.

### Lancer une 2e instance (port 8096)

```bash
mvnw.cmd spring-boot:run -Dspring-boot.run.arguments=--server.port=8096
```

Les deux instances (**8086** et **8096**) apparaîtront sous `USER-SERVICE` dans le dashboard Eureka.

---

## 8. Lancement

### Ordre de démarrage recommandé

1. **MongoDB** — doit être démarré en premier.
2. **Eureka Server** — lancez la classe `EurekaApplication` (**pas** la classe de test).
3. **user-service** — seulement après MongoDB et Eureka.

> **Attention :** Ne lancez pas la classe de test Eureka (ex. `EurekaServerApplicationTests`). Elle démarre un contexte qui s'arrête aussitôt.

### Via IntelliJ IDEA

Exécutez la classe **`UserServiceApplication`**.

### Via Maven (terminal)

```bash
# Windows
mvnw.cmd spring-boot:run

# Linux / macOS
./mvnw spring-boot:run
```

---

## 9. Compte admin par défaut et rôles initiaux

Au démarrage, `DataInitializer` crée automatiquement :

### Rôles créés

| Rôle | Description |
|---|---|
| `STUDENT` | Étudiant de la plateforme |
| `TEACHER` | Enseignant de la plateforme |
| `ADMIN` | Administrateur de la plateforme |

### Compte administrateur par défaut

| Champ | Valeur |
|---|---|
| Email | `admin@elearning.com` |
| Mot de passe | `Admin123!` |
| Rôle | `ADMIN` |
| Statut | `ACTIVE` |

---

## 10. API — Endpoints

Préfixe commun : `/api/v1`

| Méthode | URL | Rôle requis | Codes HTTP | Description |
|---|---|---|---|---|
| `POST` | `/api/v1/auth/register` | Public | `201`, `400`, `409` | Inscription (`STUDENT` ou `TEACHER`, statut `ACTIVE`) |
| `POST` | `/api/v1/auth/login` | Public | `200`, `400`, `401`, `403` | Connexion JWT (`403` si compte `INACTIVE`) |
| `GET` | `/api/v1/users/me` | Authentifié | `200`, `401`, `403`, `404` | Consulter son profil |
| `PUT` | `/api/v1/users/me` | Authentifié | `200`, `400`, `401`, `403` | Modifier `firstName` et `lastName` |
| `PUT` | `/api/v1/users/me/password` | Authentifié | `200`, `400`, `401`, `403` | Changer son mot de passe (min 8 car.) |
| `DELETE` | `/api/v1/users/me` | `STUDENT`, `TEACHER` | `204`, `401`, `403` | Supprimer son propre compte (`403` pour `ADMIN`) |
| `GET` | `/api/v1/admin/users` | `ADMIN` (`?role=&status=&q=`) | `200`, `400`, `401`, `403` | Lister les utilisateurs avec filtres optionnels |
| `GET` | `/api/v1/admin/users/{id}` | `ADMIN` | `200`, `401`, `403`, `404` | Obtenir un utilisateur par ID |
| `PUT` | `/api/v1/admin/users/{id}` | `ADMIN` | `200`, `400`, `401`, `403`, `404` | Modifier prénom, nom et rôle (`STUDENT`/`TEACHER`, hors `ADMIN`) |
| `PATCH` | `/api/v1/admin/users/{id}/activate` | `ADMIN` | `200`, `401`, `403`, `404`, `409` | Activer un compte (`409` si déjà `ACTIVE`) |
| `PATCH` | `/api/v1/admin/users/{id}/deactivate` | `ADMIN` | `200`, `400`, `401`, `403`, `404`, `409` | Désactiver un compte (interdit sur soi-même ou un `ADMIN`) |
| `DELETE` | `/api/v1/admin/users/{id}` | `ADMIN` | `204`, `400`, `401`, `403`, `404` | Supprimer un compte (interdit sur soi-même ou un `ADMIN`) |

### POST /api/v1/auth/register — Inscription (public)

**Corps JSON :**
```json
{
  "firstName": "Ali",
  "lastName": "Ben Salah",
  "email": "ali@esprit.tn",
  "password": "Password123",
  "role": "STUDENT"
}
```

**Réponse 201 :**
```json
{
  "id": "64f1a2b3c4d5e6f7a8b9c0d1",
  "firstName": "Ali",
  "lastName": "Ben Salah",
  "email": "ali@esprit.tn",
  "role": "STUDENT",
  "status": "ACTIVE",
  "createdAt": "2024-11-27T11:30:00Z"
}
```

**Codes :** `201` succès · `400` validation ou rôle invalide · `409` email déjà utilisé

---

### POST /api/v1/auth/login — Connexion (public)

**Corps JSON :**
```json
{
  "email": "admin@elearning.com",
  "password": "Admin123!"
}
```

**Réponse 200 :**
```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9...",
  "tokenType": "Bearer",
  "user": {
    "id": "64f1a2b3c4d5e6f7a8b9c0d1",
    "firstName": "Admin",
    "lastName": "Skillora",
    "email": "admin@elearning.com",
    "role": "ADMIN",
    "status": "ACTIVE",
    "createdAt": "2024-11-27T11:00:00Z"
  }
}
```

**Codes :** `200` succès · `400` corps invalide · `401` identifiants incorrects

---

### GET /api/v1/users/me — Profil personnel (JWT requis)

**Header :** `Authorization: Bearer <token>`

**Réponse 200 :** Objet `UserResponse`.

**Codes :** `200` succès · `401` token absent ou invalide

---

### GET /api/v1/admin/users — Liste de tous les utilisateurs (ADMIN)

**Header :** `Authorization: Bearer <token admin>`

**Réponse 200 :** Tableau JSON de `UserResponse`.

**Codes :** `200` succès · `401` non authentifié · `403` rôle insuffisant

---

## 11. Swagger UI

**URL :** `http://localhost:8086/swagger-ui/index.html`

### Mode d'emploi

1. Appelez `POST /api/v1/auth/login` avec les identifiants admin.
2. Copiez la valeur du champ `token` dans la réponse.
3. Cliquez sur **Authorize** 🔓 (en haut à droite de Swagger).
4. Collez **uniquement le token** (sans le préfixe `Bearer`), puis cliquez **Authorize**.
5. Testez `GET /api/v1/users/me` ou `GET /api/v1/admin/users`.

---

## 12. Tests Postman

Pour les endpoints protégés, dans Postman : onglet **Authorization** → Type : **Bearer Token** → coller le token JWT.

| # | Requête | Body (résumé) | Code attendu |
|---|---|---|---|
| 1 | `POST /api/v1/auth/register` | `{firstName, lastName, email, password, role: "STUDENT"}` | `201` |
| 2 | `POST /api/v1/auth/register` | Même email qu'au test 1 | `409` |
| 3 | `POST /api/v1/auth/register` | `{password: "abc"}` (trop court) | `400` |
| 4 | `POST /api/v1/auth/register` | `{role: "ADMIN"}` | `400` |
| 5 | `POST /api/v1/auth/login` | `{email: "admin@elearning.com", password: "Admin123!"}` | `200` |
| 6 | `POST /api/v1/auth/login` | Mauvais mot de passe | `401` |
| 7 | `GET /api/v1/users/me` | — (sans token) | `401` |
| 8 | `GET /api/v1/users/me` | — (avec token admin) | `200` |
| 9 | `GET /api/v1/admin/users` | — (avec token étudiant) | `403` |
| 10 | `GET /api/v1/admin/users` | — (avec token admin) | `200` |

---

## 13. Tests curl (CMD Windows)

```cmd
:: Inscription
curl -X POST http://localhost:8086/api/v1/auth/register ^
  -H "Content-Type: application/json" ^
  -d "{\"firstName\":\"Ali\",\"lastName\":\"Ben Salah\",\"email\":\"ali@esprit.tn\",\"password\":\"Password123\",\"role\":\"STUDENT\"}"

:: Connexion admin
curl -X POST http://localhost:8086/api/v1/auth/login ^
  -H "Content-Type: application/json" ^
  -d "{\"email\":\"admin@elearning.com\",\"password\":\"Admin123!\"}"

:: Profil (remplacer TOKEN par la valeur réelle)
curl -X GET http://localhost:8086/api/v1/users/me ^
  -H "Authorization: Bearer TOKEN"

:: Liste admin
curl -X GET http://localhost:8086/api/v1/admin/users ^
  -H "Authorization: Bearer TOKEN"
```

---

## 14. Vérification

| Point | Comment vérifier |
|---|---|
| Eureka | `http://localhost:8761` → voir `USER-SERVICE` dans la liste |
| Actuator health | `GET http://localhost:8086/actuator/health` → `{"status":"UP", ...}` |
| Actuator info | `GET http://localhost:8086/actuator/info` → métadonnées de l'application |
| MongoDB Compass | Base `elearning_users` → collections `roles` (3 docs) et `users` (1 doc admin) |
| passwordHash | Doit commencer par `$2a$` (BCrypt) |

---

## Supervision

Le service expose les endpoints Spring Boot Actuator suivants (accessibles sans JWT) :

- **`GET /actuator/health`** : état global du service et détail des composants (`mongo`, `diskSpace`, `ping`, etc. grâce à `management.endpoint.health.show-details=always`).
- **`GET /actuator/info`** : informations sur le microservice (`info.app.name`, `info.app.version`, `info.app.description`).
- **`GET /actuator/metrics`** : métriques JVM, HTTP et système.

### Comportement UP / DOWN et synchronisation Eureka

- **Base MongoDB active :** `/actuator/health` répond `200 OK` avec `"status": "UP"` (composant `mongo` à `UP`). Eureka affiche l'instance `USER-SERVICE` en statut **`UP`**.
- **Panne de MongoDB :** grâce aux timeouts courts (`serverSelectionTimeoutMS=2000`, `connectTimeoutMS=2000`), `/actuator/health` détecte rapidement l'indisponibilité et répond `503 Service Unavailable` avec `"status": "DOWN"` et le composant `mongo` à `"DOWN"`. Avec `eureka.client.healthcheck.enabled=true` (réplication toutes les 5 s), Eureka bascule automatiquement l'instance vers **`DOWN`**. Les appels métier renvoient une réponse JSON **`503`** (`Service temporairement indisponible : base de données injoignable`).
- **Redémarrage de MongoDB :** dès que MongoDB redevient joignable, `/actuator/health` repasse à **`UP`** (`200 OK`) et Eureka remet automatiquement l'instance à **`UP`** en quelques secondes, **sans redémarrer `user-service`**.

---

## 15. Format JSON uniforme des erreurs

```json
{
  "timestamp": "2024-11-27T11:35:22.123456Z",
  "status": 409,
  "error": "Conflict",
  "message": "Email already in use: ali@esprit.tn",
  "path": "/api/v1/auth/register"
}
```

| Code | Situation |
|---|---|
| `400` | Validation échouée, rôle invalide, JSON malformé |
| `401` | Token absent/invalide, identifiants incorrects |
| `403` | Rôle insuffisant |
| `404` | Ressource introuvable |
| `409` | Email déjà utilisé |
| `503` | Base de données MongoDB injoignable |

---

## 16. Sécurité

| Mesure | Détail |
|---|---|
| **BCrypt** | Mots de passe jamais stockés en clair |
| **JWT stateless** | Aucune session serveur |
| **CSRF désactivé** | API REST stateless |
| **Rôles** | `STUDENT`, `TEACHER`, `ADMIN` — contrôle par URL dans `SecurityConfig` |
| **Normalisation email** | Trim + minuscules à l'inscription et au login |

---

## 17. Dépannage

| Erreur | Cause probable | Solution |
|---|---|---|
| `MongoTimeoutException` | MongoDB non démarré | Lancer MongoDB : `mongod` ou démarrer le service Windows |
| Port 8086 déjà utilisé | Un autre processus occupe le port | `netstat -ano \| findstr :8086` puis tuer le processus |
| `401` avec un token valide | Token expiré (> 24 h) | Se reconnecter pour obtenir un nouveau token |
| Service absent d'Eureka | Eureka non démarré avant user-service | Démarrer Eureka en premier, puis user-service |
| Eureka s'arrête brutalement | Classe de test Eureka lancée | Lancer uniquement `EurekaApplication`, pas `EurekaServerApplicationTests` |
| Erreur Lombok (`cannot find symbol`) | Lombok non activé dans l'IDE | IntelliJ : `File > Settings > Build > Compiler > Annotation Processors > Enable` |

---

## 18. Équipe

### Projet Skillora — 4DAS13 — ESPRIT

| Membre | Module |
|---|---|
| **Maram Dhambri** | Cours |
| **Badis Awedi** | Quiz / Examens |
| **Aymen Ben Salem** | Réclamations |
| **Dheker Derouiche** | Classes |
| **Saif Dkhaili** | Paiements |
| **Souleimen Belhadj** | Forum |
| *(commun)* | User / Authentification (ce service) |

**Encadrant :** Oussema Sellami

---

## 19. Communication inter-services

`user-service` joue le rôle de **hub de notifications** et d'annuaire utilisateur de la plateforme :
- **Synchrone (REST)** : expose `GET /api/v1/users/{id}/summary` (pour `complaint-service`, `classe-service`, `payment-service`) et `GET /api/v1/users/{id}/public` (pour l'enrichissement public des auteurs côté `forum-service`).
- **Asynchrone (RabbitMQ `skillora.events`)** : publie `user.activated`, `user.deactivated` et `user.deleted` (y compris sur `DELETE /api/v1/users/me`) ; consomme `complaint.#` sur `user-service.complaint-events` et `payment.#`, `class.#`, `course.#`, `exam.#`, `forum.#` sur `user-service.notifications` pour créer les notifications utilisateur (`GET /api/v1/users/me/notifications`, `PATCH /api/v1/users/me/notifications/{id}/read`). Le journal des événements est consultable via `GET /api/v1/admin/users/events`.

Pour l'architecture complète et les scénarios de test Swagger, voir [Backend/README-COMMUNICATION.md](../README-COMMUNICATION.md).
