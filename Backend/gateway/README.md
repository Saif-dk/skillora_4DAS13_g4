# API Gateway — Skillora

The Spring Cloud Gateway is the HTTP entry point for the Skillora microservices.
It listens on port `8089`, discovers services through Eureka on port `8761`,
and serves a centralized Swagger UI.

## Endpoints

| Purpose | URL |
|---|---|
| Gateway Swagger UI | `http://localhost:8089/swagger-ui.html` |
| Gateway health | `http://localhost:8089/actuator/health` |
| Gateway routes | `http://localhost:8089/actuator/gateway/routes` |
| Eureka dashboard | `http://localhost:8761` |

Select a service in Swagger UI to view its OpenAPI document and try its API
through the gateway. The server selector displays `http://localhost:8089`, so
requests go through the gateway instead of calling a service port directly:

| Swagger entry | OpenAPI document |
|---|---|
| Complaint Service | `/docs/complaint/v3/api-docs` |
| User Service | `/docs/user/v3/api-docs` |
| Examen | `/api/examens/v3/api-docs` |
| Payment | `/api/payments/v3/api-docs` |
| Course | `/api/course/v3/api-docs` |
| Classe | `/api/classe/v3/api-docs` |
| Forum | `/docs/forum/v3/api-docs` |

Business API requests are routed to their Eureka service IDs. Course endpoints
use `/api/v1/courses/**` and `/api/v1/resources/**`; classe endpoints use
`/api/v1/classes/**`, `/api/v1/enrollments/**`, and `/api/v1/sessions/**`.
Examen endpoints use `/api/examens/**` and `/api/questions/**`; payment
endpoints use `/api/payments/**`, `/api/invoices/**`, and
`/api/dev/payments/**`. Forum endpoints use `/api/v1/forum/**` and
`/api/v1/admin/forum/**`. Complaint and user routes are also configured in
`src/main/resources/application.properties`.

## Starting locally

Start the required databases and RabbitMQ, then start Eureka, the services, and
the gateway. Each service's health endpoint is available directly on its
service port at `/actuator/health`.

For example, from this directory:

```powershell
.\mvnw.cmd spring-boot:run
```

The gateway can start without the service instances, but `lb://` API and
Swagger routes will only resolve when the corresponding services are registered
with Eureka.
