# course-service (Skillora) — Guide de test

Microservice Spring Boot (Java 17) de gestion des cours, leçons et ressources.
- Port : `8085`
- Eureka : `skillora-course-service`
- Base MySQL : `gestion_cours` (par défaut)

## 1) Prérequis

- JDK 17+
- Maven (ou wrapper `mvnw.cmd`)
- MySQL sur `localhost:3306` (user `root`, mot de passe vide par défaut)
- Eureka Server sur `http://localhost:8761` (recommandé)
- user-service sur `http://localhost:8086` (JWKS/JWT RS256)
- RabbitMQ sur `localhost:5672` (pour la publication async ; optionnel si `skillora.events.enabled=false`)

## 2) Configuration (variables d’environnement)

| Variable | Défaut | Description |
|---|---|---|
| `COURSE_DB_URL` | `jdbc:mysql://localhost:3306/gestion_cours?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC` | URL MySQL |
| `COURSE_DB_USER` | `root` | Utilisateur DB |
| `COURSE_DB_PASSWORD` | *(vide)* | Mot de passe DB |
| `JWT_JWKS_URI` | `http://localhost:8086/.well-known/jwks.json` | JWKS user-service |
| `JWT_ISSUER` | `skillora-user-service` | Issuer JWT |
| `JWT_AUDIENCE` | `skillora-api` | Audience JWT utilisateur |
| `SERVICE_TOKEN_AUDIENCE` | `skillora-course-service` | Audience token service (appels internes) |

Propriétés utiles : `skillora.events.enabled` (true), `skillora.events.outbox.delay-ms` (1500), `skillora.uploads.dir` (`./uploads`).

## 3) Démarrer le service

```powershell
cd Backend\course-service
.\mvnw.cmd spring-boot:run
```

Vérifications :
- Santé : `GET http://localhost:8085/actuator/health`
- Swagger : `http://localhost:8085/swagger-ui.html`
- OpenAPI : `http://localhost:8085/v3/api-docs`
- Eureka : le service apparaît comme `SKILLORA-COURSE-SERVICE`.

## 4) Tests automatisés

```powershell
cd Backend\course-service
.\mvnw.cmd test
```

Les tests utilisent H2 + Flyway + profil `test` (Rabbit listener désactivé, Eureka désactivé).

## 5) Tests manuels API (REST)

> Tous les endpoints `/api/v1/**` nécessitent un JWT Bearer (sauf actuator/swagger/uploads). 
> Récupérer un token via user-service (`POST /api/v1/auth/login`).

Dans Swagger, cliquer **Authorize** et coller le token (sans `Bearer`).

### 5.1 Créer un cours (TEACHER/ADMIN) — statut forcé à DRAFT

```powershell
$token = "<JWT_TEACHER_OU_ADMIN>"
$body = @{
  title="Spring Boot" description="Intro" category="IT" level="DEBUTANT"
  status="PUBLISHED" price=49.90 currency="EUR"
} | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri "http://localhost:8085/api/v1/courses" `
  -Headers @{ Authorization = "Bearer $token" } -ContentType "application/json" -Body $body
```
Attendu : **201**, `status` retourné = `DRAFT` (le statut demandé est ignoré à la création), `currency` = `EUR`.

### 5.2 Lister / consulter
```powershell
Invoke-RestMethod -Uri "http://localhost:8085/api/v1/courses?page=0&size=20" -Headers @{ Authorization = "Bearer $token" }
Invoke-RestMethod -Uri "http://localhost:8085/api/v1/courses/1" -Headers @{ Authorization = "Bearer $token" }
```
Attendu : **200**. Un STUDENT ne voit que les cours `PUBLISHED` (ou les siens) ; **404** si id inexistant.

### 5.3 Modifier / publier / dépublier / supprimer (owner ou ADMIN)
```powershell
# update (le status du body est ignoré)
$upd = @{ title="Spring Boot 2"; description="Maj"; category="IT"; level="INTERMEDIAIRE"; status="PUBLISHED"; price=59.90; currency="EUR" } | ConvertTo-Json
Invoke-RestMethod -Method Put -Uri "http://localhost:8085/api/v1/courses/1" -Headers @{ Authorization="Bearer $token" } -ContentType "application/json" -Body $upd

