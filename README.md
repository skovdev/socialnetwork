# SocialNetwork

Pet-project for self-education, designed to simulate a basic social media application.

## Overview

**SocialNetwork** is a monolith REST API built with Java 25 and Spring Boot 3. It covers user registration with email verification (and resend), JWT-based authentication with token rotation, password change, account deletion, user profile management including avatar upload, post creation/browsing, threaded comments on posts, post likes, and a follow graph (follow/unfollow, followers/following browsing, and a personalized following-based feed). It also includes AI-assisted features — comment reply suggestions and post content generation — backed by Spring AI and OpenAI. Secrets are stored in AWS Secrets Manager; transactional emails are sent via AWS SES v2; avatar images are stored in AWS S3 and served via presigned URLs.

## Tech Stack

| Layer | Technology |
|---|---|
| Language | Java 25 |
| Framework | Spring Boot 3.5.6 |
| Security | Spring Security 6, JWT (RS256 via jjwt 0.13) |
| Database | PostgreSQL 42.7 |
| Caching | Redis (Spring Cache abstraction) |
| Migrations | Liquibase 5 |
| Cloud | AWS Secrets Manager, AWS SES v2, AWS S3 |
| AI | Spring AI, OpenAI (gpt-4.1-2025-04-14) |
| API Docs | SpringDoc OpenAPI / Swagger UI |
| Testing | JUnit Jupiter 6, Mockito 5, Testcontainers 1.21 |
| Build | Maven 3, Lombok |

## Repository Structure

```
socialnetwork-api/     # Backend — this Spring Boot REST API
socialnetwork-web/     # Frontend — React + TypeScript SPA
CI/                    # Jenkins pipeline
```

## Project Structure

```
socialnetwork-api/src/main/java/local/socialnetwork/
├── auth/          # Registration, email verification, login, token refresh, logout
├── profiles/      # User profile read/update endpoints, avatar upload/delete
├── posts/         # Post creation, feed, management endpoints, and AI content generation
├── comments/      # Comment creation, browsing, management endpoints, and AI reply suggestions
├── likes/         # Post like/unlike and browsing endpoints
├── follows/       # Follow/unfollow, followers/following browsing endpoints
├── core/          # JWT provider, security config, filters, AWS clients, AI chat client
└── shared/        # Base entity, ApiException hierarchy and global exception handler, API version constant, API response wrapper
```

## API Endpoints

Base path: `/api/v1`

### Auth (`/auth`)

| Method | Path | Auth | Description |
|---|---|---|---|
| `POST` | `/auth/register` | Public | Register a new account — sends a verification email |
| `POST` | `/auth/verify` | Public | Verify email; body `{"token": "<token>"}` |
| `POST` | `/auth/login` | Public | Authenticate; returns the access token and sets the refresh token as an HttpOnly cookie |
| `POST` | `/auth/refresh` | Refresh cookie | Rotate the refresh token from the cookie; returns a new access token and replaces the cookie |
| `POST` | `/auth/logout` | Bearer | Invalidate all refresh tokens for the current user and clear the refresh cookie |
| `POST` | `/auth/resend-verification` | Public | Re-send the verification email for an unverified account (always `200`, to prevent account enumeration) |
| `PUT` | `/auth/password` | Bearer | Change password (requires current password); invalidates all sessions |
| `DELETE` | `/auth/account` | Bearer | Permanently delete the account and its data (requires password confirmation) |

Login is protected against brute force: after 5 failed attempts within 15 minutes for the same IP + username, further attempts are rejected with `429` (`socialnetwork.security.login-rate-limit.*`). `register`, `refresh` and `resend-verification` are additionally throttled per client IP (`socialnetwork.security.request-rate-limit.*`, default 20/min). Counters live in Redis, so limits hold across restarts and instances; if Redis is unreachable the limiters fail open. Invalid or expired JWTs yield `401`.

Access tokens are RS256 JWTs carrying `iss`, `sub` (the user ID), `jti` and a `kid` header, valid for 1 hour; a token is rejected if its subject no longer matches an `ACTIVE` account. Refresh tokens are opaque random values stored only as SHA-256 hashes, single-use, and valid for 7 days; expired tokens are purged nightly. They are never returned in a response body: the API sets them in an `HttpOnly`, `Secure`, `SameSite` cookie (`sn_refresh`, path `/api/v1/auth`), so scripts — including injected ones — cannot read them. The browser keeps the access token in memory only. `/auth/refresh` also requires `Content-Type: application/json`, which other sites cannot send without passing CORS. Logout, password change and account deletion clear the cookie. Verification emails are sent asynchronously after the registration transaction commits — if delivery fails, use `resend-verification`.

