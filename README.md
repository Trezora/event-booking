# Event Booking Platform

![Backend CI](https://github.com/Trezora/event-booking/actions/workflows/backend-ci.yml/badge.svg)
![Frontend CI](https://github.com/Trezora/event-booking/actions/workflows/frontend-ci.yml/badge.svg)

A full-stack event booking platform. Organizers publish events, attendees discover them and book tickets.
This repository is a portfolio project built with production practices in mind: a modular monolith,
versioned database migrations, stateless JWT authentication with refresh-token rotation, CQRS-style
use cases, integration tests against a real database, and CI on every pull request.

> **Status:** Phase 1 is complete, backend and frontend. The **Identity** module (registration, login,
> JWT auth, refresh tokens, roles, admin user management) is done, tested and running in CI, with a
> Next.js frontend for login, registration, profile and admin user management.
> Next: the Catalog module (events and ticket types).

---

## Table of contents

1. [Tech stack](#tech-stack)
2. [Architecture](#architecture)
3. [Frontend](#frontend)
4. [Project structure](#project-structure)
5. [Getting started](#getting-started)
6. [Authentication design](#authentication-design)
7. [Admin user management](#admin-user-management)
8. [Error handling](#error-handling)
9. [Database](#database)
10. [API reference](#api-reference)
11. [Testing](#testing)
12. [CI and branch protection](#ci-and-branch-protection)
13. [Design decisions](#design-decisions)
14. [Roadmap](#roadmap)

---

## Tech stack

| Area | Choice | Why |
|---|---|---|
| Language | **Java 25** (LTS) | Latest long-term-support release: records, pattern matching, virtual threads. |
| Framework | **Spring Boot 4.2** (Spring Framework 7) | Current generation of Spring with first-class support for everything below. |
| Architecture | **Spring Modulith** | Enforces module boundaries inside one deployable app (see [Architecture](#architecture)). |
| Database | **PostgreSQL 18** | Reliable relational store with strong constraints, `timestamptz`, UUIDs and functional indexes. |
| Migrations | **Flyway** | Schema changes are versioned SQL files, reviewed like code and applied the same way everywhere. |
| ORM | **Spring Data JPA / Hibernate** | Repositories, Specifications for dynamic filters; `ddl-auto: validate` so Hibernate never changes the schema. |
| Security | **Spring Security + OAuth2 Resource Server** | Standard JWT validation pipeline; easy to switch to an external identity provider later. |
| API docs | **springdoc-openapi** (Swagger UI) | Interactive, always up-to-date API documentation generated from the code. |
| Errors | **RFC 9457 Problem Details** | One consistent JSON error format for every endpoint. |
| Testing | **JUnit 5, MockMvc, Testcontainers** | Integration tests run against a real PostgreSQL in Docker, not an in-memory fake. |
| CI | **GitHub Actions** | Every pull request is built and tested; `main` only accepts green PRs. |
| Cache / broker | **Redis 8**, **RabbitMQ 4** | Provisioned for upcoming features (ticket holds, async events). |
| Mail (dev) | **Mailpit** | Catches outgoing emails locally with a web UI. |
| Build | **Maven** (wrapper included) | |
| Local infra | **Docker Compose** + Spring Boot Docker Compose support | Starting the app starts the required containers automatically. |
| Boilerplate | **Lombok** (`@Getter`, `@RequiredArgsConstructor` only) | Less noise without hiding domain logic. |

---

## Architecture

### Modular monolith

The backend is **one deployable Spring Boot application** split into **business modules**
(top-level packages under `com.trezora.eventbooking`). Each module owns its data and logic, and
other modules can only use what it deliberately exposes.

```
com.trezora.eventbooking
├── identity     users, authentication, tokens, roles, admin    ✅ done
├── catalog      (next) events, venues, ticket types
├── bookings     (later) reservations, tickets
├── payments     (later) Stripe checkout & webhooks
└── shared       cross-cutting: security/JWT config, base exceptions, error handler, paging
```

The events module is called **catalog** on purpose: "events" would clash with the *domain events*
that modules will publish to each other (`EventPublished`, `BookingConfirmed`, ...).

**Why a modular monolith and not microservices?**
- One deployment, one database, simple local setup and debugging, with no distributed transactions.
- Clear boundaries are still enforced, so a module can be extracted into its own service later if
  it ever needs to scale independently.
- **Spring Modulith** checks the boundaries in a test (`ModularityTest`). If one module reaches into
  another module's internals, the build fails.

### Layers inside a module

```
identity/
├── api/              REST controllers (HTTP in/out only, no business logic)
├── application/
│   ├── commands/     use cases that change state     (XxxCommand + XxxCommandHandler)
│   ├── queries/      use cases that only read        (XxxQuery + XxxQueryHandler)
│   └── dtos/         HTTP request/response records
├── domain/           entities/ and enums/ (business rules live here)
├── persistence/      Spring Data repositories + Specifications
├── security/         token creation (identity-specific)
└── shared/           exceptions/ used by several layers of this module
```

Dependency direction: `api → application → domain ← persistence`.

### CQRS-style use cases (without a mediator)

Every use case is one small class with one `handle(...)` method:

```java
// controller: maps HTTP → command (adds IP, user agent, current user id from the JWT)
loginHandler.handle(new LoginUserCommand(request.email(), request.password(), ip, userAgent));
```

| | Commands | Queries |
|---|---|---|
| Purpose | change state | read only |
| Transaction | `@Transactional` | `@Transactional(readOnly = true)` (no dirty checking, no flush) |
| Returns | minimal data (tokens, `void` → `204`) | DTOs, never entities |
| Examples | `RegisterUser`, `LoginUser`, `RefreshToken`, `Logout`, `DisableUser`, `GrantRole` | `GetCurrentUser`, `GetUsers` (paged search), `GetUserById` |

- **Request DTO ≠ command.** The DTO is the HTTP shape and carries `@Valid` annotations. The command
  is the use-case input and also carries context from outside the body (IP, user agent, the acting
  admin's id). Handlers therefore know nothing about HTTP and can be called from tests, jobs or
  message listeners.
- **No mediator library.** Controllers call handlers directly. Spring already provides the
  "pipeline" (validation, transactions, security, logging) through annotations and AOP, and a direct
  call keeps "go to definition" working.
- Commands and queries that hold credentials override `toString()` so passwords and tokens never end
  up in logs.

### Rich domain model

- **Entities protect their own rules.** There are no public setters. State changes go through
  behaviour methods (`recordFailedLogin`, `disable`, `enable`, `unlock`, `grantRole`, `revokeRole`,
  `revoke`, `markReplacedBy`, ...). New objects are created only through static factory methods
  (`User.create`, `RefreshToken.issue`) that guarantee a valid initial state.
- **Entities never leave the application layer.** Controllers receive and return DTO records, so
  internal fields such as `passwordHash` can never leak into a response.
- **No explicit `save()` for updates.** Handlers load an entity inside a transaction, call a
  behaviour method, and Hibernate's dirty checking writes the change on commit.

### The `shared` module

`shared` is marked as an **open** module, so every other module may use it:
- `config/`: `SecurityConfig`, `JwtConfig`, `JwtProperties`, `PasswordConfig`, `ClockConfig`, `OpenApiConfig`
- `exception/`: base exceptions (`ConflictException`, `UnauthorizedException`, `NotFoundException`).
  Module-specific exceptions extend them, so the HTTP status mapping lives in one place.
- `web/`: `GlobalExceptionHandler` (Problem Details) and `PageResponse<T>` (stable paging contract).

---

## Frontend

**Stack:** Next.js 16 (App Router, React 19, TypeScript), Tailwind CSS 4, shadcn/ui (Base UI),
react-hook-form + zod, `openapi-typescript` + `openapi-fetch`, pnpm.

### Backend-for-Frontend (BFF): tokens never reach the browser

```
Browser ──httpOnly cookies──▶ Next.js server ──Authorization: Bearer──▶ Spring API
```

- Login and logout are **server actions**. The Next.js server calls Spring and stores the access and
  refresh tokens in **httpOnly, SameSite=Lax (Secure in production) cookies**. Browser JavaScript can't
  read them (`document.cookie` shows nothing), so an XSS bug cannot steal a token.
- Every API call is made by the Next.js server, which adds the `Authorization` header. The browser never
  talks to Spring directly, so there is no CORS configuration and the API address stays private
  (`API_BASE_URL` is a server-only variable).
- **Automatic refresh in `proxy.ts`:** the access cookie expires 30 s before the JWT. On the next
  request the proxy calls `/api/auth/refresh`, stores the rotated tokens and passes them to the page
  being rendered. Parallel requests share **one** refresh call (in-flight de-duplication per server
  instance); otherwise the second request would present an already-rotated token and the backend's
  reuse detection would revoke the whole session.

### Route protection

`proxy.ts` redirects anonymous users to `/login?next=…` (validated against open redirects), keeps
logged-in users out of `/login` and `/register`, and only lets users with the `ADMIN` role into
`/admin`. This is UX only: the proxy reads the role claim without verifying the signature, while Spring
verifies every API call.

When Spring rejects a session whose cookie is still present (`401` invalid token, `404` deleted user),
pages redirect to the `/auth/session-expired` route handler. It checks the session again, so a link from
another site can't log anyone out, then revokes the refresh token, clears the cookies and sends the user
to `/login`. Without it, the proxy (cookie present → "logged in") and the page (API says no) would
redirect to each other forever. A forged cookie ends up there too: every API call fails and the session
is cleared. Server errors (5xx) are shown as errors, never treated as a logout.

### Type-safe API client

`pnpm api:types` generates TypeScript types from the backend's OpenAPI document
(`/v3/api-docs`) into `src/lib/api/schema.d.ts` (committed). Every request and response is typed, so a
backend DTO change shows up as a compile error in the frontend. `import "server-only"` makes the build
fail if browser code ever imports the API client.

### Validation and errors

Forms validate with zod in the browser for instant feedback, the **same schema runs again in the
server action** (every exported server action is a public endpoint), and Spring validates a third time.
Spring's Problem Details `errors` map is shown under the matching form fields; other errors appear as
messages or toasts.

### Pages

| Route | Who | What |
|---|---|---|
| `/login`, `/register` | anonymous | sign in / create account (auto-login after register) |
| `/profile` | logged in | profile card with roles |
| `/admin/users` | ADMIN | search with filters and pagination (state kept in the URL) |
| `/admin/users/[id]` | ADMIN | details, disable/enable, unlock, grant/revoke roles |

### Run locally

Requires Node 26 (pinned in `.node-version`, picked up by fnm/nvm) and pnpm.

```bash
cd frontend
cp .env.example .env.local      # API_BASE_URL=http://localhost:8080
pnpm install
pnpm dev                        # http://localhost:3000 (Spring must run on 8080)
```

| Script | What |
|---|---|
| `pnpm lint` | ESLint |
| `pnpm typecheck` | `next typegen` (route types such as `PageProps`) then `tsc --noEmit` |
| `pnpm build` | production build |
| `pnpm api:types` | regenerate `schema.d.ts` from the running backend |

---

## Project structure

```
event-booking/
├── .github/workflows/
│   ├── backend-ci.yml        build + tests on every PR
│   └── frontend-ci.yml       lint + typecheck + build on every PR
├── backend/                  Spring Boot application
│   ├── compose.yaml          local infrastructure (Postgres, Redis, RabbitMQ, Mailpit)
│   ├── .env                  local secrets for compose (git-ignored)
│   ├── .keys/                local JWT key pair (git-ignored)
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/trezora/eventbooking/...
│       ├── main/resources/
│       │   ├── application.yaml        shared configuration
│       │   ├── application-dev.yaml    local dev only (SQL logging)
│       │   └── db/migration/           Flyway SQL migrations
│       └── test/
│           ├── java/...                ModularityTest, Testcontainers config, integration tests
│           └── resources/
│               ├── application-test.yaml
│               └── keys/               test-only JWT key pair (committed on purpose)
├── frontend/                 Next.js + TypeScript (BFF, see [Frontend](#frontend))
└── docs/                     architecture notes, Postman collection
```

---

## Getting started

### Prerequisites

- Java 25 (for example Temurin 25)
- Docker Desktop
- OpenSSL (preinstalled on macOS and most Linux distributions)
- For the frontend: Node 26 (see `.node-version`) and pnpm

### 1. Create the local `.env` (in `backend/`)

```properties
POSTGRES_DB=eventbooking
POSTGRES_USER=<your-db-user>
POSTGRES_PASSWORD=<your-db-password>
```

This file is git-ignored. Never commit real credentials.

### 2. Generate the JWT signing keys (once per machine)

```bash
cd backend
mkdir -p .keys
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out .keys/private.pem
openssl pkey -in .keys/private.pem -pubout -out .keys/public.pem
```

`.keys/` is git-ignored. Production uses different keys supplied by a secret manager (see
[Authentication design](#authentication-design)).

### 3. Run

```bash
cd backend
./mvnw spring-boot:run
```

Spring Boot's Docker Compose support starts the containers from `compose.yaml`, Flyway applies
the migrations, and the API listens on `http://localhost:8080`. The `dev` profile is active by
default and logs every SQL statement with its parameters.

In IntelliJ, set the run configuration's **working directory to `backend/`** so `compose.yaml`
and `.keys/` are found.

| Service | URL / port |
|---|---|
| Frontend | http://localhost:3000 (see [Frontend → Run locally](#run-locally)) |
| API | http://localhost:8080 |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| OpenAPI JSON | http://localhost:8080/v3/api-docs |
| Health check | http://localhost:8080/actuator/health |
| PostgreSQL | localhost:5432 |
| RabbitMQ UI | http://localhost:15672 |
| Mailpit UI | http://localhost:8025 |

### 4. Create the first admin

New users always get the `ATTENDEE` role. Register through the API, then promote yourself once in SQL:

```bash
docker compose exec postgres psql -U <your-db-user> -d eventbooking
```
```sql
insert into user_roles (user_id, role)
select id, 'ADMIN' from users where email = 'you@example.com';
```

Log in again afterwards, because roles are written into the access token at login.
After that, admins manage roles through the API.

### 5. Run the tests

```bash
cd backend
./mvnw verify
```

Docker must be running: the integration tests start their own PostgreSQL container.

---

## Authentication design

### Overview

The API is **stateless**: there are no server-side sessions and no cookies. Clients authenticate
with two tokens:

| | Access token | Refresh token |
|---|---|---|
| Format | **JWT**, signed with **RS256** | Random 256-bit string (base64url) |
| Lifetime | 15 minutes | 7 days (sliding) |
| Sent | On every request: `Authorization: Bearer <token>` | Only to `/api/auth/refresh` and `/api/auth/logout` |
| Stored on the server | **No**, it is verified by signature only | **Yes**, but only its **SHA-256 hash** |
| Can be revoked | No (it expires quickly instead) | Yes |

**Why two tokens?** The short-lived access token keeps every request fast (no database lookup)
and limits the damage if it leaks. The long-lived refresh token keeps users logged in and can be
revoked at any time, because it lives in the database.

### Why RS256 (a key pair) instead of a shared secret

- The **private key** signs tokens, and only the identity module uses it.
- The **public key** verifies tokens, and it is safe to share.
- Any future service, or an external identity provider such as Keycloak, can verify tokens with
  the public key alone, without being able to create them.
- Key paths are configuration (`app.jwt.*`). Dev uses `.keys/`, tests use committed test-only keys
  from the classpath (`application-test.yaml`), and production will mount keys from a secret manager,
  all without code changes. Each key has an id (`kid`), which allows key rotation later.

### Access token claims

| Claim | Meaning |
|---|---|
| `sub` | user id (UUID) |
| `iss` | issuer, validated on every request |
| `iat` / `exp` | issued at / expires at |
| `jti` | unique token id |
| `email` | user email |
| `roles` | e.g. `["ATTENDEE"]`, mapped to Spring authorities `ROLE_ATTENDEE` |

Tokens contain no secrets. A JWT payload is readable by anyone; the signature only prevents
**tampering**.

### Flows

**Register** (`POST /api/auth/register`)
1. Validate the input, then normalize the email (trim + lowercase).
2. Reject duplicates with `409`. A unique index on `lower(email)` also handles the race when two
   requests arrive at once.
3. Hash the password with **bcrypt** (through `DelegatingPasswordEncoder`, stored as `{bcrypt}...`
   so the algorithm can be upgraded later).
4. Create the user with role `ATTENDEE`. No tokens are issued; the user logs in next.

**Login** (`POST /api/auth/login`)
1. Look up the user by email and check that the account can log in (active and not locked).
2. Verify the password. On failure, increment `failed_login_count`. After 3 failures the account
   is **locked for 15 minutes**. The counter is persisted even though the request fails
   (`@Transactional(noRollbackFor = ...)`).
3. Every failure returns the **same generic `401`** ("Invalid email or password"), so attackers
   cannot discover which emails are registered.
4. On success: reset the counter, issue a signed access token and a new refresh token that starts a
   **new token family**, and store its hash with user agent and IP for session tracking.

**Authenticated requests**
Spring Security's resource-server filter verifies the signature (public key), expiry, issuer and
subject before any controller runs. Missing or invalid token → `401`. Wrong role → `403`.

**Refresh with rotation** (`POST /api/auth/refresh`)
1. Hash the incoming token and load it with a **pessimistic lock** (`SELECT ... FOR UPDATE`), so
   two parallel refreshes cannot both succeed.
2. Reject it if it is expired, or if the user has been **disabled** by an admin.
3. Otherwise issue a new refresh token in the **same family**, mark the old one as replaced, and
   return a new access token built from **fresh user data** (so role changes apply on the next refresh).
4. Each refresh token therefore works **exactly once**.

The temporary login lock deliberately does **not** block refresh. The lock protects against
password guessing; a refresh token proves the user already authenticated. Otherwise anyone who
knows an email could log that user out of every device with three wrong passwords.

**Reuse detection (stolen token protection)**
A legitimate client always holds the newest token. If an **already revoked** token is presented,
someone must have copied it. The server then revokes the **entire family**, which logs out both
the attacker and the victim; the real user simply logs in again with their password.

```
login → R1 ─refresh→ R2 ─refresh→ R3
                ↑
      attacker replays R1 (already revoked)
      → whole family (R1, R2, R3) revoked → 401
```

**Logout** (`POST /api/auth/logout`)
Revokes the given refresh token and always returns `204` (idempotent, reveals nothing). The
access token expires on its own within 15 minutes, which is the accepted JWT trade-off.

### Password and token hashing: why two different algorithms

- **Passwords → bcrypt (slow, salted).** Human-chosen passwords are weak, so hashing must be
  expensive to resist brute force.
- **Refresh tokens → SHA-256 (fast, deterministic).** They are 256 random bits, so brute force is
  impossible anyway, and a deterministic hash is needed to look them up.

---

## Admin user management

All endpoints under `/api/users` require the `ADMIN` role (class-level `@PreAuthorize`).

| Action | What it does |
|---|---|
| **Search** | Paged list with optional filters (`email` contains, `status`, `role`), sorting, page size capped at 100. |
| **Details** | Admin view of one user: status, roles, failed attempts, lock time, last login. |
| **Disable** | Admin decision (fraud, abuse). Sets `DISABLED` **and revokes every refresh token**, so all sessions end. Login and refresh are rejected. |
| **Enable** | Restores `ACTIVE` and clears any login lock. Old sessions do **not** come back; the user logs in again. |
| **Unlock** | Clears the automatic lock after failed logins (support case "I locked myself out"). Never changes the status, so it cannot undo a disable. |
| **Grant / revoke role** | One role per request (`ORGANIZER`, `ADMIN`, ...). Idempotent and easy to audit. |

**Disabled vs locked**

| | Disabled | Locked |
|---|---|---|
| Caused by | an admin | the system, after 3 wrong passwords |
| Ends | only when an admin enables | automatically after 15 minutes (or admin unlock) |
| Existing sessions | revoked | keep working |

**Guardrails**
- An admin cannot disable themselves or change their own roles (`409`). This also guarantees the
  last admin can never be removed: whoever revokes `ADMIN` from someone is still an admin.
- A user must always keep at least one role (`409`), enforced inside the `User` entity.
- Concurrent edits are caught by optimistic locking (`@Version`) and returned as `409` instead of
  silently overwriting each other.
- No "change password" or "log in as user" for admins. Accounts are disabled, never hard-deleted,
  because bookings and payments will reference them.

**Known trade-off:** after a disable or role change, the user's *current* access token keeps its
old claims until it expires (at most 15 minutes). Refresh is blocked immediately. Instant kick-out
would need a token denylist (for example in Redis), which is planned only if needed.

---

## Error handling

Every error uses **RFC 9457 Problem Details** (`application/problem+json`), produced by one
`GlobalExceptionHandler` (extends `ResponseEntityExceptionHandler`):

```json
{
  "type": "about:blank",
  "title": "Bad Request",
  "status": 400,
  "detail": "Validation failed",
  "instance": "/api/auth/register",
  "errors": {
    "email": "must be a well-formed email address",
    "password": "size must be between 8 and 72"
  }
}
```

| Exception type | Status |
|---|---|
| Bean validation failure | `400` with an `errors` map per field |
| Malformed JSON, bad UUID or unknown enum in the URL | `400` |
| `UnauthorizedException` subclasses (bad credentials, invalid refresh token) | `401` |
| `AccessDeniedException` (missing role) | `403` |
| `NotFoundException` subclasses | `404` |
| `ConflictException` subclasses (email taken, self-modification, last role) | `409` |
| Optimistic locking failure | `409` |
| Anything unexpected | `500`, logged on the server, generic message to the client |

Domain exceptions extend a small set of base classes in `shared/exception`, so modules never
depend on HTTP and the status mapping lives in exactly one place.

---

## Database

The schema is managed **only by Flyway**. Hibernate runs with `ddl-auto: validate`, so the
application refuses to start if entities and schema disagree.

| Migration | Purpose |
|---|---|
| `V1__create_event_publication.sql` | Spring Modulith event publication registry (reliable domain events) |
| `V2__create_users.sql` | `users` and `user_roles` |
| `V3__create_refresh_tokens.sql` | `refresh_tokens` with rotation and family tracking |

**`users`** stores the account data: UUID primary key, email (case-insensitive unique index),
nullable `password_hash` (ready for social login), `auth_provider`, `status`, `email_verified_at`,
`last_login_at`, `failed_login_count`, `locked_until`, `version` (optimistic locking), and
timestamps. Named `CHECK` constraints keep the data valid even if application code has a bug.

**`user_roles`** holds roles (`ATTENDEE`, `ORGANIZER`, `ADMIN`) with primary key
`(user_id, role)`, so duplicates are impossible.

**`refresh_tokens`** columns: `token_hash` (unique), `family_id`, `expires_at`, `revoked_at`,
`replaced_by_id` (self-reference forming the rotation chain), `user_agent`, `ip_address`.

Conventions:
- UUID primary keys, generated in the domain factory methods.
- `timestamptz` everywhere, mapped to `java.time.Instant` (always UTC).
- Enums are stored as text (`@Enumerated(STRING)`), never as ordinals.
- `default_batch_fetch_size: 50` loads lazy collections (such as roles) for a whole page in one
  query, avoiding N+1 selects without breaking SQL pagination.
- Search filters are built with JPA **Specifications**. The role filter uses `member of`
  (an `EXISTS` subquery) instead of a join, so rows are never duplicated and paging stays correct.
  `LIKE` wildcards in the email filter are escaped.

---

## API reference

Full interactive documentation: **Swagger UI** at `/swagger-ui.html` (use the *Authorize* button
with a Bearer token).

### Auth (public)

| Method | Path | Description | Success | Errors |
|---|---|---|---|---|
| POST | `/api/auth/register` | Create an account | `201` + user | `400`, `409` |
| POST | `/api/auth/login` | Get access + refresh token | `200` + tokens | `400`, `401` |
| POST | `/api/auth/refresh` | Rotate refresh token, get a new access token | `200` + tokens | `401` |
| POST | `/api/auth/logout` | Revoke a refresh token | `204` | `400` |

Refresh and logout are public because the refresh token in the body is the credential; they work
even after the access token has expired.

### Current user (Bearer)

| Method | Path | Description | Success | Errors |
|---|---|---|---|---|
| GET | `/api/user` | Current user's profile | `200` | `401` |

### Admin (Bearer, `ADMIN`)

| Method | Path | Description | Success | Errors |
|---|---|---|---|---|
| GET | `/api/users?email=&status=&role=&page=&size=&sort=` | Paged user search | `200` + page | `400`, `401`, `403` |
| GET | `/api/users/{id}` | User details (admin view) | `200` | `400`, `404` |
| POST | `/api/users/{id}/disable` | Disable + revoke all sessions | `204` | `404`, `409` (self) |
| POST | `/api/users/{id}/enable` | Re-activate | `204` | `404` |
| POST | `/api/users/{id}/unlock` | Clear login lock | `204` | `404` |
| POST | `/api/users/{id}/roles/{role}` | Grant role | `204` | `400`, `404`, `409` (self) |
| DELETE | `/api/users/{id}/roles/{role}` | Revoke role | `204` | `400`, `404`, `409` (self / last role) |

### Other

| Method | Path | Description |
|---|---|---|
| GET | `/actuator/health` | Health check (public) |

**Login response**
```json
{
  "accessToken": "eyJhbGciOiJSUzI1NiIs...",
  "refreshToken": "x7Fq...9kP",
  "tokenType": "Bearer",
  "expiresIn": 900
}
```

**Paged response** (`PageResponse<T>`, our own stable contract instead of serializing Spring's `Page`)
```json
{
  "content": [ { "id": "…", "email": "anna@example.com", "roles": ["ATTENDEE"] } ],
  "page": 0,
  "size": 20,
  "totalElements": 42,
  "totalPages": 3
}
```

---

## Testing

### Automated tests

```bash
cd backend
./mvnw verify
```

- **`ModularityTest`** verifies Spring Modulith module boundaries.
- **`AuthFlowIntegrationTest`** boots the whole application with **MockMvc** against a real
  **PostgreSQL 18 container** (Testcontainers + `@ServiceConnection`), so Flyway migrations,
  constraints, locking and SQL behave exactly like production.

Covered scenarios:
- Register: `201` with a bcrypt hash in the DB, duplicate `409`, invalid input `400` with field errors.
- Login: wrong password `401`, lockout after 3 failures.
- Protected endpoints: `200` with a token, `401` without; admin endpoint `403` for attendees.
- Refresh: rotation, reuse of an old token revokes the whole family, sessions survive a login lock.
- Logout: refresh afterwards gives `401`.
- Admin: paged search and filters, details and `404`, disable blocks login and refresh,
  enable, unlock before the lock expires, grant/revoke roles, all guardrails (`409`).

Test isolation: every test registers users with a unique random email, so tests never depend on
each other or on execution order. The `test` profile (`application-test.yaml`) points JWT signing to
**test-only keys** committed under `src/test/resources/keys/`. They protect nothing and allow CI to
run without any secrets.

### Manual testing with Postman

1. Create an environment with `baseURL = http://localhost:8080` and the variables `adminToken`,
   `userToken`, `refreshToken`, `userId`.
2. Set Register / Login / Refresh / Logout to **No Auth**; set other requests to
   **Bearer Token** with `{{adminToken}}` or `{{userToken}}`.
3. Use path variables for ids (`{{baseURL}}/api/users/:id/disable`) and the Params tab for filters.
4. Save tokens automatically with a post-response script on Login / Refresh:
   ```javascript
   if (pm.response.code === 200) {
       const body = pm.response.json();
       pm.environment.set("accessToken", body.accessToken);
       pm.environment.set("refreshToken", body.refreshToken);
   }
   ```

---

## CI and branch protection

`.github/workflows/backend-ci.yml` runs on every pull request and on pushes to `main` that touch
the backend:

1. Check out the code and set up **Temurin Java 25** with a Maven dependency cache.
2. Run `./mvnw -B -ntp verify` in `backend/`. Testcontainers uses the runner's Docker, so the
   integration tests run against a real PostgreSQL in CI too.
3. On failure, upload the Surefire test reports as a build artifact.

`.github/workflows/frontend-ci.yml` runs on every pull request and on pushes to `main` that touch
the frontend (or `.node-version`):

1. Set up pnpm (version from `packageManager` in `package.json`) and the Node version from
   `.node-version`, with a pnpm store cache.
2. `pnpm install --frozen-lockfile`: fails if `package.json` and `pnpm-lock.yaml` disagree.
3. `pnpm lint`, `pnpm typecheck`, `pnpm build` as separate steps, so a failure says what kind of
   problem it is. No backend is needed: `schema.d.ts` is committed.

Both workflows use least-privilege permissions (`contents: read`) and cancel outdated runs for
the same branch. Neither filters `pull_request` by path, so both checks always report and can be
required without blocking PRs that only touch the other side.

`main` is protected by a ruleset: changes only arrive through pull requests, the `test` (backend) and
`frontend` checks must pass, force pushes and deletion are blocked. Every feature lives on its own branch
(`feat/`, `fix/`, `test/`, `ci/`, `refactor/`, `chore/`) with Conventional Commit messages.

---

## Design decisions

| Decision | Alternatives considered | Reasoning |
|---|---|---|
| Modular monolith (Spring Modulith) | Microservices, plain monolith | Simple to run and debug, with enforced boundaries that keep the option to split later. |
| Flyway SQL migrations | Hibernate auto-DDL, Liquibase | Explicit, reviewable SQL; production-safe; `validate` catches drift. |
| Own JWT issuing (RS256) + refresh tokens in DB | Server sessions, Keycloak now | Demonstrates the full token lifecycle. The resource-server setup makes migrating to Keycloak a configuration change. |
| Refresh-token rotation + family reuse detection | Long-lived static refresh tokens | Limits the damage of token theft; follows OAuth 2.0 security best practice. |
| Generic login errors + temporary lockout | Detailed errors, no lockout | Prevents account enumeration and slows brute-force attacks. |
| Login lock does not end existing sessions | Lock blocks refresh too | Prevents a denial-of-service where anyone can log a user out everywhere. |
| CQRS-style handlers, no mediator | Service classes, MediatR-style bus | One class per use case; read/write transactions separated; Spring already provides the pipeline. |
| Separate command records and request DTOs | Passing DTOs into handlers | Handlers are HTTP-agnostic and receive context (IP, acting user) explicitly. |
| Action endpoints (`/disable`, `/roles/{role}`) | `PATCH` with a status or role list | Side effects are explicit, requests are idempotent, and concurrent admins don't overwrite each other. |
| Soft disable, no user deletion | Hard delete | Keeps history and references from future bookings and payments intact. |
| Problem Details for all errors | Custom error JSON per endpoint | One standard format that clients and tools already understand. |
| Own `PageResponse<T>` | Serializing Spring's `Page` | Stable API contract independent of framework internals. |
| Testcontainers PostgreSQL | H2 in-memory | Tests run on the same database engine, migrations and constraints as production. |
| Static factory methods, no setters | Public constructors + setters (anemic model) | Objects are always valid; business rules live in one place. |
| DTO records at the API boundary | Returning entities | No accidental data leaks; the API shape is independent of the database. |
| Injected `Clock` | `Instant.now()` everywhere | Time-dependent logic (lockout, expiry) becomes testable. |
| UUID ids created in the domain | Database sequences | Ids are known before saving and are not guessable. |

---

## Roadmap

**Phase 1: Identity**
- [x] Project setup, Docker Compose infrastructure, Flyway, Spring Modulith
- [x] Register, login, JWT, refresh rotation with reuse detection, logout, roles
- [x] Problem Details error responses + OpenAPI / Swagger UI
- [x] Integration tests with Testcontainers
- [x] CI with GitHub Actions + protected `main`
- [x] CQRS-style command/query handlers
- [x] Admin user management (search, details, disable/enable, unlock, roles)
- [x] Frontend: Next.js login, register, profile and admin user screens (BFF auth)

**Next phases**
- [ ] Catalog module: events, ticket types, organizer workflow, public search
- [ ] Bookings module (ticket holds with Redis, safe stock decrement)
- [ ] Payments (Stripe Checkout, webhook confirmation)
- [ ] Email notifications (RabbitMQ + Mailpit/SMTP)
- [ ] Google login, then migration to a dedicated identity provider (Keycloak)
- [ ] Secrets from HashiCorp Vault, admin bootstrap from environment, deployment
