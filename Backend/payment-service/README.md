# Payment Service API Test Guide

This guide covers every HTTP endpoint exposed by the Payment service, including
the development-only payment simulator and Actuator endpoints.

## Base URLs

| Target | Base URL |
|---|---|
| Payment service | `http://localhost:8084` |
| API Gateway | `http://localhost:8089` |
| Swagger UI | `http://localhost:8089/swagger-ui.html` |
| Payment OpenAPI document through Gateway | `http://localhost:8089/api/payments/v3/api-docs` |
| Eureka dashboard | `http://localhost:8761` |

Use the Gateway base URL for all API examples below. Replace it with
`http://localhost:8084` to call the service directly.

All Payment business endpoints require a Bearer JWT issued by user-service,
except the provider webhook, which uses its HMAC signature instead. The Payment
service verifies the same `app.jwt.secret`; student refund requests are limited
to the caller's own payments and refund-review endpoints require the `ADMIN`
role. Swagger and Actuator endpoints remain public.

Payment and invoice collection endpoints are admin-only. Individual payment
and invoice details, payment status, payment-linked invoices, and invoice PDF
downloads are available only to the record owner or an admin. For student
payment creation, `studentId` must match the JWT subject (`sub`); admins may
initiate a payment for another student.
Card details must not be sent to this API; payment is completed by redirecting
the student to the returned `checkoutUrl`.

For Swagger, click **Authorize** and paste a JWT from user-service (without the
`Bearer ` prefix). Use a student token for student operations and an admin
token for refund review actions.

## 1. Start the dependencies and service

1. Start PostgreSQL and make sure database `payment_db` exists. Payment creates
   and uses its own `payment` schema by default.
2. Start Eureka on port `8761`.
3. Start RabbitMQ on port `5672`.
4. Start User, Course, and Classroom services. User must provide the service
   token/JWKS contracts, and Classroom must expose the internal payment-check
   endpoint before enrollment validation can work.
5. Publish the course and create a matching `PENDING_PAYMENT` enrollment for
   the student.
6. Start the Payment service with the `dev` profile to enable the simulator.
7. Start the Gateway on port `8089`.

From `Backend/payment-service` in PowerShell:

```powershell
$env:DB_URL = "jdbc:postgresql://localhost:5432/payment_db"
$env:DB_SCHEMA = "payment"
$env:DB_USERNAME = "postgres"
$env:DB_PASSWORD = "your-postgres-password"
$env:EUREKA_URL = "http://localhost:8761/eureka/"
$env:PAYMENT_WEBHOOK_SECRET = "local-test-secret"
$env:APP_JWT_SECRET = "ChangeMeWithAVeryLongSecretKey_AtLeast32Chars!"
$env:SERVICE_CLIENT_ID = "payment-service"
$env:SERVICE_CLIENT_SECRET = "<secret-issued-for-payment-service>"
$env:SERVICE_TOKEN_JWKS_URI = "<user-service-jwks-url>"
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Set `PAYMENT_WEBHOOK_SECRET` to the same value wherever webhook signatures are
generated. Set `APP_JWT_SECRET` to exactly the same value configured in
user-service. Set the service client credentials and JWKS URL to the values
agreed with the User service; the placeholders above are not valid credentials.
Both local secrets shown are development values; use private strong secrets
outside local development.
Flyway creates/updates the payment schema on startup.
The existing tables in the shared `public` schema are left untouched and will
not appear in Payment's new schema. If they contain payment records you need
to keep using, migrate those records deliberately after confirming their
schema and ownership; do not run `flyway repair` on the shared migration table.

In another terminal, confirm registration and health:

```powershell
curl.exe http://localhost:8084/actuator/health
curl.exe http://localhost:8761
```

## 2. Create a payment

`POST /api/payments` — creates a pending payment and returns its ID, transaction
reference, and checkout URL.

```powershell
$body = @{
    studentId = "student-demo-001"
    studentName = "Demo Student"
    courseId = "9001"
    enrollmentId = "7001"
    amount = 49.99
    currency = "EUR"
    paymentMethod = "CARD"
} | ConvertTo-Json