# publish (DRAFT -> PUBLISHED)
Invoke-RestMethod -Method Patch -Uri "http://localhost:8085/api/v1/courses/1/publish" -Headers @{ Authorization="Bearer $token" }

# unpublish (PUBLISHED -> DRAFT) => publie l'événement course.unpublished (reason UNPUBLISHED)
Invoke-RestMethod -Method Patch -Uri "http://localhost:8085/api/v1/courses/1/unpublish" -Headers @{ Authorization="Bearer $token" }

# delete => publie l'événement course.unpublished (reason DELETED)
Invoke-RestMethod -Method Delete -Uri "http://localhost:8085/api/v1/courses/1" -Headers @{ Authorization="Bearer $token" }
```
Erreurs attendues : **403** (non owner/non admin), **409** (transition publish/unpublish invalide), **404** (introuvable).

### 5.4 Leçons
```powershell
$lesson = @{ title="Intro"; content="..."; position=1 } | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri "http://localhost:8085/api/v1/courses/1/lessons" -Headers @{ Authorization="Bearer $token" } -ContentType "application/json" -Body $lesson
Invoke-RestMethod -Uri "http://localhost:8085/api/v1/courses/1/lessons" -Headers @{ Authorization="Bearer $token" }
Invoke-RestMethod -Uri "http://localhost:8085/api/v1/lessons/1" -Headers @{ Authorization="Bearer $token" }
```

### 5.5 Ressources (lien ou upload)
```powershell
# lien
$res = @{ name="Doc"; type="PDF"; url="https://example.com/doc.pdf"; size="1MB" } | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri "http://localhost:8085/api/v1/courses/1/resources" -Headers @{ Authorization="Bearer $token" } -ContentType "application/json" -Body $res

# upload (multipart)
curl.exe -X POST "http://localhost:8085/api/v1/courses/1/resources/upload" -H "Authorization: Bearer $token" -F "file=@C:\path\file.pdf" -F "name=Doc" -F "type=PDF"
```
Récupération/suppression : `GET/DELETE /api/v1/resources/{id}`. Les fichiers uploadés sont servis via `GET /uploads/<fichier>`.

## 6) Test sync inter-service (endpoint interne)

`GET /api/v1/internal/courses/{id}` — utilisé par les autres services (classe/payment/assessment).
- Sécurité : requiert un **service token** (JWT `typ=service`, scope `internal`, audience `skillora-course-service`), rôle `INTERNAL`. Un token utilisateur est refusé (**403**).
- Réponse : DTO cours stable (`id,title,description,category,level,status,price,currency,teacherId,...`).
- **404** si le cours n’existe pas.

Exemple (avec un service token valide) :
```powershell
Invoke-RestMethod -Uri "http://localhost:8085/api/v1/internal/courses/1" -Headers @{ Authorization = "Bearer $serviceToken" }
```

## 7) Test asynchrone (RabbitMQ / Outbox)

- Exchange : `skillora.events` (topic). Routing key : `course.unpublished`.
- Émission : **uniquement** sur `unpublish` (reason `UNPUBLISHED`) ou `delete` (reason `DELETED`). Aucun événement à la création ; aucun consumer `PaymentSucceeded`.
- Pattern outbox : l’événement est écrit en table `outbox_event` dans la même transaction, puis relayé vers RabbitMQ (poll ~1.5s).

Vérification :
1. Démarrer RabbitMQ puis le service (`skillora.events.enabled=true`).
2. Dépublier ou supprimer un cours.
3. Contrôler la DB : `SELECT * FROM outbox_event ORDER BY id DESC;` → `published_at` renseigné, `attempts` = 0.
4. Dans RabbitMQ Management (`http://localhost:15672`), binder une queue temporaire à `skillora.events` avec la routing key `course.unpublished` pour observer le message (enveloppe `eventId/eventType/eventVersion/occurredAt/producer/correlationId/data`).

Sans RabbitMQ, l’événement reste en outbox (`published_at` null) et sera relayé au prochain démarrage/disponibilité.

## 8) Notes

- La validation JWT est locale (JWKS) : user-service doit être joignable au moins pour exposer les clés.
- `courseId` est numérique (Long) côté course-service ; les appelants le transportent en String.
- Ne pas exposer/committer de secrets ; configurer les mots de passe DB/JWT via variables d’environnement.
