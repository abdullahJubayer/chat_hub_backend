# Chat Backend (Kotlin + Ktor)

A real-time chat backend built with Kotlin, Ktor, WebSocket, PostgreSQL, and Redis.

## Tech Stack

- Kotlin
- Ktor (Server Framework)
- WebSocket (Real-time communication)
- PostgreSQL (Database)
- Redis (Caching + Pub/Sub)
- Docker & Docker Compose

## Prerequisites

- Docker Desktop installed and running
- Docker Compose v2+

## Quick Start

### Deploy with Docker Compose

```bash
cd /Users/abdullah/Project/Personal/Web/Spring/Chat/chat-backend

# Stop any existing containers
docker-compose down

# Build and start all services
docker-compose up --build
```

The backend will start on port `8080` with a static internal IP (`172.28.0.4`).

## Accessing the Backend

**From your Mac:**
- http://localhost:8080

**From Android Emulator:**
- http://10.0.2.2:8080

**From iOS Simulator:**
- http://10.0.2.2:8080

**From other machines on your network:**
- http://{your-mac-ip}:8080

## Services

- **App**: Backend API on port 8080
- **PostgreSQL**: Database on port 5432
- **Redis**: Cache/Pub-Sub on port 6379

## Environment Variables

Override defaults by setting before deployment:

```bash
export PUBLIC_BASE_URL=http://your-ip:8080
export JWT_SECRET=your-secret
docker-compose up --build
```

## Build Locally (without Docker)

```bash
./gradlew clean build
```