$payment = Invoke-RestMethod `
    -Method Post `
    -Uri "http://localhost:8089/api/payments" `
    -Headers @{ "Idempotency-Key" = [guid]::NewGuid().ToString() } `
    -ContentType "application/json" `
    -Body $body

$payment | ConvertTo-Json -Depth 5
$paymentId = $payment.id
$reference = $payment.transactionReference
```

Required: `studentId`, string `courseId`, string `enrollmentId`, positive
`amount` (up to two decimal places), and `paymentMethod` (`CARD` or
`BANK_TRANSFER`). A client-generated `Idempotency-Key` header is also required;
reuse it only when retrying the same request. `currency` defaults to the
configured currency (`EUR`), and `studentName` is optional. Payment checks the
enrollment with Classe and retrieves the course through Eureka before creating
the provider checkout. The enrollment must belong to the supplied student and
course and be in `PENDING_PAYMENT`; the course must be `PUBLISHED`, and its
price and (when returned by Course) currency must match the request. The
authoritative course title is used instead of the optional request title. For a
student JWT, `studentId` must match the JWT `sub`.

Expected: **201 Created**, initially with `status: "PENDING"`.

Avoid reusing the same `studentId` and `courseId` while an earlier payment is
pending, successful, or partially refunded; the API rejects another live
payment for that pair with **409 Conflict**.

## 3. Read payment details and status

`GET /api/payments/{id}` — full payment details, including `invoiceId` after
successful settlement. Only the payment owner or an admin may read it:

```powershell
Invoke-RestMethod "http://localhost:8089/api/payments/$paymentId" |
    ConvertTo-Json -Depth 5
```

`GET /api/payments/{id}/status` — status and last update time, for the owner
or an admin:

```powershell
Invoke-RestMethod "http://localhost:8089/api/payments/$paymentId/status" |
    ConvertTo-Json
```

Both return **404 Not Found** if the ID does not exist.

## 4. Search payment history

`GET /api/payments` is admin-only and supports optional `studentId` and `status`
filters and Spring pagination/sorting:

```powershell
# All payments
Invoke-RestMethod "http://localhost:8089/api/payments?page=0&size=20"

# Payments for one student
Invoke-RestMethod "http://localhost:8089/api/payments?studentId=student-demo-001&page=0&size=20"

# Successful payments, newest first
Invoke-RestMethod "http://localhost:8089/api/payments?status=SUCCESS&page=0&size=20&sort=createdAt,desc"
```

Valid statuses: `PENDING`, `SUCCESS`, `FAILED`, `PARTIALLY_REFUNDED`, and
`REFUNDED`.

## 5. Settle a payment in the dev profile

This endpoint exists only when Payment is started with profile `dev`.

`POST /api/dev/payments/{transactionReference}/simulate?outcome=SUCCESS`:

```powershell
Invoke-RestMethod `
    -Method Post `
    -Uri "http://localhost:8089/api/dev/payments/$reference/simulate?outcome=SUCCESS" |
    ConvertTo-Json
```

To simulate a declined payment instead:

```powershell
Invoke-RestMethod `
    -Method Post `
    -Uri "http://localhost:8089/api/dev/payments/$reference/simulate?outcome=FAILED" |
    ConvertTo-Json
```

Use a fresh payment for each outcome. `SUCCESS` changes the payment status and
creates an invoice; `FAILED` records a failed payment. Repeat the status request
above to verify the result.

## 6. Test the signed provider webhook

In production, the payment provider calls
`POST /api/payments/webhook`. The request body must be signed with
HMAC-SHA256 using `PAYMENT_WEBHOOK_SECRET`. This PowerShell example uses the
reference from the payment created earlier:

```powershell
$webhookBody = @{
    transactionReference = $reference
    status = "SUCCESS"
    reason = ""
} | ConvertTo-Json -Compress

$secret = "local-test-secret"
$hmac = [System.Security.Cryptography.HMACSHA256]::new(
    [System.Text.Encoding]::UTF8.GetBytes($secret)
)
$hash = $hmac.ComputeHash([System.Text.Encoding]::UTF8.GetBytes($webhookBody))
$signature = [System.BitConverter]::ToString($hash).Replace("-", "").ToLowerInvariant()

Invoke-RestMethod `
    -Method Post `
    -Uri "http://localhost:8089/api/payments/webhook" `
    -ContentType "application/json" `
    -Headers @{ "X-Payment-Signature" = $signature } `
    -Body $webhookBody