### Profiles (`/profiles`) — the authenticated user's own profile

| Method | Path | Auth | Description |
|---|---|---|---|
| `GET` | `/profiles` | Bearer | Retrieve the current user's profile |
| `PUT` | `/profiles` | Bearer | Update the current user's profile fields |
| `POST` | `/profiles/avatar` | Bearer | Upload a new avatar image (JPEG, PNG, or WebP; max 5 MB), replacing any existing one |
| `DELETE` | `/profiles/avatar` | Bearer | Delete the current user's avatar |

### Users (`/users`)

| Method | Path | Auth | Description |
|---|---|---|---|
| `GET` | `/users/{username}` | Bearer | Retrieve a user profile by username |
| `GET` | `/users/{username}/posts` | Bearer | Retrieve a paginated feed of posts authored by a user, newest first |
| `POST` | `/users/{username}/follow` | Bearer | Follow a user on behalf of the current user (idempotent; 400 if following yourself) |
| `DELETE` | `/users/{username}/follow` | Bearer | Unfollow a user on behalf of the current user (idempotent) |
| `GET` | `/users/{username}/followers` | Bearer | Retrieve a paginated page of users following a user, newest follow first |
| `GET` | `/users/{username}/following` | Bearer | Retrieve a paginated page of users a user follows, newest follow first |

Avatar URLs returned in profile responses are short-lived, presigned S3 URLs (valid for 1 hour by default). `GET /users/{username}` and `GET /profiles` responses also include `followerCount`/`followingCount` (and, for `/users/{username}`, `followedByCurrentUser`).

### Posts (`/posts`)

| Method | Path | Auth | Description |
|---|---|---|---|
| `POST` | `/posts` | Bearer | Create a new post authored by the current user |
| `GET` | `/posts` | Bearer | Retrieve a global feed of posts, newest first (slice pagination, see below) |
| `GET` | `/posts/following` | Bearer | Retrieve a paginated feed of posts authored by the current user or users they follow, newest first (falls back to the global feed when following nobody yet) |
| `GET` | `/posts/{id}` | Bearer | Retrieve a single post by ID |
| `PUT` | `/posts/{id}` | Bearer | Update a post's content — author only |
| `DELETE` | `/posts/{id}` | Bearer | Delete a post — author only |
| `POST` | `/posts/generate` | Bearer | AI-generate draft post content from a topic/instruction (for review — not auto-posted) |

All paginated endpoints cap the page size at 50 (default 20) and ignore client-supplied `sort` parameters (each listing has a fixed order). Post lists (`/posts`, `/posts/following`, `/users/{username}/posts`) return `{content, page: {size, number, hasNext}}` instead of totals, so no `COUNT(*)` runs per request; other lists return `totalElements`/`totalPages`. Post content is limited to 5000 characters. Each post response includes a minimal author summary (username, display name).

### Comments (`/posts/{postId}/comments`, `/comments`)

| Method | Path | Auth | Description |
|---|---|---|---|
| `POST` | `/posts/{postId}/comments` | Bearer | Create a new comment (or reply) on a post |
| `GET` | `/posts/{postId}/comments` | Bearer | Retrieve a paginated page of top-level comments (oldest first), with the first 3 replies of each nested inline |
| `GET` | `/comments/{id}/replies` | Bearer | Retrieve a paginated page of all replies to a top-level comment, oldest first (400 if the comment is itself a reply) |
| `PUT` | `/comments/{id}` | Bearer | Update a comment's content — author only |
| `DELETE` | `/comments/{id}` | Bearer | Delete a comment and its replies — author only |
| `POST` | `/comments/{id}/suggestions` | Bearer | AI-generate 3 draft reply suggestions for a comment (optional `?tone=` query param; for review — nothing auto-posted) |

Comment content is limited to 2000 characters.

### Likes (`/posts/{postId}/likes`)

