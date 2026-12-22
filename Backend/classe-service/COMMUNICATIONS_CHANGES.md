# classe-service — Communications (sync + async) — Modifications & résultats attendus

## Contexte
Implémentation Classroom de COMMUNICATIONS_IMPLEMENTATION_README.md (section Classroom) dans Backend/classe-service uniquement.

## Modifications réalisées

### A) Identité / configuration
- spring.application.name = skillora-classroom-service (Eureka).
- services.cours.check-enabled=true (flag désactivable seulement en profil dev).
- Suppression de l’usage Feign de services.cours.url (ligne commentée pour debug local uniquement).
- Ajout @EnableScheduling (relay outbox + job d’expiration).
- Propriétés: skillora.outbox.relay-delay-ms=1500, skillora.enrollment.pending-payment-ttl-minutes=30.

### B) Synchrone — Course (OpenFeign/Eureka)
- CourseClient : @FeignClient(name = "skillora-course-service") **sans** url/localhost/IP, GET /api/v1/courses/{id} avec id String.
- CourseDto stable : id(String), title, status, price, currency (@JsonIgnoreProperties(ignoreUnknown=true)).
- ClassroomServiceImpl.checkCourseExists : Course 404 -> ResourceNotFoundException (404) ; autres erreurs Feign/timeout/runtime -> ServiceUnavailableException (503 DEPENDENCY_UNAVAILABLE).
- courseId migré en String partout (entity Classroom, DTOs request/response, repository, service, controller).

### C) IDs cross-service / modèle
- studentId migré de Long -> String (JWT sub) : Enrollment, DTOs, repository, services, controllers, eligibility.
- instructorId migré en String (cohérence IDs). 
- EnrollmentRepository adapté (indByStudentId(String), indByClassroomIdAndStudentId, indByIdAndStudentId, roster paginé, recherche des PENDING expirés).

### D) Endpoints internes (/api/v1/internal/**, prévus pour service-token ROLE_INTERNAL)
- Conservé : GET /api/v1/internal/enrollments/eligibility?classId=&studentId= (IDs String, éligible seulement si ACTIVE).
- Ajouté : GET /api/v1/internal/enrollments/{enrollmentId}/payment-check?studentId=&courseId=
  - Réponse PaymentCheckResponse: exists, ownedByStudent, status, courseId, classId, payable.
  - payable=true seulement si enrollment existe + appartient au student + status PENDING_PAYMENT + courseId correspond + classe liée.
- Ajouté : GET /api/v1/internal/classes/{classId}/roster?status=ACTIVE&page=&size= -> liste paginée des studentId (String) des enrollments du statut demandé.

### E) Async — RabbitMQ (exchange/envelope/queues)
- Unification sur exchange topic unique skillora.events (suppression payment.exchange).
- Queues durables consommateur : classroom.payment.succeeded, classroom.payment.failed, classroom.payment.refunded, classroom.course.unpublished.
- Bindings : payment.succeeded, payment.failed, payment.refunded, course.unpublished.
- DLX skillora.dlx + DLQ <queue>.dlq par queue (dead-letter sur échec consumer).
- MessageConverter Jackson JSON + RabbitTemplate configuré.
- Listeners : PaymentEventsListener (succeeded/failed/refunded) et CourseEventsListener (course.unpublished).

### F) Outbox transactionnel + publications
- OutboxEvent + OutboxEventRepository (id=eventId UUID, eventType, outingKey, payload, createdAt, publishedAt, ttempts).
- OutboxPublisher : construit l’envelope standard (eventId, eventType, eventVersion, occurredAt, producer, correlationId, data) et écrit l’outbox dans la transaction métier courante.
- OutboxRelay (@Scheduled 1.5s) : publie les events non publiés vers skillora.events, marque publishedAt, incrémente ttempts en cas d’échec (retry/backoff naturel par poll).
- Événements publiés :
  - enrollment.activated (data: enrollmentId, classId, courseId, studentId) après activation réelle.
  - enrollment.cancelled (data: enrollmentId, classId, studentId, reason) raisons ADMIN | PAYMENT_FAILED | EXPIRED | REFUNDED.
  - enrollment.activation_failed (data: paymentId, enrollmentId, reason) quand un paiement réussit mais l’enrollment n’est pas activable.

