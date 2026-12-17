# Microservice Gestion des paiements : tests de l'API et supervision

Microservice développé avec **Spring Boot + PostgreSQL** (Flyway), utilisant les tables `payments`, `invoices` et `refunds`.
Il est intégré au **même serveur Eureka** et à la **même Gateway** que le microservice Examen, et n'a pas
d'autre communication avec les autres microservices (pas de Feign, pas de RabbitMQ, pas de JWT pour le moment).

## Informations générales

- **Nom du service** : `PAYMENT-SERVICE` (`spring.application.name=payment-service`)
- **URL de base** : `http://localhost:8084/api`
- **Via la Gateway** : `http://localhost:8089/api`
- **Swagger UI** : http://localhost:8084/swagger-ui.html (ou celui de la Gateway : http://localhost:8089/swagger-ui.html)
- **OpenAPI JSON** : http://localhost:8084/v3/api-docs
- **Eureka Dashboard** : http://localhost:8761
- **PostgreSQL** : `jdbc:postgresql://localhost:5432/payment_db`

## Ce qui a été fait pour l'intégration (comme Examen)

| Élément | Détail |
|---|---|
| Dépendance | `spring-cloud-starter-netflix-eureka-client` |
| Classe principale | `@EnableDiscoveryClient` |
| `application.yml` | `eureka.client.service-url.defaultZone=http://eureka:eureka123@localhost:8761/eureka`, `register-with-eureka=true`, `fetch-registry=true`, `prefer-ip-address=true`, `healthcheck.enabled=true` |
| Actuator | `health,info,metrics` avec `show-details=always` |
| Gateway | 3 routes ajoutées dans `../gateway/src/main/resources/application.properties` |

### Routes de la Gateway (fichier `../gateway/src/main/resources/application.properties`)

| Route | Chemin | Destination |
|---|---|---|
| `payment-docs` | `/api/payments/v3/api-docs` | `lb://payment-service` (`SetPath=/v3/api-docs`) |
| `payment` | `/api/payments/**` | `lb://payment-service` |
| `payment-invoices` | `/api/invoices/**` | `lb://payment-service` |

Les routes d'Examen n'ont pas été modifiées ; une entrée `Payment` est ajoutée dans le Swagger UI de la Gateway.

## Prérequis

1. PostgreSQL démarré, avec une base **vide** `payment_db` (les tables sont créées par Flyway au démarrage).
2. Eureka Server démarré (port 8761).
3. Gateway démarrée (port 8089).
4. Microservice Paiement démarré (port 8084).

```powershell
# base de données (une seule fois)
& "C:\Program Files\PostgreSQL\16\bin\psql.exe" -U postgres -c "CREATE DATABASE payment_db;"

# démarrage (chemin SANS accent, ex. C:\dev\...)
$env:DB_PASSWORD="votre_mot_de_passe_postgres"
mvn spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Variables utiles : `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `EUREKA_URL`, `SERVER_PORT`, `PAYMENT_WEBHOOK_SECRET`, `PAYMENT_CURRENCY`.
Le profil `dev` active en plus l'endpoint de simulation du prestataire (voir ci-dessous).

> Si la base existe déjà avec l'ancienne version, Flyway applique automatiquement `V2__drop_outbox.sql`
> (suppression de la table `outbox_events`, devenue inutile). Ne pas modifier `V1`.

---

## 1. Paiements

Le montant, la référence de l'étudiant et du cours sont envoyés dans la requête (pas d'appel aux autres services).
Aucune donnée de carte bancaire n'est stockée : l'étudiant paie chez le prestataire.

### Créer un paiement (POST) : 201

```bash
curl -X POST http://localhost:8084/api/payments \
  -H "Content-Type: application/json" \
  -d '{
    "studentId": "u1",
    "studentName": "Alice Test",
    "courseId": 1,
    "courseTitle": "Java Basics",
    "amount": 150.00,
    "currency": "EUR",
    "paymentMethod": "CARD"
  }'
```

Réponse : le paiement avec `status: "PENDING"`, une `transactionReference` (`SIM-...`) et un `checkoutUrl`.
`enrollmentId` et `currency` sont optionnels. `paymentMethod` : `CARD` ou `BANK_TRANSFER`.

