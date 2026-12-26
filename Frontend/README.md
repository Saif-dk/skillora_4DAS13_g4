# Skillora Frontend

Angular standalone frontend for the Skillora e-learning microservices platform.

## Requirements

- Node.js 20.11+ (Node 22 recommended)
- npm 10+
- Skillora backend services running locally
- API Gateway available at `http://localhost:8089`
- Keycloak available at `http://localhost:8180`

## Run locally

```bash
npm install
npm start
```

Open `http://localhost:4200`.

Production build:

```bash
npm run build
```

## Backend connection

The frontend sends application requests through the API Gateway. The default URL is configured in:

`src/environments/environment.ts`

```ts
apiUrl: 'http://localhost:8089'
```

Do not point the browser directly at individual microservices.

## Keycloak setup required

The frontend uses the Keycloak Authorization Code flow with PKCE (S256). It expects a **public browser client** in the `skillora` realm:

- Client ID: `skillora-frontend` (change `environment.ts` if you choose another ID)
- Client authentication: OFF (public client)
- Standard flow: ON
- Direct access grants: OFF
- Valid redirect URI: `http://localhost:4200/*`
- Valid post logout redirect URI: `http://localhost:4200/*`
- Web origin: `http://localhost:4200`
- PKCE method: S256

The browser client must be allowed to complete the Keycloak login and registration flow. The existing `skillora-user-service` client secret is server-side only and must never be copied into this frontend.

## Authentication flow

1. User chooses Log in or Get started.
2. Browser redirects to Keycloak (`skillora` realm) using Authorization Code + PKCE.
3. Keycloak returns an access token to the Angular app.
4. Angular sends that Keycloak token only to `POST /api/v1/auth/exchange`.
5. User Service returns a Skillora application JWT and user profile.
6. Angular keeps the Skillora JWT in `sessionStorage` and sends it as `Authorization: Bearer ...` for protected API calls.
7. All subsequent requests go through the Gateway. Keycloak tokens are not sent to the other microservices.

The access token is held in browser memory by keycloak-js during the exchange. The application token is scoped to the current browser tab session.

## Implemented screens

- Public landing page
- Keycloak login / registration entry points and callback
- Role-aware workspace navigation (STUDENT / TEACHER / ADMIN)
- Overview dashboard
- Course catalogue and teacher course creation / publish toggle
- Classes and student self-enrollment
- Payment request listing
- Complaints, categories, ticket creation, replies and admin assignment
- Forum listing, post creation, likes and comments
- Exam listing and details notice
- Admin user directory
- Refund request review
- Profile editing and account deletion request

## Backend-dependent notes

- The class enrollment request intentionally sends no student ID. The class service derives the student ID from the Skillora JWT subject.
- Enrollment creation returns an initial pending-payment state. Payment approval and the asynchronous enrollment activation event remain backend responsibilities.
- Payment service currently exposes an approval workflow; this frontend does not pretend that a credit-card checkout provider is configured.
- The exam service currently exposes exams and questions but does not expose student attempt/submission endpoints. Student exam taking is therefore not represented as a working feature.
- Dashboard counters are intentionally not fabricated as business analytics. The overview shows account context and navigation into live service data.
- Course, class and payment DTOs are consumed defensively because the services use different response shapes. Confirm any changed DTOs against Swagger if the backend evolves.

## Project structure

```text
src/app/
  core/
    auth/              Keycloak + Skillora token exchange
    guards/            Authentication guard
    interceptors/      Skillora JWT interceptor
    models/            Shared interfaces
    services/          Gateway API client
  features/
    auth/               Callback
    landing/            Public landing page
    workspace/          Role-aware feature pages
  layouts/
    shell/              Sidebar and top navigation
  app.routes.ts
```

## Important

This archive contains frontend source code only. It does not include backend services, Keycloak configuration exports, database data, credentials, or `node_modules`. Configure the public Keycloak browser client before testing sign-in. Keep all service credentials on the backend.
