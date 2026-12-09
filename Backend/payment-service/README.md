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

1. Start PostgreSQL and make sure database `payment_db` exists.
2. Start Eureka on port `8761`.
3. Start RabbitMQ on port `5672`.
4. Start Course service and publish the course that you intend to buy.
5. Start the Payment service with the `dev` profile to enable the simulator.
6. Start the Gateway on port `8089`.

From `Backend/payment-service` in PowerShell:

```powershell
$env:DB_URL = "jdbc:postgresql://localhost:5432/payment_db"
$env:DB_USERNAME = "postgres"
$env:DB_PASSWORD = "your-postgres-password"
$env:EUREKA_URL = "http://localhost:8761/eureka/"
$env:PAYMENT_WEBHOOK_SECRET = "local-test-secret"
$env:APP_JWT_SECRET = "ChangeMeWithAVeryLongSecretKey_AtLeast32Chars!"
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Set `PAYMENT_WEBHOOK_SECRET` to the same value wherever webhook signatures are
generated. Set `APP_JWT_SECRET` to exactly the same value configured in
user-service. Both examples are local-development values; use private strong
secrets outside local development.
Flyway creates/updates the payment schema on startup.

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
    courseId = 9001
    courseTitle = "Demo Course"
    enrollmentId = 7001
    amount = 49.99
    currency = "EUR"
    paymentMethod = "CARD"
} | ConvertTo-Json

$payment = Invoke-RestMethod `
    -Method Post `
    -Uri "http://localhost:8089/api/payments" `
    -ContentType "application/json" `
    -Body $body

$payment | ConvertTo-Json -Depth 5
$paymentId = $payment.id
$reference = $payment.transactionReference
```

Required: `studentId`, `courseId`, positive `amount` (up to two decimal places),
and `paymentMethod` (`CARD` or `BANK_TRANSFER`). `currency` defaults to the
configured currency (`EUR`). `studentName`, `courseTitle`, and `enrollmentId`
are optional. The IDs are stored as references; the service does not check
them against the Classe service. Before creating the payment, Payment makes a
synchronous Eureka-discovered HTTP call to Course, requires the course to be
`PUBLISHED`, and verifies that the supplied amount matches its current price.
The course title is taken from the Course response. For a student JWT,
`studentId` must match the JWT `sub`.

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

Payment validates course publication status and current price synchronously
through the Course service's Eureka registration (`skillora-course-service`).
After a successful provider settlement and database commit, Payment publishes
`PaymentSucceeded` asynchronously to RabbitMQ:

| Consumer | Exchange | Routing key | Result |
|---|---|---|---|
| Course | `skillora.events` | `payment.succeeded` | Records the processed event |
| Classe | `payment.exchange` | `payment.succeeded` | Activates the linked `PENDING_PAYMENT` enrollment |

Both consumers deduplicate events by `eventId`. Set `RABBITMQ_HOST`,
`RABBITMQ_PORT`, `RABBITMQ_USERNAME`, and `RABBITMQ_PASSWORD` for Payment if
RabbitMQ is not using local defaults. Classe's Rabbit listeners start by
default; set `RABBITMQ_LISTENER_AUTO_STARTUP=false` to disable them locally.
Messages are emitted only after the payment/invoice database transaction
commits. A broker publish failure is logged and requires operational retry or
reconciliation.

This uses the repository's existing Feign/Eureka and RabbitMQ conventions; the
shared JWT remains the current API authentication mechanism. Keycloak can be
introduced later as a separate authentication migration.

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
