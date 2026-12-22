# Skillora — What Each Service Must Add (Sync and Async)

Companion to `SERVICE_COMMUNICATIONS_GUIDE.md`. All design choices are already
made below; each service only has to implement its own section.

> Statuses ("exists", "missing") come from the guide, not from the source code.
> Verify them in the code before starting.

Priority: **P0** = fixes a risk in a flow that already exists (money, access, lost data).
**P1** = a missing flow needed end to end.

---

## 1. Rules for every service

**IDs and names**

- All cross-service IDs are **Strings** (user ID = JWT `sub`). Classroom changes `studentId` from `Long` to `String`; `courseId` is a String everywhere.
- English names only. Eureka IDs: `skillora-course-service`, `skillora-classroom-service`, `skillora-assessment-service`, `skillora-forum-service`, `skillora-payment-service`, `skillora-complaint-service`, `skillora-user-service`, `skillora-notification-service`.

**Synchronous calls**

- `@FeignClient(name = "<eureka-id>")` only: no `url=`, no `localhost`, no IPs.
- Timeouts: connect 1 s, read 3 s. Retry only `GET` (max 2). Never blindly retry a `POST`.
- Resilience4j circuit breaker per downstream service.
- Downstream `404` / invalid reference → return `400`/`404`/`422`. Timeout, `5xx` or open circuit → return `503 DEPENDENCY_UNAVAILABLE`. **Fail closed** for money and access.
- Check flags such as `check-enabled` may be `false` only in the `dev` profile.
- Pass `X-Correlation-Id` on every call.
- Internal endpoints live under `/api/v1/internal/**`, require a **service token** (scope `internal`, issued by User service), and are not routed by the Gateway. Never forward an end-user JWT to an internal endpoint; pass `userId`/`studentId` as a parameter after authorising the user.

**Asynchronous messaging**

- One topic exchange `skillora.events`. Routing key `<domain>.<event>` in lowercase (for example `payment.succeeded`). `payment.exchange` is retired.
- Queue per consumer and event: `<consumer>.<domain>.<event>`, durable, with dead-letter exchange `skillora.dlx` and queue `<queue>.dlq`. Persistent messages, publisher confirms.
- Every event uses this envelope (no secrets, only needed fields, consumers ignore unknown fields):

```json
{
  "eventId": "uuid",
  "eventType": "PaymentSucceeded",
  "eventVersion": 1,
  "occurredAt": "2026-12-19T10:15:30Z",
  "producer": "skillora-payment-service",
  "correlationId": "uuid",
  "data": { }
}
```

- **Publishers use a transactional outbox:** the event row is written in the same DB transaction as the business change; a relay (poll every 1–2 s, retry with backoff) publishes it. Alert if the oldest unpublished row is older than a few minutes.

```sql
-- adapt types to your database
CREATE TABLE outbox_event (
  id UUID PRIMARY KEY,               -- = eventId
  event_type VARCHAR(100) NOT NULL,
  routing_key VARCHAR(150) NOT NULL,
  payload TEXT NOT NULL,             -- full envelope
  created_at TIMESTAMP NOT NULL,
  published_at TIMESTAMP NULL,
  attempts INT NOT NULL DEFAULT 0
);
```

- **Consumers are idempotent:** insert the event ID into `processed_event` in the same transaction as the state change; a duplicate key means "ack and skip". Retry 3–5 times with backoff, then dead-letter and alert. Never assume ordering: check the current state before changing it.

```sql
CREATE TABLE processed_event (
  event_id UUID NOT NULL,
  consumer VARCHAR(100) NOT NULL,
  processed_at TIMESTAMP NOT NULL,
  PRIMARY KEY (event_id, consumer)
);
```

- Build the envelope, outbox relay, `processed_event` handling and Feign defaults once in a shared library (for example `skillora-events-starter`) and reuse it in all services.
- A listener that only logs is removed.

**Business rules fixed for enrollment and payment**

- `enrollmentId` is required for class-enrollment payments.
- A `PENDING_PAYMENT` enrollment expires after **30 minutes**.
- A payment that succeeds after its enrollment expired or was cancelled is **refunded automatically**.
- A **full refund cancels** the enrollment; a **partial refund keeps** it active.

---

## 2. Event catalog

