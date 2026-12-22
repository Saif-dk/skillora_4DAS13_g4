# Événements RabbitMQ - course-service

## Périmètre

Intégration limitée à `course-service` (aucun autre microservice modifié).

## Exchange

- Nom : `skillora.events`
- Type : `TopicExchange`
- Constante : `RabbitMQConfig.SKILLORA_EXCHANGE`

## Publication (outbox)

Les événements sont écrits dans la table `outbox_event` dans la même transaction métier, puis relayés vers RabbitMQ par `CourseEventPublisher` (poll planifié). Format enveloppe :

```json
{
  "eventId": "uuid",
  "eventType": "CourseUnpublished",
  "eventVersion": 1,
  "occurredAt": "2026-...",
  "producer": "skillora-course-service",
  "correlationId": "uuid",
  "data": { "eventId": "...", "courseId": 1, "reason": "UNPUBLISHED|DELETED", "occurredAt": "..." }
}
```

### `CourseUnpublished`

- Routing key : `course.unpublished`
- Déclenchement : après `unpublishCourse` (reason `UNPUBLISHED`) ou `deleteCourse` (reason `DELETED`), dans la transaction métier.
- Payload `data` (`CourseUnpublishedEvent`) : `eventId`, `courseId`, `reason`, `occurredAt`.

## Consommation

Aucune. Le listener `PaymentSucceeded` (log-only) a été retiré ; la gestion d'enrollment appartient à `classe-service`.

## Stockage

- `outbox_event` (`V3__create_outbox_event.sql`) : `event_id` unique, `routing_key`, `payload`, `created_at`, `published_at`, `attempts`.
- `processed_events` (`V2__create_processed_events.sql`) conservée pour compatibilité schéma existante.

## Tests

- `CourseEventPublisherTest` : vérifie la mise en file outbox (type, routing key, payload).
