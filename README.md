# TinyLink — URL Shortener

TinyLink is a URL-shortening application with a Java 17 / Spring Boot backend and a React + Vite frontend. It supports guest and authenticated URL creation, local authentication, Google/GitHub OAuth2 login, URL redirects, click analytics, Redis caching, Redis-backed rate limiting, and scheduled expiry cleanup.

## Contents

- [Features](#features)
- [Architecture](#architecture)
- [Database schema](#database-schema)
- [API reference](#api-reference)
- [Configuration](#configuration)
- [Run locally](#run-locally)
- [Run with Docker](#run-with-docker)
- [Deployment notes](#deployment-notes)
- [Redis and concurrency notes](#redis-and-concurrency-notes)

## Features

- Create short links as a guest or as a signed-in user.
- Optional custom aliases and optional expiry timestamps.
- Reuse an existing active, non-expired URL for the same authenticated user or guest browser.
- Local registration/login with JWT authentication.
- Google and GitHub OAuth2 login.
- Password-reset email flow.
- Redirect short codes to their original URLs.
- User-owned URL listing with pagination and prefix search.
- Owner-restricted statistics, analytics, and soft deletion.
- Click-event history and hourly/daily/referrer analytics.
- Redis cache for redirect lookups and Redis-backed per-IP creation limits.
- Scheduled soft deletion of expired URLs.

## Architecture

```mermaid
flowchart LR
    Browser[React + Vite frontend] -->|HTTP / JSON, JWT| API[Spring Boot REST API]
    Browser -->|OAuth2 authorization| OAuth[Google / GitHub]
    OAuth -->|OAuth2 callback| API
    API --> Security[Spring Security + JWT filter]
    Security --> Controllers[AuthController / UrlShortenerController]
    Controllers --> Services[Auth / URL / Password Reset / Rate Limit services]
    Services --> MySQL[(MySQL)]
    Services --> Redis[(Redis)]
    Scheduler[CleanupScheduler] --> URLService[URL Shortener Service]
    URLService --> MySQL
    URLService --> Redis
    API --> Mail[SMTP email provider]
```

**Backend layers**

- `controller`: HTTP endpoints and request/response handling.
- `service`: URL, authentication, OAuth user provisioning, password reset, and rate-limit logic.
- `repository`: Spring Data JPA database access.
- `entity`: persistent JPA entities.
- `dto`: API request and response objects.
- `security`: JWT handling, user details, and OAuth2 success handling.
- `config`: Spring Security, Redis configuration, and scheduled cleanup.

## Database schema

The application uses MySQL with Hibernate schema update enabled by the current `application.yaml` (`spring.jpa.hibernate.ddl-auto: update`). The main entities are:

```mermaid
erDiagram
    USERS ||--o{ URL_ENTITY : owns
    URL_ENTITY ||--o{ CLICK_EVENTS : receives
    URL_ENTITY {
        BIGINT id PK
        VARCHAR short_code
        VARCHAR original_url
        VARCHAR guest_id
        DATETIME created_at
        DATETIME expires_at
        INT click_count
        BOOLEAN active
        BIGINT user_id FK
    }
    USERS {
        BIGINT id PK
        VARCHAR name
        VARCHAR email UK
        VARCHAR password
        VARCHAR provider
        VARCHAR provider_id
        DATETIME created_at
    }
    CLICK_EVENTS {
        BIGINT id PK
        DATETIME timestamp
        VARCHAR ip_address
        VARCHAR user_agent
        VARCHAR referrer
        VARCHAR country
        VARCHAR city
        BIGINT url_id FK
    }
```

A URL can belong to a registered user (`user_id`) or be guest-owned (`guest_id`). A guest URL has no user association. Each click event references the corresponding URL through `url_id`. Password-reset tokens are stored in the `password_reset_token` entity/table; its exact physical table naming follows the JPA naming strategy.

> The diagram describes the fields and relationships declared by the current JPA entities. Actual SQL column types and naming are determined by the MySQL dialect and Hibernate naming strategy.

## API reference

Base URL for the backend: `http://localhost:8080`. JSON request bodies are used unless otherwise stated. Authenticated endpoints expect `Authorization: Bearer <JWT>`.

| Method | Endpoint | Access | Purpose |
|---|---|---|---|
| `POST` | `/api/auth/register` | Public | Register with name, email, password |
| `POST` | `/api/auth/login` | Public | Login and receive authentication response/JWT |
| `POST` | `/api/auth/forgot-password` | Public | Request password-reset email |
| `POST` | `/api/auth/reset-password` | Public | Reset password using token and new password |
| `POST` | `/api/shorten` | Public | Create/reuse a short URL; optional `X-Guest-Id` header for guest ownership |
| `GET` | `/api/{shortCode}` | Public | Redirect to original URL (HTTP 302) and record click |
| `GET` | `/api/urls?page=0&size=10&search=` | Authenticated | List current user's active URLs, paginated; optional prefix search |
| `GET` | `/api/stats/{shortCode}` | Authenticated owner | Get URL statistics |
| `GET` | `/api/analytics/{shortCode}` | Authenticated owner | Get click analytics |
| `DELETE` | `/api/{shortCode}` | Authenticated owner | Soft-delete URL and invalidate its Redis cache entry |

### Request examples

**Register**

```http
POST /api/auth/register
Content-Type: application/json

{
  "name": "Example User",
  "email": "user@example.com",
  "password": "your-password"
}
```

**Login**

```http
POST /api/auth/login
Content-Type: application/json

{
  "email": "user@example.com",
  "password": "your-password"
}
```

**Shorten a URL**

```http
POST /api/shorten
Content-Type: application/json
X-Guest-Id: browser-generated-guest-id

{
  "originalUrl": "https://example.com/article",
  "customAlias": "my-article",
  "expiresAt": null
}
```

`customAlias` and `expiresAt` are optional. The original URL must be a valid HTTP or HTTPS URL. For a logged-in user, send the JWT bearer token; for a guest, send the same `X-Guest-Id` value for that browser to enable guest URL ownership and duplicate detection.

**List URLs**

```http
GET /api/urls?page=0&size=10&search=example
Authorization: Bearer <JWT>
```

### OAuth2

Spring Security uses the standard authorization initiation paths:

- Google: `/oauth2/authorization/google`
- GitHub: `/oauth2/authorization/github`

The standard callback path is `/login/oauth2/code/{registrationId}`. Configure the same callback URI in each OAuth provider console and use the deployed backend hostname in production.

## Configuration

The backend reads configuration from environment variables. Do not commit real credentials or `.env` files.

| Variable | Purpose | Local example/default |
|---|---|---|
| `DB_URL` | MySQL JDBC URL | `jdbc:mysql://localhost:3306/tinylink` |
| `DB_USERNAME` | MySQL username | `root` |
| `DB_PASSWORD` | MySQL password | Set locally |
| `REDIS_URL` | Redis connection URL | `redis://localhost:6379` |
| `BACKEND_URL` | Public backend base URL used in generated links | `http://localhost:8080` |
| `FRONTEND_URL` | Frontend origin for CORS and OAuth redirects | `http://localhost:5173` |
| `GOOGLE_CLIENT_ID` | Google OAuth client ID | Configure in provider console |
| `GOOGLE_CLIENT_SECRET` | Google OAuth client secret | Configure in provider console |
| `GITHUB_CLIENT_ID` | GitHub OAuth client ID | Configure in provider console |
| `GITHUB_CLIENT_SECRET` | GitHub OAuth client secret | Configure in provider console |
| `MAIL_HOST` | SMTP host | `smtp.gmail.com` |
| `MAIL_PORT` | SMTP port | `587` |
| `MAIL_USERNAME` | SMTP account | Set locally |
| `MAIL_PASSWORD` | SMTP credential/app password | Set locally |
| `TINYLINK_JWT_SECRET` | JWT signing secret | Use a strong Base64-encoded secret |
| `PORT` | HTTP port (platform-provided when deployed) | `8080` |

The current application configuration also sets the short-code length to 6, the generation-attempt limit to 10, creation limits to 2 requests/minute and 10 requests/hour per IP, cache TTL to 30 minutes, and expiry cleanup interval to 1 minute. These are application properties in `src/main/resources/application.yaml`.

## Run locally

### Prerequisites

- Java 17
- Maven 3.9+ (or a working Maven wrapper)
- MySQL 8+
- Redis 6+
- Node.js and npm (for the frontend)

### 1. Create the database

```sql
CREATE DATABASE tinylink;
```

Start MySQL and Redis locally. Ensure the credentials match your environment variables.

### 2. Configure the backend

From the `backend` directory, export the required environment variables (PowerShell syntax shown):

```powershell
$env:DB_URL="jdbc:mysql://localhost:3306/tinylink"
$env:DB_USERNAME="root"
$env:DB_PASSWORD="your-mysql-password"
$env:REDIS_URL="redis://localhost:6379"
$env:BACKEND_URL="http://localhost:8080"
$env:FRONTEND_URL="http://localhost:5173"
$env:TINYLINK_JWT_SECRET="<strong-base64-secret>"
```

Set OAuth and SMTP variables if you want to use those features. For local development, use provider credentials registered with the local OAuth callback URI.

Run the backend:

```bash
./mvnw spring-boot:run
```

On Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

If the wrapper cannot download Maven in your environment, install Maven and run `mvn spring-boot:run` instead.

### 3. Configure and run the frontend

From the `frontend` directory, copy `.env.example` to `.env` and set the backend URL used by the frontend API client.

```bash
npm install
npm run dev
```

Vite normally serves the frontend at `http://localhost:5173`.

## Run with Docker

The backend Dockerfile builds and runs the Spring Boot application using Eclipse Temurin 21. It expects MySQL and Redis to be reachable using the environment variables above. Start MySQL and Redis separately (or provide managed services), then build and run:

```bash
docker build -t tinylink-backend ./backend

docker run --rm -p 8080:8080 \
  -e PORT=8080 \
  -e DB_URL="jdbc:mysql://host.docker.internal:3306/tinylink" \
  -e DB_USERNAME="root" \
  -e DB_PASSWORD="your-mysql-password" \
  -e REDIS_URL="redis://host.docker.internal:6379" \
  -e BACKEND_URL="http://localhost:8080" \
  -e FRONTEND_URL="http://localhost:5173" \
  -e TINYLINK_JWT_SECRET="<strong-base64-secret>" \
  tinylink-backend
```

Supply OAuth and SMTP environment variables when those integrations are enabled. In production, use secret management rather than putting credentials in Docker command history or source control.

## Deployment notes

1. Provision MySQL and Redis and allow the backend service to connect to them.
2. Deploy the backend from the `backend` directory using the Dockerfile or a Java 17-compatible build pipeline. The current Dockerfile uses Java 21; the Maven project targets Java 17, and Java 21 can run Java 17 bytecode.
3. Set `PORT` to the port expected by the hosting platform. The Docker entrypoint uses `${PORT:-10000}`; map the container port accordingly. For local runs, Spring Boot defaults to 8080.
4. Set `BACKEND_URL` to the public backend URL and `FRONTEND_URL` to the exact deployed frontend origin.
5. Register production Google/GitHub OAuth callback URLs and set their client credentials.
6. Set SMTP credentials and a strong JWT signing secret through the platform's secret manager.
7. Deploy the React frontend and configure its API base URL to the deployed backend.
8. Verify registration/login, OAuth callbacks, guest and authenticated shortening, redirect, analytics, deletion, and expiry cleanup after deployment.

The current Hibernate setting `ddl-auto: update` is convenient for development. For a production environment, use reviewed database migrations (for example, Flyway) and change schema management deliberately rather than relying on automatic updates.

## Redis and concurrency notes

- **Redirect cache:** `getOriginalUrl` now checks Redis before querying MySQL. A cache miss loads the URL from MySQL, rejects missing/inactive/expired records, and populates Redis. Cache TTL is the smaller of the configured cache TTL and the remaining URL lifetime.
- **Deletion and expiry:** owner deletion and scheduled expiry cleanup invalidate the corresponding `url:{shortCode}` key. Expiring cache entries cannot outlive the URL's configured expiry. Cache population remains best-effort. Cache invalidation failure during a soft delete or expiry cleanup is propagated so the surrounding database transaction does not mark the URL inactive while a stale cache entry may still be served. On cache misses, MySQL remains the source of truth.
- **Click counts:** the count is incremented with one SQL statement (`click_count = click_count + 1`) rather than read-modify-save in Java, preventing lost increments when clicks arrive concurrently. Individual click-event rows continue to be stored for analytics.
- **Rate limiting:** minute and hour counters are checked and incremented together in one Redis Lua script. This prevents simultaneous requests from both passing a check against the same stale counter. Rejected requests do not consume extra quota; each window retains the existing per-IP limits and first-request window behavior.

## Notes

- URL deletion is a soft delete (`active = false`); the database row and historical click events are retained.
- The API and business rules are documented from the current source code. If you add or rename endpoints, update this README alongside the implementation.
- Never publish `.env`, OAuth secrets, SMTP credentials, database passwords, or JWT signing secrets.