| Event | Routing key | Producer | Consumers | Main `data` fields | Status |
|---|---|---|---|---|---|
| `PaymentSucceeded` | `payment.succeeded` | Payment | Classroom, Notification | paymentId, studentId, courseId, enrollmentId, amount, currency | Exists; move to common envelope/exchange |
| `PaymentFailed` | `payment.failed` | Payment | Classroom, Notification | paymentId, studentId, enrollmentId, reasonCode | Missing |
| `PaymentRefunded` | `payment.refunded` | Payment | Classroom, Notification | paymentId, refundId, studentId, enrollmentId, refundType (`FULL`/`PARTIAL`), amount | Missing |
| `EnrollmentActivated` | `enrollment.activated` | Classroom | Notification | enrollmentId, classId, courseId, studentId | Missing |
| `EnrollmentCancelled` | `enrollment.cancelled` | Classroom | Notification | enrollmentId, classId, studentId, reason (`PAYMENT_FAILED`, `EXPIRED`, `REFUNDED`, `ADMIN`) | Missing |
| `EnrollmentActivationFailed` | `enrollment.activation_failed` | Classroom | Payment | paymentId, enrollmentId, reason | New |
| `CourseUnpublished` | `course.unpublished` | Course | Classroom | courseId, reason (`UNPUBLISHED`/`DELETED`) | New |
| `ExamPublished` | `exam.published` | Assessment | Notification | examId, courseId, classId, title, startsAt, publishedAt | Missing |
| `CommentCreated` | `comment.created` | Forum | Notification | postId, commentId, postAuthorId, commenterId | Missing |
| `ComplaintCreated` | `complaint.created` | Complaint | Notification | complaintId, ownerId, type, createdAt | Missing |
| `ComplaintStatusChanged` | `complaint.status_changed` | Complaint | Notification | complaintId, ownerId, fromStatus, toStatus, actorType, changedAt | Missing |
| `UserRegistered` | `user.registered` | User | Notification | userId, role, email, displayName, locale | Missing |

## 3. Internal REST catalog

| Provider | Endpoint | Caller | Returns | Status |
|---|---|---|---|---|
| Course | `GET /api/v1/courses/{id}` | Classroom, Assessment, Payment | id, title, status, price, currency | Exists; keep the DTO stable |
| Classroom | `GET /api/v1/internal/enrollments/eligibility?classId=&studentId=` | Assessment | `eligible` only if `ACTIVE` | Exists; add Eureka registration and service-token auth |
| Classroom | `GET /api/v1/internal/enrollments/{enrollmentId}/payment-check?studentId=&courseId=` | Payment | exists, ownedByStudent, status, courseId, classId, payable | New |
| Classroom | `GET /api/v1/internal/classes/{classId}/roster?status=ACTIVE&page=&size=` | Notification | paged student IDs | New |
| Payment | `GET /api/v1/internal/payments/{paymentId}/ownership?userId=` | Complaint | exists, ownedByUser, status, amount | New |
| User | `POST /api/v1/internal/users/lookup` (list of IDs) | Notification | id, displayName, email, locale (minimum fields) | New |
| User | `POST /api/v1/auth/service-token` (client credentials) | All services | short-lived token, scope `internal` | New |

---

## 4. Per-service work

### Course

**Synchronous**
- [ ] **P1** Keep `GET /api/v1/courses/{id}` stable (id, title, status, price, currency) and return a correct `404` for a missing course.
- [ ] Do not call User to validate JWTs; validate them locally.

**Asynchronous**
- [ ] **P1** Publish `course.unpublished` (reason `UNPUBLISHED` or `DELETED`) through the outbox when a course is unpublished or deleted.
- [ ] **P1** Remove the `course.created` publisher (no consumer needs it, because other services look the course up live).
- [ ] **P1** Remove the `PaymentSucceeded` listener (it only logs; enrollment belongs to Classroom).
- [ ] Do not consume enrollment events.
- [ ] Update `course-service/docs/events.md`.

### Classroom

**Synchronous**
- [ ] **P0** Fix the Course client: Eureka ID `skillora-course-service`, remove `http://localhost:8081`, enable the check by default, return `503` when Course is down.
- [ ] **P0** Register in Eureka as `skillora-classroom-service` and protect the eligibility endpoint with the service token.
- [ ] **P0** Add `payment-check` for Payment.
- [ ] **P1** Add the paged `roster` endpoint for Notification.
- [ ] **P1** Change `studentId` from `Long` to `String` (database, DTOs, events).