| Method | Path | Auth | Description |
|---|---|---|---|
| `POST` | `/posts/{postId}/likes` | Bearer | Like a post on behalf of the current user (idempotent) |
| `DELETE` | `/posts/{postId}/likes` | Bearer | Unlike a post on behalf of the current user (idempotent) |
| `GET` | `/posts/{postId}/likes` | Bearer | Retrieve a paginated page of users who liked a post, newest like first |

### Error responses

Errors are returned as `application/problem+json` (RFC 7807) with an additional `errorCode` property. Application exceptions extend `ApiException` and carry their own HTTP status and error code, so a single `GlobalExceptionHandler` translates all of them.

Swagger UI is available at `http://localhost:8080/swagger-ui.html`.

## Database Schema

Migrations are managed by Liquibase and run automatically on startup.

| Table | Purpose |
|---|---|
| `auth_users` | Core credentials and account status (`PENDING_VERIFICATION`, `ACTIVE`, `DISABLED`) |
| `auth_user_roles` | Roles assigned to each user |
| `auth_email_verification_tokens` | One-time tokens sent by email on registration |
| `auth_refresh_tokens` | Issued refresh tokens (stored as SHA-256 hashes, single-use, supports full logout) |
| `user_profiles` | Public profile data — username, display name, bio, avatar (S3 storage key), etc. |
| `posts` | User-authored posts — content, author reference, timestamps |
| `comments` | User-authored comments on posts — content, post/author references, optional parent comment (for replies), timestamps |
| `likes` | One like per user per post — post/author references, unique on `(post_id, author_id)`, timestamp |
| `follows` | One follow per user pair — follower/followed references, unique on `(follower_id, followed_id)`, timestamp |

## Prerequisites

