You are a senior backend architect. Design and implement a scalable real-time chat backend using Kotlin.

## Tech Stack:

* Kotlin
* Ktor (server framework)
* WebSocket (real-time communication)
* PostgreSQL (persistent storage)
* Redis (presence + pub/sub)
* Exposed or JPA for ORM

---

## Requirements:

### Core Features:

1. 1-to-1 chat
2. Group chat
3. Real-time messaging using WebSocket
4. Message persistence (PostgreSQL)
5. Online/offline presence tracking (Redis)
6. Typing indicators
7. Read receipts (SENT, DELIVERED, SEEN)
8. Media messaging (image/file via URL, not binary over socket)

---

## Architecture Requirements:

* Use clean architecture (controllers, services, repositories)
* Separate WebSocket handling from business logic
* Use coroutines properly (non-blocking)
* Design for horizontal scalability
* Stateless server design (no in-memory dependency)

---

## WebSocket Design:

Define events:

Client → Server:

* SEND_MESSAGE
* TYPING_START
* TYPING_STOP
* MESSAGE_SEEN

Server → Client:

* NEW_MESSAGE
* MESSAGE_STATUS_UPDATE
* USER_ONLINE
* USER_OFFLINE
* TYPING_UPDATE

Use JSON format for all messages.

---

## Database Design:

Tables:

users:

* id (UUID)
* name

chats:

* id
* type (PRIVATE/GROUP)

chat_members:

* chat_id
* user_id

messages:

* id
* chat_id
* sender_id
* content
* type (TEXT, IMAGE, FILE)
* status
* created_at

---

## Redis Usage:

* Store online users (userId → online/offline)
* Use Pub/Sub for scaling WebSocket across instances

---

## API Requirements (REST):

* POST /auth/login
* GET /chats
* GET /messages/{chatId}
* POST /upload (return media URL)

---

## WebSocket Requirements:

* Authenticate via JWT
* Maintain user sessions
* Handle reconnect logic
* Implement heartbeat/ping system

---

## Deliverables:

1. Project structure (folders & modules)
2. Ktor setup code
3. WebSocket handler implementation
4. Sample message flow implementation
5. Database schema + ORM models
6. Redis integration
7. Example JSON payloads
8. Basic error handling strategy

---

## Constraints:

* Avoid blocking calls
* Use coroutines everywhere
* Code should be production-ready, clean, and modular

---

## Bonus (if possible):

* Add rate limiting
* Add message retry mechanism
* Add basic logging

---

## Authentication Module

The backend now includes a production-ready authentication module with:

* `/auth/register`
* `/auth/login`
* `/auth/refresh`
* `/auth/logout`
* `/auth/forgot-password`
* `/auth/reset-password`
* `/auth/change-password`
* `/auth/verify-email`
* `/auth/me`

### Configuration

Set the following environment variable for JWT signing in production:

```bash
export JWT_SECRET="your-strong-secret"
```

Optional configuration can be placed in `src/main/resources/application.yaml`:

```yaml
auth:
  public-base-url: "http://localhost:8080"
  require-email-verification: true
  jwt:
	issuer: "chat-backend"
	audience: "chat-frontend"
	realm: "Chat API"
```

### Auth flow notes

* Passwords are hashed with BCrypt.
* Access tokens expire in 15 minutes.
* Refresh tokens are stored in Redis and rotated on every refresh.
* Password reset and email verification tokens are one-time Redis tokens with TTL.
* Access token validation checks the DB-backed `tokenVersion` to invalidate stale tokens after password changes.

---

## Docker deployment

Run the backend with PostgreSQL and Redis using Docker Compose.

### Prerequisites

* Docker Desktop or Docker Engine with Compose
* A `.env` file copied from `.env.example`
* A strong `JWT_SECRET`

### Build the backend image only

```bash
docker build -t chat-backend .
```

### Run only the backend container

```bash
docker run --rm -p 8080:8080 --env-file .env chat-backend
```

> If you run only the backend container, PostgreSQL and Redis must already be reachable.

### Build and run the full stack

```bash
cp .env.example .env
docker compose up --build
```

### Run the full stack in detached mode

```bash
docker compose up -d --build
```

### Stop the stack

```bash
docker compose down
```

### Stop the stack and remove volumes

```bash
docker compose down -v
```

### Service URLs

* API: `http://localhost:8080/`
* Swagger UI: `http://localhost:8080/swagger`
* OpenAPI docs: `http://localhost:8080/v1/api-docs`
* WebSocket: `ws://localhost:8080/ws`

### Notes

* The Compose file uses the service names `postgres` and `redis` inside the container network.
* `docker compose down -v` removes the database and Redis volumes.

---

Explain decisions briefly and generate clean, well-structured Kotlin code.
