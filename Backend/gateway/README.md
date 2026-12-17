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
through the gateway. The documents use a relative server URL, so requests stay
on the same gateway origin instead of calling a service port directly:

| Swagger entry | OpenAPI document |
|---|---|
| Complaint Service | `/docs/complaint/v3/api-docs` |
| User Service | `/docs/user/v3/api-docs` |
| Examen | `/api/examens/v3/api-docs` |
| Payment | `/api/payments/v3/api-docs` |
| Course | `/api/course/v3/api-docs` |
| Classe | `/api/classe/v3/api-docs` |
| Forum | `/docs/forum/v3/api-docs` |

Business API requests are routed to their Eureka service IDs:
- **Course** : `/api/v1/courses/**`, `/api/v1/lessons/**`, `/api/v1/resources/**`, `/api/v1/admin/courses/**`
- **Classe** : `/api/v1/classes/**`, `/api/v1/enrollments/**`, `/api/v1/sessions/**`, `/api/v1/admin/classes/**`
- **Examen** : `/api/examens/**`, `/api/questions/**`, `/api/v1/admin/examens/**`
- **Payment** : `/api/payments/**`, `/api/invoices/**`, `/api/dev/payments/**`, `/api/v1/admin/payments/**`
- **Forum** : `/api/v1/forum/**`, `/api/v1/admin/forum/**` (`/docs/forum/**` rewritten with `RewritePath`)
- **Complaint & User** : `/api/v1/complaints/**`, `/api/v1/admin/complaints/**`, `/api/v1/admin/integration/**`, `/api/v1/auth/**`, `/api/v1/users/**`, `/api/v1/admin/users/**`

Internal inter-service routes (`/api/v1/internal/**`) are never exposed and are explicitly blocked with HTTP `404` by `InternalEndpointBlockingFilter`.

## Communication inter-services

Pour l'architecture globale (OpenFeign, RabbitMQ `skillora.events`, scénarios Swagger et dépannage), voir [Backend/README-COMMUNICATION.md](../README-COMMUNICATION.md).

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
