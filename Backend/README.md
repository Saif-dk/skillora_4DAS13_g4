# Backend

The backend uses Eureka for service discovery and the API Gateway on port `8089`
as the shared entry point. Start Eureka (`8761`) first, then the required
microservices, and finally the gateway.

| Module | Purpose | Port |
|---|---|---:|
| `eureka-server/` | Service registry | 8761 |
| `gateway/` | API routing and centralized Swagger UI | 8089 |
| `examen-service/` | Examen API | 8082 |
| `classe-service/` | Classes, enrollments, and sessions API | 8083 |
| `payment-service/` | Payments API | 8084 |
| `course-service/` | Courses and learning resources API | 8085 |
| `user-service/` | User and authentication API | 8086 |
| `complaint-service/` | Complaints API | 8087 |
| `forum-service/` | Forum posts, comments, and categories API | 8088 |

## Useful URLs

- Centralized Swagger UI: `http://localhost:8089/swagger-ui.html`
- Gateway health: `http://localhost:8089/actuator/health`
- Eureka dashboard: `http://localhost:8761`
- Each microservice health: `http://localhost:<service-port>/actuator/health`

Use the Swagger service selector to inspect and call each service through the
gateway. Services must be registered with Eureka before their gateway routes
can resolve. Service health endpoints are direct service URLs; they do not
replace health monitoring of the gateway itself.

For service responsibilities, current synchronous/asynchronous integrations,
and the remaining team work from the architecture presentation, see
[`SERVICE_COMMUNICATIONS_GUIDE.md`](./SERVICE_COMMUNICATIONS_GUIDE.md).
For Payment's request examples, exact inter-service contracts, event envelope,
configuration, and outstanding dependencies, see
[`PAYMENT_COMMUNICATIONS_README.md`](./PAYMENT_COMMUNICATIONS_README.md) and
[`payment-service/README.md`](./payment-service/README.md).
For the full presentation-to-code communications audit, build matrix, and
remaining P0/P1 work, see
[`COMMUNICATIONS_AUDIT_REPORT.md`](./COMMUNICATIONS_AUDIT_REPORT.md).

## Local dependencies

Start the databases and RabbitMQ required by the services you intend to run.
The service-specific READMEs describe their individual database and startup
requirements. Start Eureka before the services so they can register, then start
the gateway.
