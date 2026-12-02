# API Gateway — Skillora E-Learning Platform

> **Projet :** Skillora — Plateforme E-Learning  
> **Module :** Architecture Web Distribuée — 4DAS13  
> **Port :** `8085`  
> **Application Name (Eureka) :** `gateway`

Le module **gateway** est le point d'entrée HTTP unique (Spring Cloud Gateway WebFlux) devant les microservices **user-service** et **complaint-service**. Il assure le routage dynamique via Eureka (`lb://`), la gestion globale du CORS, les timeouts HTTP, la transmission transparente de l'en-tête `Authorization: Bearer ...` et une interface **Swagger UI centralisée**.

---

## 1. Architecture & Flux

```text
Client / Frontend (Angular :4200 / Swagger :8085)
                      │
                      ▼
        API GATEWAY (WebFlux :8085)
                      │
         ┌────────────┴────────────┐
         │ lb://USER-SERVICE       │ lb://COMPLAINT-SERVICE
         ▼                         ▼
   user-service (:8086)     complaint-service (:8087)
         │                         │
         ▼                         ▼
    MongoDB (:27017)           MySQL (:3306)
```

---

## 2. Tableau des routes configurées

| # | Route ID | Prédicat (`Path`) | URI cible (Eureka) | Filtres | Description |
|---|---|---|---|---|---|
| 0 | `complaint-complaints-api` | `/api/v1/complaints/**` | `lb://COMPLAINT-SERVICE` | — | Réclamations & réponses (`GET`, `POST`, `PUT`, `DELETE`) |
| 1 | `complaint-admin-api` | `/api/v1/admin/complaints/**` | `lb://COMPLAINT-SERVICE` | — | Admin réclamations (`GET`, `stats`, `assign`, `status`) |
| 2 | `complaint-categories-api` | `/api/v1/complaint-categories/**` | `lb://COMPLAINT-SERVICE` | — | Catégories (lecture authentifiée, CRUD `ADMIN`) |
| 3 | `complaint-statuses-api` | `/api/v1/complaint-statuses/**` | `lb://COMPLAINT-SERVICE` | — | Statuts en lecture seule |
| 4 | `user-auth-api` | `/api/v1/auth/**` | `lb://USER-SERVICE` | — | Inscription & connexion JWT (`register`, `login`) |
| 5 | `user-profile-api` | `/api/v1/users/**` | `lb://USER-SERVICE` | — | Profil utilisateur (`/me`, `/me/password`) |
| 6 | `user-admin-api` | `/api/v1/admin/users/**` | `lb://USER-SERVICE` | — | Admin utilisateurs (`GET`, `PUT`, `activate`, `deactivate`, `DELETE`) |
| 7 | `complaint-docs` | `/docs/complaint/**` | `lb://COMPLAINT-SERVICE` | `RewritePath=/docs/complaint/(?<segment>.*), /$\{segment}` | Document OpenAPI de `complaint-service` |
| 8 | `user-docs` | `/docs/user/**` | `lb://USER-SERVICE` | `RewritePath=/docs/user/(?<segment>.*), /$\{segment}` | Document OpenAPI de `user-service` |

---

## 3. Fonctionnalités transverses

- **CORS global** : autorise `http://localhost:4200` et `http://localhost:8085` pour les méthodes `GET, POST, PUT, PATCH, DELETE, OPTIONS` et tous les headers (`*`), avec `DedupeResponseHeader` par défaut pour éviter les doublons.
- **Timeouts** : `connect-timeout = 3000 ms`, `response-timeout = 15s`.
- **Sécurité / JWT** : aucune couche Spring Security sur le Gateway ; l'en-tête `Authorization: Bearer <token>` est transmis tel quel aux microservices.
- **Swagger UI centralisé** : accessible sur `http://localhost:8085/swagger-ui.html` (regroupant `Complaint Service` et `User Service`).
- **Actuator** : `/actuator/health`, `/actuator/info`, `/actuator/metrics`, `/actuator/gateway/routes`.

---

## 4. Ordre de démarrage

1. **MongoDB** (`:27017`) & **MySQL** (`:3306`)
2. **Eureka Server** (`:8761`) : `cd Backend/Eureka && .\mvnw.cmd spring-boot:run`
3. **user-service** (`:8086`) : `cd Backend/user-service && .\mvnw.cmd spring-boot:run`
4. **complaint-service** (`:8087`) : `cd Backend/complaint-service && .\mvnw.cmd spring-boot:run`
5. **gateway** (`:8085`) : `cd Backend/gateway && .\mvnw.cmd spring-boot:run`