```

The exact raw body bytes used to compute the signature must be sent unchanged.
Expected: **200 OK**. An absent/invalid signature, malformed body, or unknown
transaction reference is rejected. Repeated notifications are handled
idempotently. For local manual testing, the dev simulator is simpler.

## 7. Retrieve the invoice

An invoice is created only after a payment succeeds.

`GET /api/payments/{id}/invoice` — find the invoice using the payment ID
(owner or admin):

```powershell
$invoice = Invoke-RestMethod "http://localhost:8089/api/payments/$paymentId/invoice"
$invoice | ConvertTo-Json -Depth 5
$invoiceId = $invoice.id
```

`GET /api/invoices/{id}` — get invoice metadata (owner or admin):

```powershell
Invoke-RestMethod "http://localhost:8089/api/invoices/$invoiceId" |
    ConvertTo-Json -Depth 5
```

`GET /api/invoices?page=0&size=20` — list all invoices (admin only). Optionally
filter by `studentId`:

```powershell
Invoke-RestMethod `
    "http://localhost:8089/api/invoices?page=0&size=20" |
    ConvertTo-Json -Depth 5
```

`GET /api/invoices/{id}/download` — download the PDF (owner or admin):

```powershell
curl.exe -L `
    "http://localhost:8089/api/invoices/$invoiceId/download" `
    -o "invoice-$invoiceId.pdf"
```

The invoice reads return **404 Not Found** if no matching invoice exists. A
pending or failed payment has no invoice.

## Service-to-service communication

### Synchronous calls

Payment checks the enrollment through Classroom's Eureka registration
(`skillora-classroom-service`) using
`GET /api/v1/internal/enrollments/{enrollmentId}/payment-check?studentId=...&courseId=...`.
It then fetches the course through Course (`skillora-course-service`) using
`GET /api/v1/courses/{courseId}`. The Classroom endpoint is restricted to
service tokens. Payment obtains those tokens from User's proposed
`POST /api/v1/auth/service-token` endpoint and validates inbound ownership
lookups against User's JWKS endpoint. All Payment API routes remain behind the
Gateway; internal ownership lookup is
`GET /api/v1/internal/payments/{paymentId}/ownership?userId=...`.

The Classroom and User contracts must be implemented by their owning services
before the full payment-creation and cross-service authorization flows work.
The Course response currently may omit currency; until Course adds it, Payment
uses its configured default currency for the course price.

### Asynchronous events

Payment writes `payment.succeeded`, `payment.failed`, and `payment.refunded`
events to a transactional database outbox in the same transaction as the
corresponding payment update. A scheduled relay publishes persistent JSON
envelopes to the durable `skillora.events` topic exchange with publisher
confirms. Failed publishes are retried with backoff; events are not sent to a
second exchange.

The event envelope includes `eventId`, event type/version, timestamp, producer,
correlation ID, and event data. Payment also consumes
`enrollment.activation_failed` from its durable
`payment.enrollment.activation_failed` queue. That listener deduplicates events
and automatically requests an idempotent provider refund when enrollment
activation fails. Repeated deliveries are safe; exhausted listener retries are
dead-lettered.

Payment requires the same RabbitMQ broker as the consumers. Configure
`RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USERNAME`, and
`RABBITMQ_PASSWORD` if it differs from local defaults. Configure the User
service-token integration with `SERVICE_CLIENT_ID`, `SERVICE_CLIENT_SECRET`,
`SERVICE_TOKEN_JWKS_URI`, `SERVICE_TOKEN_ISSUER`, and
`SERVICE_TOKEN_AUDIENCE`. Configure discovery with `EUREKA_URL`.

Course and Classroom must bind their own durable consumer queues to
`skillora.events`, use the shared envelope and deduplicate by `eventId`.
Classroom must also publish `enrollment.activation_failed` on the same exchange.
The shared JWT remains the current public API authentication mechanism; this
service-token integration does not replace it or introduce Keycloak.

## 8. Request and review a refund

The refund workflow requires a JWT. In Swagger, click **Authorize** and paste
the token from user-service (without the `Bearer ` prefix). Use a `STUDENT` token
to request a refund for that student's own payment; use an `ADMIN` token to
review and decide requests.