**Asynchronous**
- [ ] Keep the `PaymentSucceeded` activation (activate only `PENDING_PAYMENT`, deduplicate by `eventId`); change the binding to `skillora.events` / `payment.succeeded`.
- [ ] **P0** Consume `payment.failed`: cancel the pending enrollment and publish `enrollment.cancelled` (`PAYMENT_FAILED`).
- [ ] **P0** Scheduled job: cancel `PENDING_PAYMENT` enrollments older than 30 minutes and publish `enrollment.cancelled` (`EXPIRED`).
- [ ] **P0** On `payment.succeeded` for an already cancelled/expired enrollment: do not activate; publish `enrollment.activation_failed`.
- [ ] **P1** Publish `enrollment.activated` after activation.
- [ ] **P1** Consume `payment.refunded`: on `FULL`, cancel the enrollment and publish `enrollment.cancelled` (`REFUNDED`); on `PARTIAL`, do nothing.
- [ ] **P1** Consume `course.unpublished`: block new enrollments for that course's classes; existing `ACTIVE` enrollments stay.
- [ ] Do not add a `CourseCreated` consumer.
- [ ] Add DLQ and retry to all consumers.

### Assessment

**Synchronous**
- [ ] **P0** Before a student starts or submits an exam, call Classroom eligibility. Return `403` if not `ACTIVE`, `503` if Classroom is down. Enforce this on the server, not only in the frontend.
- [ ] **P0** Replace the TODO in `ExamenService`: on exam create/update, call Course to verify `courseId` (Feign + Eureka, String ID, `400`/`503` mapping).
- [ ] Do not call User; take identity from the JWT.

**Asynchronous**
- [ ] **P1** Publish `exam.published` through the outbox after the exam is saved as published. Rename `ExamenPublie` to `ExamPublished` (class, event, queue).

### Forum

Forum stays **course-independent**.

**Synchronous**
- [ ] No Course call. Do not call User for the author; take ID, email and role from the JWT.

**Asynchronous**
- [ ] **P1** Publish `comment.created` (to notify the post author) after the comment is saved.
- [ ] Do not publish `PostCreated` and do not consume `CourseCreated`.

### Payment

**Synchronous**
- [ ] Keep the Course call (course is published and amount matches the price); a Course failure is visible to the caller.
- [ ] **P0** Before charging a class enrollment, call Classroom `payment-check` (exists, belongs to the student, `PENDING_PAYMENT`, matches course/class). Make `enrollmentId` required for enrollment payments.
- [ ] **P0** Add an idempotency key on payment creation and on provider calls so a retry cannot charge twice.
- [ ] **P1** Add `GET /api/v1/internal/payments/{paymentId}/ownership?userId=` for Complaint.
- [ ] Keep provider errors (`PROVIDER_ERROR`) separate from `DEPENDENCY_UNAVAILABLE`. Use String `studentId`.

**Asynchronous**
- [ ] **P0** Replace log-only publishing with the outbox. Publish each event **once** to `skillora.events` (stop publishing to both `payment.exchange` and `skillora.events`) using the common envelope.
- [ ] **P0** Publish `payment.failed` on a definitive provider failure or expiry.
- [ ] **P0** Publish `payment.refunded` after a successful refund, with `refundType` and amount.
- [ ] **P1** Consume `enrollment.activation_failed`: refund automatically.

### Complaint

**Synchronous**
- [ ] **P1** For payment-related complaints, call Payment `ownership` with the service token. If Payment is down, return `503`; do not save an unverified complaint. Skip the call for non-payment complaint types.
- [ ] Do not call User; use the JWT subject.

**Asynchronous**
- [ ] **P1** Publish `complaint.created` after the complaint is saved (outbox).
- [ ] **P1** Publish `complaint.status_changed` after each accepted status transition. Do not include the complaint text.

### User

**Synchronous**
- [ ] **P0** Issue service tokens (`POST /api/v1/auth/service-token`, scope `internal`). Sign JWTs with an asymmetric key and expose a JWKS endpoint so other services validate locally without sharing a secret. Claims: `sub` = canonical user ID, role, `iss`, `aud`.
- [ ] **P1** Add `POST /api/v1/internal/users/lookup` (bulk, minimum fields, service-token protected; never credentials or admin data).

**Asynchronous**
- [ ] **P1** Publish `user.registered` after registration commits (outbox). Never include passwords, hashes or tokens.

