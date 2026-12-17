# Forum Service

The Forum service stores posts, comments, and categories in MongoDB, registers
with Eureka as `FORUM-SERVICE`, and validates JWTs issued by user-service.

| Purpose | URL |
|---|---|
| Forum API through Gateway | `http://localhost:8089/api/v1/forum/**` |
| Admin API through Gateway | `http://localhost:8089/api/v1/admin/forum/**` |
| Centralized Swagger UI | `http://localhost:8089/swagger-ui.html` |
| Forum OpenAPI document through Gateway | `http://localhost:8089/docs/forum/v3/api-docs` |
| Service health | `http://localhost:8088/actuator/health` |

Forum endpoints require a Bearer JWT. Admin endpoints require the `ADMIN` role.
Configure Swagger's **Authorize** button with a token from user-service before
trying API operations.

## Local configuration

Start MongoDB and Eureka before the service. Run it from this directory:

```powershell
.\mvnw.cmd spring-boot:run
```

| Environment variable | Default | Description |
|---|---|---|
| `SERVER_PORT` | `8088` | HTTP port |
| `MONGODB_URI` | `mongodb://localhost:27017/elearning_forum` | MongoDB connection URI |
| `EUREKA_URL` | `http://localhost:8761/eureka` | Eureka endpoint |
| `APP_JWT_SECRET` | Local development secret | Must match user-service; set a strong secret outside local development |

## Communication inter-services

- **Synchrone (OpenFeign)** : enrichit `GET /api/v1/forum/posts/{id}` via `USER-SERVICE` (`GET /api/v1/users/{id}/public`, `author` + `authorAvailable`), avec mode dégradé `200` (`author = null`, `authorAvailable = false`) si `user-service` est injoignable.
- **Asynchrone (RabbitMQ `skillora.events`)** : publie `forum.post.created` et `forum.post.moderated` (`pin` / `lock`) ; consomme `user.#` sur `forum-service.events` pour maintenir `blocked_users` et masquer (`hidden = true`) ou réafficher les posts lors de `user.deactivated` / `user.deleted` / `user.activated`. Journal `ADMIN` : `GET /api/v1/admin/forum/events`.
- Voir le guide global : [Backend/README-COMMUNICATION.md](../README-COMMUNICATION.md).
