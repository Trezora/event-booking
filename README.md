# Event Booking Platform

A full-stack event booking platform. Organizers publish events, attendees discover them and book tickets.
This repository is a portfolio project built with production practices in mind: a modular monolith,
versioned database migrations, stateless JWT authentication with refresh-token rotation, and a
fully containerized local environment.

> **Status:** Phase 1 in progress. The **Identity** module (registration, login, JWT auth, refresh
> tokens, roles) is complete. Events, bookings and payments come next.

---

## Table of contents

1. [Tech stack](#tech-stack)
2. [Architecture](#architecture)
3. [Project structure](#project-structure)
4. [Getting started](#getting-started)
5. [Authentication design](#authentication-design)
6. [Database](#database)
7. [API reference](#api-reference)
8. [Testing the API](#testing-the-api)
9. [Design decisions](#design-decisions)
10. [Roadmap](#roadmap)

---

## Tech stack

| Area | Choice | Why |
|---|---|---|
| Language | **Java 25** (LTS) | Latest long-term-support release: records, pattern matching, virtual threads. |
| Framework | **Spring Boot 4.2** (Spring Framework 7) | Current generation of Spring with first-class support for everything below. |
| Architecture | **Spring Modulith** | Enforces module boundaries inside one deployable app (see [Architecture](#architecture)). |
| Database | **PostgreSQL 18** | Reliable relational store with strong constraints, `timestamptz`, UUIDs and partial/functional indexes. |
| Migrations | **Flyway** | Schema changes are versioned SQL files, reviewed like code and applied the same way in every environment. |
| ORM | **Spring Data JPA / Hibernate** | Repositories with derived queries; `ddl-auto: validate` so Hibernate never changes the schema. |
| Security | **Spring Security + OAuth2 Resource Server** | Standard JWT validation pipeline; easy to switch to an external identity provider later. |
| Cache / broker | **Redis 8**, **RabbitMQ 4** | Provisioned for upcoming features (ticket holds, async events). |
| Mail (dev) | **Mailpit** | Catches outgoing emails locally with a web UI. |
| Build | **Maven** (wrapper included) | |
| Local infra | **Docker Compose** + Spring Boot Docker Compose support | `./mvnw spring-boot:run` starts the required containers automatically. |
| Boilerplate | **Lombok** (`@Getter`, `@RequiredArgsConstructor` only) | Less noise without hiding domain logic. |

---

## Architecture

### Modular monolith

The backend is **one deployable Spring Boot application** split into **business modules**
(top-level packages under `com.trezora.eventbooking`). Each module owns its data and logic, and
other modules can only use what it deliberately exposes.

```
com.trezora.eventbooking
├── identity     users, authentication, tokens, roles      ✅ done
├── events       (next) event catalog, venues, ticket types
├── bookings     (next) reservations, tickets
├── payments     (later) Stripe checkout & webhooks
└── shared       cross-cutting: security config, base exceptions, clock
```

**Why a modular monolith and not microservices?**
- One deployment, one database, simple local setup and debugging, with no distributed transactions.
- Clear boundaries are still enforced, so a module can be extracted into its own service later if
  it ever needs to scale independently.
- **Spring Modulith** checks the boundaries in a test (`ModularityTest`). If one module reaches into
  another module's internals, the build fails.

### Layers inside a module

Each module uses the same layered layout:

```
identity/
├── api/            REST controllers (HTTP in/out only, no business logic)
├── application/    use-case services (@Transactional) + dtos/
├── domain/         entities/ and enums/ (business rules live here)
├── persistence/    Spring Data repositories
├── security/       token creation (identity-specific)
└── shared/         exceptions/ used by several layers of this module
```

Dependency direction: `api → application → domain ← persistence`.

- **Controllers are thin.** They validate input (`@Valid`), call one service and return a DTO.
- **Services hold one use case each** (`RegistrationService`, `LoginService`, `RefreshTokenService`,
  `LogoutService`, `UserService`). That keeps classes small and makes a later CQRS split
  (commands vs queries) mechanical.
- **Entities protect their own rules.** There are no public setters. State changes go through
  behaviour methods (`recordFailedLogin`, `revoke`, `markReplacedBy`, ...). New objects are created
  only through static factory methods (`User.create`, `RefreshToken.issue`) that guarantee a valid
  initial state.
- **Entities never leave the application layer.** Controllers receive and return DTOs (Java
  `record`s), so internal fields such as `passwordHash` can never leak into a response.

### The `shared` module

`shared` is marked as an **open** module, so every other module may use it. It contains:
- `config/`: `SecurityConfig`, `JwtConfig`, `JwtProperties`, `PasswordConfig`, `ClockConfig`
- `exception/`: base exceptions (`ConflictException`, `UnauthorizedException`, `NotFoundException`).
  Module-specific exceptions extend them, so HTTP status mapping lives in one place.

---

## Project structure

```
event-booking/
├── backend/                 Spring Boot application
│   ├── compose.yaml         local infrastructure (Postgres, Redis, RabbitMQ, Mailpit)
│   ├── .env                 local secrets for compose (git-ignored)
│   ├── .keys/               local JWT key pair (git-ignored)
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/trezora/eventbooking/...
│       ├── main/resources/
│       │   ├── application.yaml
│       │   └── db/migration/   Flyway SQL migrations
│       └── test/java/...       ModularityTest, Testcontainers setup
├── frontend/                (planned) Next.js + TypeScript
└── docs/                    architecture notes, ADRs, Postman collection
```

---

## Getting started

### Prerequisites

- Java 25 (for example Temurin 25)
- Docker Desktop
- OpenSSL (preinstalled on macOS and most Linux distributions)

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

Spring Boot's Docker Compose support starts the containers from `compose.yaml`, then Flyway
applies the migrations, and the API listens on `http://localhost:8080`.

In IntelliJ, set the run configuration's **working directory to `backend/`** so `compose.yaml`
and `.keys/` are found.

| Service | URL / port |
|---|---|
| API | http://localhost:8080 |
| Health check | http://localhost:8080/actuator/health |
| PostgreSQL | localhost:5432 |
| RabbitMQ UI | http://localhost:15672 |
| Mailpit UI | http://localhost:8025 |

### 4. Verify module boundaries

```bash
./mvnw test -Dtest=ModularityTest
```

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
- Key paths are configuration (`app.jwt.*`), so production can mount keys from a secret manager
  without code changes. Each key has an id (`kid`), which allows key rotation later.

### Access token claims

| Claim | Meaning |
|---|---|
| `sub` | user id (UUID) |
| `iss` | issuer, validated on every request |
| `iat` / `exp` | issued at / expires at |
| `jti` | unique token id |
| `email` | user email |
| `roles` | e.g. `["ATTENDEE"]`, mapped to Spring authorities `ROLE_ATTENDEE` |

Tokens contain no secrets. A JWT payload is readable by anyone, and the signature only prevents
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
1. Look up the user by email and check that the account can log in (not disabled or locked).
2. Verify the password. On failure, increment `failed_login_count`. After 3 failures the account
   is **locked for 15 minutes**. The counter is persisted even though the request fails
   (`@Transactional(noRollbackFor = ...)`).
3. Every failure returns the **same generic `401`** ("Invalid email or password"), so attackers
   cannot discover which emails are registered.
4. On success: issue a signed access token and a new refresh token that starts a **new token
   family**, and store the hash with user agent and IP for session tracking.

**Authenticated requests**
Spring Security's resource-server filter verifies the signature (public key), expiry, issuer and
subject before any controller runs. Missing or invalid token → `401`. Wrong role → `403`.

**Refresh with rotation** (`POST /api/auth/refresh`)
1. Hash the incoming token and load it with a **pessimistic lock** (`SELECT ... FOR UPDATE`), so
   two parallel refreshes cannot both succeed.
2. If it is valid: issue a new refresh token in the **same family**, mark the old one as replaced
   and revoked, and return a new access token built from fresh user data (so role changes apply).
3. Each refresh token therefore works **exactly once**.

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

## Database

The schema is managed **only by Flyway**. Hibernate runs with `ddl-auto: validate`, so the
application refuses to start if entities and schema disagree.

| Migration | Purpose |
|---|---|
| `V1__create_event_publication.sql` | Spring Modulith event publication registry (reliable domain events) |
| `V2__create_users.sql` | `users` and `user_roles` |
| `V3__create_refresh_tokens.sql` | `refresh_tokens` with rotation and family tracking |

**`users`** stores the account data: UUID primary key, email (case-insensitive unique index),
nullable `password_hash` (ready for social login), `auth_provider`, `status`
(`ACTIVE` / `LOCKED` / `DISABLED`), `email_verified_at`, `last_login_at`, `failed_login_count`,
`locked_until`, `version` (optimistic locking), and timestamps. Named `CHECK` constraints keep the
data valid even if application code has a bug.

**`user_roles`** holds roles (`ATTENDEE`, `ORGANIZER`, `ADMIN`) with primary key
`(user_id, role)`, so duplicates are impossible.

**`refresh_tokens`** columns: `token_hash` (unique), `family_id`, `expires_at`, `revoked_at`,
`replaced_by_id` (self-reference forming the rotation chain), `user_agent`, `ip_address`.

Conventions:
- UUID primary keys, generated in the domain factory methods.
- `timestamptz` everywhere, mapped to `java.time.Instant` (always UTC).
- Enums are stored as text (`@Enumerated(STRING)`), never as ordinals.
- Optimistic locking (`@Version`) on `users` prevents lost updates from concurrent requests.

---

## API reference

| Method | Path | Auth | Description | Success | Errors |
|---|---|---|---|---|---|
| POST | `/api/auth/register` | public | Create an account | `201` + user | `400` invalid input, `409` email taken |
| POST | `/api/auth/login` | public | Get access + refresh token | `200` + tokens | `400`, `401` |
| POST | `/api/auth/refresh` | public* | Rotate refresh token, get a new access token | `200` + tokens | `401` |
| POST | `/api/auth/logout` | public* | Revoke a refresh token | `204` | `400` |
| GET | `/api/user` | Bearer | Current user's profile | `200` + user | `401` |
| GET | `/api/users` | Bearer, `ADMIN` | List all users | `200` + list | `401`, `403` |
| GET | `/actuator/health` | public | Health check | `200` | |

\* The refresh token in the request body is the credential, so these work even after the access
token has expired.

**Login response**
```json
{
  "accessToken": "eyJhbGciOiJSUzI1NiIs...",
  "refreshToken": "x7Fq...9kP",
  "tokenType": "Bearer",
  "expiresIn": 900
}
```

---

## Testing the API

### Postman

1. Create an environment with `baseUrl = http://localhost:8080`, `accessToken`, `refreshToken`.
2. Set the collection's authorization to **Bearer Token** `{{accessToken}}`.
3. Set **Register / Login / Refresh / Logout** to **No Auth**.
4. Add this post-response script to **Login** and **Refresh**, so tokens are stored automatically:
   ```javascript
   if (pm.response.code === 200) {
       const body = pm.response.json();
       pm.environment.set("accessToken", body.accessToken);
       pm.environment.set("refreshToken", body.refreshToken);
   }
   ```

### Scenarios verified

- Register: `201`, a duplicate gives `409`, invalid input gives `400`; the password is stored as a bcrypt hash.
- Login: `200`; a wrong password gives `401` and increments the counter; lockout after repeated
  failures; an unknown email gives the same `401`.
- Protected endpoint: `200` with a token, `401` without one or with a tampered token.
- Refresh: `200` and rotation; replaying an old token gives `401` and revokes the whole family.
- Logout: `204`, after which refresh with the same token gives `401`.
- Admin endpoint: `403` for an attendee, `200` for an admin.

Automated integration tests with Testcontainers are planned (see [Roadmap](#roadmap)).

---

## Design decisions

| Decision | Alternatives considered | Reasoning |
|---|---|---|
| Modular monolith (Spring Modulith) | Microservices, plain monolith | Simple to run and debug, but with enforced boundaries that keep the option to split later. |
| Flyway SQL migrations | Hibernate auto-DDL, Liquibase | Explicit, reviewable SQL; production-safe; `validate` catches drift. |
| Own JWT issuing (RS256) + refresh tokens in DB | Server sessions, Keycloak now | Demonstrates the full token lifecycle. The resource-server setup makes migrating to Keycloak a configuration change. |
| Refresh-token rotation + family reuse detection | Long-lived static refresh tokens | Limits the damage of token theft; follows OAuth 2.0 security best practice. |
| Generic login errors + temporary lockout | Detailed errors, no lockout | Prevents account enumeration and slows brute-force attacks. |
| Static factory methods, no setters | Public constructors + setters (anemic model) | Objects are always valid; business rules live in one place. |
| DTO records at the API boundary | Returning entities | No accidental data leaks; the API shape is independent of the database. |
| Injected `Clock` | `Instant.now()` everywhere | Time-dependent logic (lockout, expiry) becomes testable. |
| UUID ids created in the domain | Database sequences | Ids are known before saving and are not guessable. |

---

## Roadmap

- [x] Project setup, Docker Compose infrastructure, Flyway, Spring Modulith
- [x] Identity module: register, login, JWT, refresh rotation, logout, roles
- [ ] Consistent error responses (RFC 9457 Problem Details) + OpenAPI / Swagger UI
- [ ] Integration tests with Testcontainers
- [ ] CI with GitHub Actions
- [ ] Events module (catalog, search; CQRS-style read side)
- [ ] Bookings module (ticket holds with Redis, safe stock decrement)
- [ ] Payments (Stripe Checkout, webhook confirmation)
- [ ] Email notifications (RabbitMQ + Mailpit/SMTP)
- [ ] Next.js frontend
- [ ] Google login, then migration to a dedicated identity provider (Keycloak)
- [ ] Secrets from HashiCorp Vault