- Java 25
- Maven 3.9+
- PostgreSQL 14+ running locally (or via Docker)
- Redis 7+ running locally (or via Docker), e.g. `docker run -p 6379:6379 redis:7-alpine`
- AWS credentials with access to Secrets Manager, SES, and S3
- An OpenAI API key stored in AWS Secrets Manager (see [AWS Secrets Manager](#aws-secrets-manager)) for the AI features

## Configuration

The application reads its configuration from `application.properties`. Sensitive values are injected via environment variables or AWS Secrets Manager.

### Required environment variables

| Variable | Description |
|---|---|
| `SN_AWS_ACCESS_KEY_ID` | IAM access key — optional: when blank the AWS SDK default credentials chain is used (env, `~/.aws` profile, SSO, IAM role) |
| `SN_AWS_SECRET_ACCESS_KEY` | IAM secret key — optional, see above |
| `SN_DB_PASSWORD` | PostgreSQL password for the application user (a local-development default exists in `application.properties`) |

### Optional environment variables

| Variable | Default | Description |
|---|---|---|
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173` | Comma-separated list of allowed CORS origins. Credentials (the refresh cookie) are allowed, so `*` is not accepted — list exact origins |
| `SN_REFRESH_COOKIE_SECURE` | `true` | Whether the refresh cookie is HTTPS-only. Chrome and Firefox accept secure cookies on `http://localhost`; set `false` only for plain-HTTP development in browsers that don't |
| `SN_REFRESH_COOKIE_SAME_SITE` | `Strict` | `Strict`, `Lax` or `None`. Keep `Strict` when the frontend and API share a site (e.g. `localhost:5173` and `localhost:8080`, or `app.example.com` and `api.example.com`); use `None` only if they are on different sites |
| `SN_AWS_S3_AVATAR_BUCKET_NAME` | `socialnetwork-user-avatar-upload` | S3 bucket used to store uploaded avatar images |
| `SN_DB_URL` | `jdbc:postgresql://localhost:5432/socialnetwork_db` | JDBC URL of the PostgreSQL database |
| `SN_DB_USERNAME` | `socialnetwork_user` | PostgreSQL user |
| `SN_JPA_SHOW_SQL` | `false` | Set to `true` to log every SQL statement |
| `SN_REDIS_HOST` | `localhost` | Redis host used for the posts cache |
| `SN_REDIS_PORT` | `6379` | Redis port used for the posts cache |
| `SN_REDIS_PASSWORD` | *(empty)* | Redis password, if authentication is enabled |
| `SN_REDIS_TIMEOUT` | `500ms` | Redis command/connect timeout — short on purpose so a Redis outage degrades the cache and rate limiter instead of hanging requests |
| `SN_VERIFY_BASE_URL` | `http://localhost:5173/verify?token=` | Base of the link in verification emails; must point at the frontend's `/verify` page, which submits the token to `POST /auth/verify` |
| `SN_SWAGGER_ENABLED` | `true` | Set to `false` to disable Swagger UI and the OpenAPI docs |

### AWS Secrets Manager

The application fetches the RS256 key pair from the secret named `socialnetwork-security-private-public-keys`, and the OpenAI API key from the secret named `socialnetwork-openai-api-key` (key `openai-public-api-key` within that secret).

### AI features (Spring AI + OpenAI)

Comment reply suggestions and post content generation use Spring AI's `ChatClient` backed by OpenAI (model `gpt-4.1-2025-04-14`, configurable via `spring.ai.openai.chat.options.model`). The API key is not read from properties or environment variables directly — it's fetched at startup from the AWS Secrets Manager secret described above, using the same IAM credentials as the rest of the application. User-supplied text is never concatenated into prompts directly: `PromptBuilder` wraps each piece in an escaped XML-style tag so it cannot close its section or pose as instructions. Both AI endpoints return `503` if the AI provider is unavailable. Each user is limited to 10 AI requests per minute (`socialnetwork.ai.rate-limit.*`); exceeding it returns `429` with a `Retry-After` header. Provider HTTP timeouts are 5 s connect / 30 s read (`socialnetwork.ai.timeout.*`).

### AWS S3 (avatar storage)

Avatar images are uploaded to the S3 bucket configured above (region `eu-north-1`), using the same IAM credentials as Secrets Manager/SES. Profile responses expose a presigned, time-limited download URL (default validity: 1 hour) rather than the raw storage key.

### Local database

```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/socialnetwork_db
spring.datasource.username=socialnetwork_user
spring.datasource.password=socialnetwork_password
```

### Local Redis (posts cache)

```properties
spring.data.redis.host=localhost
spring.data.redis.port=6379
```

`GET /posts/{id}` caches the post itself (id, author id, content, timestamps) in Redis for 10 minutes (`socialnetwork.cache.posts.ttl`) as typed JSON; author details and like data are composed fresh on every read, so profile or avatar changes are never stale. Entries are evicted on update or delete of the post. Redis failures are logged and fall through to the database.

### Following feed timelines

`GET /posts/following` is served from a per-user timeline in Redis (`timeline:{userId}`, a sorted set of post ids scored by creation time) instead of joining posts with the follow graph on every request. When a post is created or deleted, its id is pushed to (or removed from) the timelines of the author and their followers after the transaction commits, on a virtual thread (fan-out on write). Only timelines that already exist are written; a missing one (first visit, expired, or the user followed/unfollowed someone) is rebuilt from the database on the next read. Pages are hydrated from the post cache, so edits and profile changes are never stale, and ids of deleted posts are skipped and dropped. Pages deeper than the cap, and any Redis failure, fall back to the original SQL query.

| Property | Default | Meaning |
|---|---|---|
| `socialnetwork.feed.timeline.cap` | `800` | Max post ids kept per timeline |
| `socialnetwork.feed.timeline.ttl` | `P7D` | Idle timeline retention (refreshed on read and push) |
| `socialnetwork.feed.timeline.fanout-batch-size` | `500` | Followers written per batch during fan-out |
| `socialnetwork.feed.timeline.fanout-async` | `true` | Run fan-out on a separate thread (tests set `false`) |

### Authenticated principal cache

User lookups performed on each authenticated request are cached per instance for 30 seconds (`socialnetwork.security.principal-cache.ttl`).

## Running the Application

```bash
cd socialnetwork-api
mvn spring-boot:run
```

The server starts on port `8080`.

## Running Tests

```bash
cd socialnetwork-api
mvn test
```

Integration tests use Testcontainers and spin up a real PostgreSQL instance automatically (requires Docker; Testcontainers 1.21.4+ for Docker 29). `ModuleBoundaryTest` (ArchUnit) enforces isolation between feature modules.

### Frontend tests

```bash
cd socialnetwork-web
npm test
```

The SPA is tested with Vitest and React Testing Library (HTTP client, login, email verification, route protection, post list).

## Actuator

Health, info, and metrics endpoints are exposed at `/actuator`:

```
GET /actuator/health
GET /actuator/info
GET /actuator/metrics
```