### Submit a refund request

`POST /api/payments/{paymentId}/refund-requests` — returns `201 Created` with
status `REQUESTED`. The `amount` is optional; if omitted, the request reserves
the remaining refundable balance not already reserved by another pending
request.

```powershell
$studentToken = "<student JWT issued by user-service>"
$refundRequest = @{
    amount = 10.00
    reason = "Partial refund test"
} | ConvertTo-Json

Invoke-RestMethod `
    -Method Post `
    -Uri "http://localhost:8089/api/payments/$paymentId/refund-requests" `
    -ContentType "application/json" `
    -Headers @{ Authorization = "Bearer $studentToken" } `
    -Body $refundRequest |
    ConvertTo-Json -Depth 5
```

### List pending requests (admin)

```text
GET /api/refund-requests?status=REQUESTED&page=0&size=20&sort=requestedAt,desc
```

Authorize this request with an admin JWT.

Admins can also retrieve a request with `GET /api/refund-requests/{refundId}`.
The student or an admin can view payment refund history with
`GET /api/payments/{paymentId}/refunds`.

### Approve a request (admin)

```text
POST /api/refund-requests/{refundId}/approve
```

Approval calls the configured payment provider. On success, the request becomes
`COMPLETED` and the payment's refunded amount/status is updated. If the provider
fails, the request is recorded as `FAILED` and the API returns `502`.

### Reject a request (admin)

```powershell
$adminToken = "<admin JWT issued by user-service>"
$decision = @{ reason = "Outside the refund period" } | ConvertTo-Json
Invoke-RestMethod `
    -Method Post `
    -Uri "http://localhost:8089/api/refund-requests/$refundId/reject" `
    -ContentType "application/json" `
    -Headers @{ Authorization = "Bearer $adminToken" } `
    -Body $decision |
    ConvertTo-Json -Depth 5
```

Only requests with `REQUESTED` status can be approved or rejected. A request
can only be created for a `SUCCESS` or `PARTIALLY_REFUNDED` payment, and
outstanding requests reserve their amounts to prevent over-refunding. Statuses
are `REQUESTED`, `COMPLETED`, `REJECTED`, and `FAILED`. The previous
`POST /api/payments/{id}/refund` direct-refund endpoint is replaced by this
approval workflow.

## 9. Actuator endpoints

These are direct service URLs:

```powershell
curl.exe http://localhost:8084/actuator/health
curl.exe http://localhost:8084/actuator/info
curl.exe http://localhost:8084/actuator/metrics
```

## Endpoint checklist

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/api/payments` | Initiate payment |
| `GET` | `/api/payments` | Admin-only search/list payments |
| `GET` | `/api/payments/{id}` | Read payment details (owner/admin) |
| `GET` | `/api/payments/{id}/status` | Read payment status (owner/admin) |
| `GET` | `/api/payments/{id}/invoice` | Find invoice by payment (owner/admin) |
| `POST` | `/api/payments/{id}/refund-requests` | Submit a refund request (student JWT) |
| `GET` | `/api/payments/{id}/refunds` | Read payment refund history (owner/admin JWT) |
| `GET` | `/api/refund-requests` | Admin refund review queue |
| `GET` | `/api/refund-requests/{id}` | Admin refund request details |
| `POST` | `/api/refund-requests/{id}/approve` | Approve and process a refund (admin JWT) |
| `POST` | `/api/refund-requests/{id}/reject` | Reject a refund request (admin JWT) |
| `POST` | `/api/payments/webhook` | Settle payment from signed provider notification |
| `POST` | `/api/dev/payments/{reference}/simulate` | Simulate provider result (`dev` profile only) |
| `GET` | `/api/invoices` | Admin-only invoice listing (optionally filtered by student) |
| `GET` | `/api/invoices/{id}` | Read invoice metadata (owner/admin) |
| `GET` | `/api/invoices/{id}/download` | Download invoice PDF (owner/admin) |
| `GET` | `/actuator/health` | Service/database health |
| `GET` | `/actuator/info` | Service information |
| `GET` | `/actuator/metrics` | Available metrics |

Payment and invoice data is persisted in PostgreSQL database `payment_db`.