Erreurs : **400** (données invalides), **409** (l'étudiant a déjà un paiement en cours ou réussi pour ce cours), **502** (prestataire indisponible).

### Lister / historique (GET) : 200

```bash
curl "http://localhost:8084/api/payments"
curl "http://localhost:8084/api/payments?studentId=u1"
curl "http://localhost:8084/api/payments?status=SUCCESS&page=0&size=20&sort=createdAt,desc"
```

### Consulter un paiement (GET) : 200 / 404

```bash
curl http://localhost:8084/api/payments/1
```

### Consulter le statut (GET) : 200 / 404

```bash
curl http://localhost:8084/api/payments/1/status
```

Statuts : `PENDING`, `SUCCESS`, `FAILED`, `PARTIALLY_REFUNDED`, `REFUNDED`.

### Confirmer le paiement : simulation du prestataire (profil `dev`)

```bash
curl -X POST "http://localhost:8084/api/dev/payments/SIM-xxxx/simulate?outcome=SUCCESS"
curl -X POST "http://localhost:8084/api/dev/payments/SIM-xxxx/simulate?outcome=FAILED"
```

### Confirmer le paiement : webhook réel signé (HMAC-SHA256) : 200 / 400

```bash
BODY='{"transactionReference":"SIM-xxxx","status":"SUCCESS"}'
SIG=$(printf '%s' "$BODY" | openssl dgst -sha256 -hmac "change-me" | awk '{print $2}')
curl -X POST http://localhost:8084/api/payments/webhook \
  -H "Content-Type: application/json" -H "X-Payment-Signature: $SIG" -d "$BODY"
```

Un `SUCCESS` passe le paiement à `SUCCESS` et **crée la facture** ; un message répété est ignoré (idempotent).
Un paiement `PENDING` depuis plus de 30 minutes passe automatiquement à `FAILED`.

## 2. Remboursements

### Rembourser (POST) : 200 / 404 / 409 / 502

```bash
# remboursement partiel
curl -X POST http://localhost:8084/api/payments/1/refund \
  -H "Content-Type: application/json" \
  -d '{"amount": 50.00, "reason": "Remboursement partiel", "requestedBy": "admin"}'

# remboursement total (sans montant)
curl -X POST http://localhost:8084/api/payments/1/refund \
  -H "Content-Type: application/json" \
  -d '{"reason": "Paiement en double"}'
```

**409** si le paiement n'est pas `SUCCESS`/`PARTIALLY_REFUNDED` ou si le montant dépasse le reste remboursable.

## 3. Factures

### Télécharger la facture en PDF (GET) : 200 / 404

```bash
curl -OJ http://localhost:8084/api/invoices/1/download
```

L'`invoiceId` est visible dans `GET /api/payments/{id}` une fois le paiement réussi.

---

## 4. Tests via la Gateway

Remplacer `localhost:8084` par `localhost:8089` :

```bash
curl http://localhost:8089/api/payments
curl -X POST http://localhost:8089/api/payments -H "Content-Type: application/json" \
  -d '{"studentId":"u1","courseId":1,"amount":150,"paymentMethod":"CARD"}'
```

Le webhook du prestataire passe aussi par `/api/payments/webhook` ; il est protégé par la signature HMAC.

## 5. Supervision (Actuator) et Eureka

```bash
curl http://localhost:8084/actuator/health     # {"status":"UP", PostgreSQL ...}
curl http://localhost:8084/actuator/info
curl http://localhost:8084/actuator/metrics
```

http://localhost:8761 : `PAYMENT-SERVICE` doit apparaître avec le statut **UP** (comme `EXAMEN-SERVICE` et `GATEWAY`).

## 6. Tests unitaires

```bash
mvn test        # 22 tests : signature du webhook, règlement, remboursement, création de paiement
```

## 7. Tester avec Swagger (authentification)

- **URLs** : `http://localhost:8084/swagger-ui.html` (direct) ou `http://localhost:8089/swagger-ui.html` (via Gateway, définition **Payment Service**).
- Le service valide les jetons JWT (HS256, `sub = userId String`, `role`) émis par `user-service` et bloque tout utilisateur présent dans `blocked_users` (`403`). Le webhook `/api/payments/webhook` utilise une signature HMAC `X-Payment-Signature`.

## 8. Communication inter-services

- **Synchrone (OpenFeign)** : lors de `POST /api/payments`, vérifie le statut `ACTIVE` de l'utilisateur via `USER-SERVICE`, l'éligibilité de l'inscription via `classe-service` (`GET /api/v1/internal/enrollments/eligibility`), et lit le prix du cours via `skillora-course-service` (`GET /api/v1/courses/{id}`).
- **Asynchrone (RabbitMQ `skillora.events`)** : publie `payment.succeeded`, `payment.failed` et `payment.refunded` ; consomme `user.#` sur `payment-service.events` pour maintenir `blocked_users`. Journal `ADMIN` : `GET /api/v1/admin/payments/events`.
- Voir le guide global : [Backend/README-COMMUNICATION.md](../README-COMMUNICATION.md).

### Étapes d'authentification Swagger (services protégés)

1. Appeler `POST /api/v1/auth/login` sur `user-service` (`8086`) avec un compte existant.
2. Copier la valeur du champ `token` de la réponse.
3. Cliquer sur **Authorize** (cadenas).
4. Coller le token **SANS** `Bearer` et **SANS** guillemets.
5. Cliquer sur **Authorize** puis sur **Close** (token valide 24 h).

### Comptes de test

| Rôle | Email | Mot de passe | Création |
|---|---|---|---|
| `ADMIN` | `admin@elearning.com` | `Admin123!` | Compte par défaut (`user-service`) |
| `STUDENT` | *(au choix)* | *(min 8 car.)* | Via `POST /api/v1/auth/register` |
| `TEACHER` | *(au choix)* | *(min 8 car.)* | Via `POST /api/v1/auth/register` |

### Codes HTTP attendus

| Situation | Code attendu |
|---|---|
| Sans token (sur un service protégé par JWT) | `401 Unauthorized` |
| Mauvais rôle | `403 Forbidden` |
| Requête valide avec le bon token | `200 OK` / `201 Created` |

> **Remarque :** L'autorisation **Authorize** est enregistrée **par page Swagger** (`8084`, `8086`, `8089` sont séparés) ; le token est à recoller si vous changez de page.