### G) Consumers / règles métier / idempotence
- processed_event avec PK composite (event_id, consumer) ; vérification + insertion dans la même transaction que le changement d’état (ack/skip doublon).
- payment.succeeded : active **uniquement** un enrollment PENDING_PAYMENT (et cohérence student/course) ; idempotent. Si enrollment déjà CANCELLED/expiré/non activable/non trouvé -> **pas d’activation**, publication enrollment.activation_failed.
- payment.failed : annule un enrollment PENDING_PAYMENT + publie enrollment.cancelled(PAYMENT_FAILED) ; idempotent.
- payment.refunded : FULL -> annule + publie enrollment.cancelled(REFUNDED) ; PARTIAL -> no-op ; idempotent.
- course.unpublished : marque les classes du courseId en INACTIVE pour bloquer les **nouvelles** inscriptions (les enrollments ACTIVE existants restent inchangés). Pas de consumer CourseCreated.
- Job EnrollmentExpirationJob : PENDING_PAYMENT plus vieux que 30 min -> CANCELLED + enrollment.cancelled(EXPIRED).
- Suppression du listener log-only PaymentSucceededListener (remplacé par logique réelle).

### H) Sécurité / périmètre
- Aucun changement de la config sécurité JWT existante.
- Aucune shared-lib skillora-events-starter inventée : implémentation locale dans messaging/ + service/ + model/.
- DevController (profil dev) adapté au nouvel envelope.

## Fichiers modifiés
- pom.xml (inchangé fonctionnellement)
- src/main/resources/application.properties
- src/main/java/tn/esprit/classe/ClasseServiceApplication.java
- client/CourseClient.java, client/CourseDto.java
- config/RabbitMQConfig.java, config/DataInitializer.java
- controller/ClassroomController.java, controller/EnrollmentController.java, controller/InternalController.java, controller/DevController.java
- dto/ClassroomRequest.java, dto/ClassroomResponse.java, dto/EnrollmentRequest.java, dto/EnrollmentResponse.java
- model/Classroom.java, model/Enrollment.java, model/ProcessedEvent.java
- epository/ClassroomRepository.java, epository/EnrollmentRepository.java, epository/ProcessedEventRepository.java
- service/ClassroomService.java, service/ClassroomServiceImpl.java, service/EnrollmentService.java, service/EnrollmentServiceImpl.java, service/PaymentEventService.java

## Fichiers créés
- dto/PaymentCheckResponse.java
- dto/EventEnvelope.java
- dto/CourseUnpublishedEvent.java
- model/OutboxEvent.java
- epository/OutboxEventRepository.java
- service/OutboxPublisher.java
- service/OutboxRelay.java
- service/EnrollmentExpirationJob.java
- messaging/PaymentEventsListener.java
- messaging/CourseEventsListener.java

## Fichiers supprimés
- dto/PaymentData.java
- dto/PaymentSucceededEvent.java
- messaging/PaymentSucceededListener.java

## Résultats attendus (tests manuels)
1. **Eureka** : au démarrage, le service s’enregistre sous skillora-classroom-service.
2. **Sync Course** : création de classe avec courseId inexistant -> 404 Cours introuvable. Si skillora-course-service down/timeout/5xx -> 503 DEPENDENCY_UNAVAILABLE.
3. **Payment check** : GET /api/v1/internal/enrollments/{id}/payment-check?studentId=<owner>&courseId=<course> pour enrollment PENDING_PAYMENT du bon student -> {"payable":true,...} ; mauvais student/course/statut -> payable:false.
4. **payment.succeeded** (envelope sur skillora.events, routing key payment.succeeded) : enrollment PENDING_PAYMENT passe ACTIVE ; une ligne outbox_event enrollment.activated est créée puis published_at est renseigné par le relay.
5. **payment.succeeded sur enrollment non activable** (déjà CANCELLED/expiré/non PENDING_PAYMENT) : **aucune activation** ; outbox contient enrollment.activation_failed avec paymentId/enrollmentId/reason.
6. **Expiration 30 min** : un enrollment PENDING_PAYMENT avec enrolledAt > 30 min passe à CANCELLED; outbox publie enrollment.cancelled reason EXPIRED.
7. **payment.failed / payment.refunded** : payment.failed sur PENDING_PAYMENT -> CANCELLED + enrollment.cancelled(PAYMENT_FAILED). payment.refunded FULL -> CANCELLED + enrollment.cancelled(REFUNDED). PARTIAL -> aucun changement.
8. **course.unpublished** : les classes du courseId passent INACTIVE (nouvelles inscriptions bloquées), les enrollments ACTIVE existants restent ACTIVE.
9. **Idempotence** : rejouer le même eventId (même consumer) -> aucun double effet (ligne processed_events présente, événement ignoré).

## Vérification build
- cd Backend/classe-service && .\mvnw.cmd -DskipTests compile : **BUILD SUCCESS**.

## Notes de migration (base existante)
- studentId/courseId/instructorId passent en String (schéma DB à migrer).
- processed_events change de structure (PK composite event_id + consumer) : recréer/migrer la table en dev.
- Nouvelle table outbox_event à créer par JPA (ddl-auto=update) ou migration SQL.
